"""Disposable emulator APK only. Verify media time advances after pressing Home."""
import json
import time

# Original silent 192x108 VP8 test card, 4 fps. No external media requests.
CLIP = (
    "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"
    "ggG+"
)
PAGE = """<!doctype html><meta name=viewport content="width=device-width">
<button style="font-size:24px" onclick="v.play()">Play test video</button>
<video id=v playsinline style="display:block;width:100%" onplaying="document.querySelector('button').textContent='Video running'"
src="data:video/webm;base64,""" + CLIP + """"></video>"""


def instrument(text):
    text = text.replace('String domain=request.getUrl().getHost();',
        'String domain=request.getUrl().getHost();\n'
        '                    if("video.invalid".equals(domain))fixture=' + json.dumps(PAGE) + ';')
    text = text.replace('if (!temporary && getIntent().getBooleanExtra("tabFixture",false))',
        'if (!temporary && getIntent().getBooleanExtra("videoFixture",false)) navigate("https://video.invalid/");\n'
        '        if (!temporary && getIntent().getBooleanExtra("tabFixture",false))')
    hook = """
                if(getIntent().getBooleanExtra("videoFixture",false)){
                    WebView player=pipWeb;
                    player.evaluateJavascript("document.querySelector('video').pause()",null);
                    for(int delay:new int[]{3200,5200}){
                        root.postDelayed(()->{
                            if(livePip())player.evaluateJavascript(
                                "document.querySelector('video').currentTime",
                                seconds->android.util.Log.i("ReddyPlayback","clock "+delay+" "+seconds));
                        },delay);
                    }
                }
"""
    return text.replace("pipWeb.onResume();", "pipWeb.onResume();" + hook)


def run(smoke, package):
    adb = smoke.adb
    adb("shell", "am", "force-stop", package)
    adb("shell", "am", "start", "-W", "-n", package + "/.MainActivity", "--ez", "videoFixture", "true")
    smoke.tap("Play test video")
    smoke.find("Video running")
    time.sleep(2)
    pid = adb("shell", "pidof", "-s", package).strip()
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    time.sleep(8)
    logs = adb("logcat", "-d", "--pid=" + pid, "-s", "ReddyPlayback:I", "-v", "raw")
    samples = {}
    for line in logs.splitlines():
        if line.startswith("clock "):
            _, delay, seconds = line.split()
            samples[int(delay)] = float(seconds)
    if not {3200,5200}.issubset(samples) or samples[5200]-samples[3200] < 0.8:
        raise AssertionError(f"PiP clock did not advance after Home: {samples}")
    print("PiP recovery after Home passed", samples, flush=True)
