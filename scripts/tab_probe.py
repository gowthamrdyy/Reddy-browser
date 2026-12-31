"""Run only in private_probe's disposable emulator APK, with synthetic pages."""
from pathlib import Path
import subprocess
import time

START = '''
        if (!temporary && getIntent().getBooleanExtra("linkFixture",false)) {
            // Exercise the installed content provider without shipping a test entry point.
            try {
                android.graphics.Bitmap sample=android.graphics.Bitmap.createBitmap(2,2,android.graphics.Bitmap.Config.ARGB_8888);
                sample.eraseColor(android.graphics.Color.BLUE);
                android.net.Uri image=SharedImage.publish(this,sample);
                try(java.io.InputStream stream=getContentResolver().openInputStream(image)){
                    android.graphics.Bitmap decoded=android.graphics.BitmapFactory.decodeStream(stream);
                    if(decoded==null || decoded.getPixel(0,0)!=android.graphics.Color.BLUE)
                        throw new AssertionError("Image round trip failed");
                }
                try(android.os.ParcelFileDescriptor write=getContentResolver().openFileDescriptor(image,"w")){
                    throw new AssertionError("Image must be read only");
                }catch(java.io.FileNotFoundException expected){}
            }catch(java.io.IOException problem){throw new AssertionError(problem);}
            navigate("https://hold.invalid/");
        }
        if (!temporary && getIntent().getBooleanExtra("tabFixture",false)) {
            for (int i=0;i<12;i++) {
                if (i>0) addTab();
                navigate("https://tab"+i+".invalid/");
            }
            content.postDelayed(new Runnable() {
                int step;
                public void run() {
                    int index=(step*5)%12;
                    Tab target=tabs.get(index);
                    select(target);
                    content.postDelayed(()->{
                        if (tabs.size()!=12 || current!=target || !target.web.isShown() ||
                            !("https://tab"+index+".invalid/").equals(target.web.getUrl()))
                            throw new AssertionError("Incorrect selected tab "+index);
                        for(Tab other:tabs) if(other!=target && other.web.isShown())
                            throw new AssertionError("Overlapping pages");
                        if(++step<20) content.postDelayed(this,320);
                        else {
                            listTabs();
                            content.postDelayed(()->{
                                if (!masked(tabs.get(7)) || previews.get(tabs.get(7))!=null)
                                    throw new AssertionError("Form must stay hidden");
                                overview.heading.setText("20 switches passed");
                            },700);
                        }
                    },350);
                }
            },5500);
        }
'''

PAGE = '''
                    String domain=request.getUrl().getHost();
                    if("hold.invalid".equals(domain))
                        fixture="<meta name=viewport content='width=device-width'><a style='font-size:24px' href='https://hold.invalid/test.pdf'>Test PDF</a>";
                    if(domain!=null && domain.matches("tab[0-9]+[.]invalid")){
                        int n=Integer.parseInt(domain.substring(3,domain.indexOf('.')));
                        if(n==4)android.os.SystemClock.sleep(1500);
                        fixture="<meta name=viewport content='width=device-width'><title>Page "+n+
                            "</title><body style='font:48px sans-serif;background:hsl("+n*29+",60%,84%)'>"+
                            (n==3?"":"<article style=height:2800px>Page "+n+"</article>")+(n==5?"<video controls></video>":"")+
                            (n==7?"<input type=password>":"");
                    }
'''


def run(smoke, package):
    out = Path("build/tab-review")
    out.mkdir(exist_ok=True, parents=True)
    adb = smoke.adb
    try:
        import re
        adb("shell", "am", "force-stop", package)
        adb("shell", "am", "start", "-W", "-n", package + "/.MainActivity",
            "--ez", "linkFixture", "true")
        node = smoke.find("Test PDF")
        left, top, right, bottom = map(int, re.findall(r"-?\d+", node.get("bounds")))
        x, y = (left + right) // 2, (top + bottom) // 2
        adb("shell", "input", "swipe", x, y, x, y, 850)
        smoke.find("Open in background tab")
        smoke.find("Copy link")
        smoke.find("Share link")
        smoke.tap("Download link")
        smoke.find("Save to Downloads?")
        smoke.tap("Cancel")
        smoke.find("Test PDF")
        print("Read-only image round trip, long press and download cancellation passed", flush=True)
        for theme in ("no", "yes"):
            adb("shell", "am", "force-stop", package)
            adb("shell", "cmd", "uimode", "night", theme)
            time.sleep(1)
            path = "/sdcard/reddy-tabs-" + theme + ".mp4"
            recorder = subprocess.Popen(["adb", "shell", "screenrecord", "--time-limit", "28",
                                         "--size", "540x1080", path])
            try:
                adb("shell", "am", "start", "-W", "-n", package + "/.MainActivity",
                    "--ez", "tabFixture", "true")
                smoke.find("20 switches passed", timeout=50)
                print("20/12 selection and password mask passed, night =", theme, flush=True)
            finally:
                recorder.wait(timeout=35)
                if recorder.returncode == 0:
                    adb("pull", path, str(out / ("night-" + theme + ".mp4")))
                    adb("shell", "rm", path)
    finally:
        adb("shell", "cmd", "uimode", "night", "no")
