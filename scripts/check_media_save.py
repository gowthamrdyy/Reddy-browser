"""Exercise the shared page control against a fully local, intercepted fixture."""
from pathlib import Path
from playwright.sync_api import sync_playwright, expect

script = Path('android/res/raw/media_save.js').read_text(encoding='utf8')
html = """<video id="clip" preload="none" controls src="/clip.mp4"></video>
<a href="/clip.mp4" download data-quality="720p">Video</a>
<a href="/clip.m4a" download data-media-for="clip">Audio</a>"""


def fixture(route):
    if route.request.url.endswith('/watch'):
        route.fulfill(content_type='text/html', body=html)
    else:
        route.fulfill(content_type='audio/mp4', body=b'local download fixture')


with sync_playwright() as pw:
    browser = pw.chromium.launch(channel='chrome', chromium_sandbox=True)
    page = browser.new_page(viewport={'width': 800, 'height': 600},
                            screen={'width': 1280, 'height': 900})
    page.route('**/*', fixture)
    page.goto('https://fixture.test/watch')
    # Expose the otherwise closed shadow root only to this test.
    page.evaluate("() => { const fn = Element.prototype.attachShadow; "
                  "Element.prototype.attachShadow=function(opts){return fn.call(this,{mode:'open'})} }")
    page.evaluate(script+'(true)')
    icon = page.get_by_role('button', name='Save media', exact=True)
    icon.click()
    picker = page.get_by_role('combobox')
    expect(picker.locator('option')).to_have_count(2)
    picker.select_option('1')
    with page.expect_download() as event:
        page.get_by_role('link', name='Download M4A').click()
    assert event.value.suggested_filename == 'clip.m4a'
    assert event.value.path().read_bytes() == b'local download fixture'
    page.evaluate(script+'(false)')
    expect(icon).to_have_count(0)
    browser.close()
