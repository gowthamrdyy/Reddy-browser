"""Build a separate, test-only APK that exercises real WebView session storage.

No probe endpoint or fixture data is compiled into the distributed browser.
All requests from the test variant are answered locally after the native filter.
"""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import uuid

ANDROID = Path(__file__).resolve().parents[1] / "android"
APP = "org.reddybrowser.mobile"
PAGE = """<!doctype html><meta name=viewport content="width=device-width">
<h1>Checking storage</h1>
<script>
const marker = "reddy_probe";
const h = document.querySelector("h1");
try {
  const cookie = document.cookie.includes(marker+"=yes");
  const stored = localStorage.getItem(marker) === "yes";
  document.cookie = marker+"=yes; Secure; Max-Age=3600; SameSite=Strict";
  localStorage.setItem(marker,"yes");
  if (!document.cookie.includes(marker+"=yes") || localStorage.getItem(marker)!=="yes")
    throw new Error();
  h.textContent = cookie!==stored ? "Partial state" : cookie ? "Session retained" : "Fresh session";
} catch { h.textContent="Storage unavailable"; }
</script>
<img src="https://ads.doubleclick.net/reddy-probe.png" alt="">
"""


def build(directory, package, transform=None):
    import json
    # Mirror the release tree inside the disposable test directory.
    shutil.copytree(ANDROID.parent/"themes",directory/"themes")
    (directory/"browser/desktop").mkdir(parents=True)
    shutil.copyfile(ANDROID.parent/"browser/desktop/page_tools.js",directory/"browser/desktop/page_tools.js")
    directory = directory/"android"
    directory.mkdir()
    for name in ("res", "src", "test"):
        shutil.copytree(ANDROID/name,directory/name)
    for name in ("AndroidManifest.xml", "build.sh", "check.sh"):
        shutil.copyfile(ANDROID/name,directory/name)
    builder = directory/"build.sh"
    builder.write_text(builder.read_text().replace("org/reddybrowser/mobile/R.java",package.replace(".","/")+"/R.java"))
    manifest = directory/"AndroidManifest.xml"
    manifest.write_text(manifest.read_text().replace(APP,package).replace(
        "<application ", '<application android:testOnly="true" '))
    for source in directory.rglob("*.java"):
        source.write_text(source.read_text().replace(APP,package))
    activity = directory/"src/org/reddybrowser/mobile/MainActivity.java"
    text = activity.read_text()
    changes = [
        ("else appendSession(previous);",
         'else appendSession(previous);\n        if (temporary) navigate("https://session.invalid/");'),
        ("if (!rules.block(Protection.host(owner.url),request.getUrl().toString(),request.isForMainFrame()))\n                    return null;",
         """if (!rules.block(Protection.host(owner.url),request.getUrl().toString(),request.isForMainFrame())) {
                    String fixture = request.isForMainFrame() ? """ + json.dumps(PAGE) + """ : "";
                    return new WebResourceResponse("text/html","UTF-8",200,"OK",
                        Collections.singletonMap("Cache-Control","no-store"),
                        new java.io.ByteArrayInputStream(fixture.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                }"""),
    ]
    for old,new in changes:
        if text.count(old)!=1:
            raise RuntimeError("Review private probe against the changed browser")
        text = text.replace(old,new)
    import tab_probe
    text = text.replace('if (temporary) navigate("https://session.invalid/");',
        'if (temporary) navigate("https://session.invalid/");' + (tab_probe.START if transform is None else ''))
    text = text.replace('return new WebResourceResponse("text/html"', tab_probe.PAGE +
                        'return new WebResourceResponse("text/html"')
    if transform is None:
        import pip_probe
        text = pip_probe.instrument(text)
    activity.write_text(transform(text) if transform else text)
    subprocess.run(["bash","build.sh"],cwd=directory,check=True)
    return directory/"build/Reddy-Android-test.apk"


def run(smoke):
    if not os.environ.get("ANDROID_SERIAL","").startswith("emulator-"):
        raise SystemExit("This check requires a disposable emulator")
    package = "org.reddybrowser.probe" + uuid.uuid4().hex[:10]
    with tempfile.TemporaryDirectory() as folder:
        apk = build(Path(folder),package)
        subprocess.run(["adb","install","-t",str(apk)],check=True)
    smoke.PACKAGE = package
    try:
        def launch():
            smoke.adb("shell","am","start","-W","-n",package+"/.MainActivity")
            smoke.tap("Browser menu")
            smoke.tap("Switch profile · Personal")
            smoke.tap("Private")
            smoke.tap("Open Private")
            smoke.find("Fresh session")
            smoke.find("Reload")

        launch()
        smoke.tap("Protection")
        smoke.find("1\nAds")
        smoke.tap("Dismiss Protection")
        smoke.tap("Reload")
        smoke.find("Session retained")
        smoke.tap("Browser menu")
        smoke.tap("End Private")
        smoke.find("Search DuckDuckGo")
        launch()
        smoke.adb("shell","am","force-stop",package)
        launch()
        smoke.tap("Show tabs, 1 open")
        smoke.find("Switch to tab 1, Private tab")
        smoke.tap("Dismiss Tabs")
        import tab_probe
        tab_probe.run(smoke, package)
        import pip_probe
        pip_probe.run(smoke, package)
        print("Private cookies, DOM storage, blocking, exit and process-death isolation passed.")
    finally:
        smoke.PACKAGE = APP
        smoke.adb("uninstall",package)
