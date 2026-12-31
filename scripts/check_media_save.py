"""Test Chrome's actual download network path against disposable loopback HTTPS."""
from pathlib import Path
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from tempfile import TemporaryDirectory
from threading import Thread
import ssl
import subprocess
import base64
import hashlib

from playwright.sync_api import sync_playwright, expect

script = Path('android/res/raw/media_save.js').read_text(encoding='utf8')
html = b"""<title>Local media</title>
<video id="clip" preload="none" controls src="/clip.mp4"></video>
<a href="/clip.mp4" download data-quality="720p">Video</a>
<a href="/hd.mp4" download data-media-for="clip" data-quality="1080p">HD</a>
<a href="/clip.m4a" download data-media-for="clip">Audio</a>"""
payload = b'Reddy download integration fixture' * 1024


class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path == '/watch':
            content, mime = html, 'text/html'
        elif self.path in ['/clip.mp4', '/hd.mp4', '/clip.m4a']:
            content = payload + self.path.encode()
            mime = 'audio/mp4' if self.path.endswith('m4a') else 'video/mp4'
        else:
            self.send_error(404)
            return
        self.send_response(200)
        self.send_header('Content-Type', mime)
        self.send_header('Content-Length', str(len(content)))
        self.end_headers()
        self.wfile.write(content)


def exercise(page, url):
    page.goto(url)
    # Only the fixture makes its closed panel inspectable.
    page.evaluate("() => { const fn = Element.prototype.attachShadow; "
                  "Element.prototype.attachShadow=function(){return fn.call(this,{mode:'open'})} }")
    if url.endswith('#direct'):
        page.locator('a[download]').evaluate_all('(links) => links.forEach(link => link.remove())')
    page.evaluate(script+'(true)')
    icon = page.get_by_role('button', name='Save media', exact=True)
    icon.click()
    panel = page.get_by_role('dialog')
    picker = panel.get_by_role('combobox')
    if url.endswith('#direct'):
        expect(picker.locator('option')).to_have_count(1)
        name = 'clip.mp4'
    else:
        expect(picker.locator('option')).to_have_count(2)
        picker.select_option(label='Video · 1080p · MP4')
        name = 'hd.mp4'
    if url.endswith('audio'):
        panel.get_by_role('button', name='Audio', exact=True).click()
        expect(picker.locator('option')).to_have_count(1)
        name = 'clip.m4a'
    with page.expect_download(timeout=10000) as event:
        panel.get_by_role('link', name='Download '+name.split('.')[-1].upper()).click()
    download = event.value
    assert download.failure() is None, download.failure()
    assert download.suggested_filename == name
    assert download.path().read_bytes() == payload + ('/'+name).encode()
    expect(panel).to_be_hidden()
    page.evaluate(script+'(false)')
    expect(icon).to_have_count(0)


def serve(directory):
    key, cert = directory/'key.pem', directory/'cert.pem'
    subprocess.run(['openssl','req','-x509','-newkey','rsa:2048','-nodes','-days','1',
                    '-subj','/CN=localhost','-addext','subjectAltName=IP:127.0.0.1',
                    '-keyout',key,'-out',cert],check=True,stderr=subprocess.DEVNULL)
    pub = subprocess.check_output(['openssl','pkey','-in',key,'-pubout','-outform','DER'])
    pin = base64.b64encode(hashlib.sha256(pub).digest()).decode()
    context = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    context.load_cert_chain(cert,key)
    server = ThreadingHTTPServer(('127.0.0.1',0),Handler)
    server.socket = context.wrap_socket(server.socket,server_side=True)
    Thread(target=server.serve_forever,daemon=True).start()
    return server,pin


if __name__=='__main__':
    with TemporaryDirectory() as temp, sync_playwright() as pw:
        server,pin=serve(Path(temp))
        try:
            browser=pw.chromium.launch(channel='chrome',chromium_sandbox=True,
                args=['--ignore-certificate-errors-spki-list='+pin])
            for mode,w,h in [('video',1080,760),('audio',390,720),('direct',1100,760)]:
                page=browser.new_page(viewport={'width':w,'height':h},accept_downloads=True,
                                      screen={'width':1440,'height':900})
                exercise(page,f'https://127.0.0.1:{server.server_port}/watch#{mode}')
                page.close()
            browser.close()
        finally:
            server.shutdown()
            server.server_close()
