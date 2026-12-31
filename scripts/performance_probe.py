"""Compare two Android revisions on one disposable emulator. No browsing data."""
import json
import os
from pathlib import Path
import re
import statistics
import subprocess
import tempfile
import time
import uuid

import private_probe

# Test-only fixture. The ordinary APK has no intent flag or benchmarking endpoint.
FIXTURE = '''
    private void awaitProbe(java.util.function.BooleanSupplier ready,String step,Runnable next){
        long deadline=android.os.SystemClock.uptimeMillis()+9000;
        content.post(new Runnable(){
            public void run(){
                if(ready.getAsBoolean()){next.run();return;}
                if(android.os.SystemClock.uptimeMillis()>=deadline){
                    android.util.Log.e("ReddyBench","Failed step "+step);
                    throw new AssertionError(step);
                }
                content.postDelayed(this,120);
            }
        });
    }
    private void measureTabs() {
        final long launched=android.os.SystemClock.uptimeMillis();
        content.postOnAnimation(()->content.postOnAnimation(()->{
            long ui=android.os.SystemClock.uptimeMillis()-launched;
            int loaded=0;
            for(Tab t:tabs)if(t.web!=null)loaded++;
            if(loaded!=1 || current!=tabs.get(tabs.size()-1))throw new AssertionError("Eager restore");
            long cpu=android.os.Process.getElapsedCpuTime();
            content.postDelayed(()->{
                long cpuDelta=android.os.Process.getElapsedCpuTime()-cpu;
                long pss=android.os.Debug.getPss();
                final ArrayList<Long> latencies=new ArrayList<>();
                content.post(new Runnable(){
                    int n;
                    public void run(){
                        if(tabs.size()==1 || n==20){
                            android.util.Log.i("ReddyBench",ui+" "+cpuDelta+" "+pss+" "+latencies);
                            return;
                        }
                        long start=android.os.SystemClock.uptimeMillis();
                        Tab next=tabs.get((n++ * 3)%tabs.size());
                        select(next);
                        content.postOnAnimation(()->content.postOnAnimation(()->{
                            if(current!=next || !next.web.isShown())throw new AssertionError("Wrong tab");
                            latencies.add(android.os.SystemClock.uptimeMillis()-start);
                            content.postDelayed(this,170);
                        }));
                    }
                });
            },3000);
        }));
    }
'''


def instrument(text):
    index = text.index("    private void appendSession(")
    fixture = FIXTURE
    if "private void scanIdle()" in text:
        fixture = fixture.replace('android.util.Log.i("ReddyBench",ui+" "+cpuDelta+" "+pss+" "+latencies);', '''
                            Runnable report=()->android.util.Log.i("ReddyBench",ui+" "+cpuDelta+" "+pss+" "+latencies);
                            if(tabs.size()<10){report.run();return;}
                            Tab article=tabs.get(1);
                            select(article);
                            awaitProbe(()->article.web!=null && article.committed && article.percent==100 &&
                                article.web.getContentHeight()>600 && !masked(article), "article ready", ()->{
                            article.web.scrollTo(0,300);
                            awaitProbe(()->article.web.getScrollY()>0,"article scrolled",()->{
                            select(tabs.get(0));
                            sleepMinutes=5;
                            tabs.get(2).transfer=true;
                            tabs.get(4).capture=true;
                            tabs.get(6).pinned=true;
                            stayAwake.add(LibraryData.site(tabs.get(8).url));
                            content.postDelayed(()->{
                                for(Tab t:tabs)t.idleAt=android.os.SystemClock.elapsedRealtime()-310000;
                                awaitProbe(()->{
                                    if(article.sleeping && article.web==null)return true;
                                    scanIdle();
                                    return false;
                                },"idle article asleep",()->{
                                    for(int k:new int[]{0,2,4,5,6,7,8})
                                        if(tabs.get(k).web==null)throw new AssertionError("Protected tab slept "+k);
                                    select(article);
                                    awaitProbe(()->article.web!=null && !article.sleeping && article.web.getScrollY()>0,
                                        "wake position restored",report);
                                });
                            },600);
                            });
                            });
        ''')
    text = text[:index] + fixture + text[index:]
    begin = text.index("        Session previous =", text.index("private void startBrowser()"))
    end = text.index("else appendSession(previous);", begin)+len("else appendSession(previous);")
    return text[:begin]+'''
        int total=getIntent().getIntExtra("tabs",1);
        ArrayList<String> urls=new ArrayList<>();
        for(int i=0;i<total;i++)urls.add("https://tab"+i+".invalid/");
        preferences.edit().putBoolean("restore",true).apply();
        Session previous=Session.read(Session.write(urls,total-1));
        appendSession(previous);
        measureTabs();
''' + text[end:]


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=40, text=True)


def record(pkg, count):
    def start():
        log = adb("shell", "am", "start", "-W", "-n", pkg+"/.MainActivity", "--ei", "tabs", str(count))
        if not re.search(r"Status:\s*ok\b",log):
            raise RuntimeError("Android activity launch did not report success")
        # Android may bring an existing task forward without TotalTime. Never
        # mix WaitTime, process startup and unknown values in the same median.
        timing = re.search(r"TotalTime:\s*(\d+)", log)
        return int(timing[1]) if timing else None
    adb("shell", "am", "force-stop", pkg)
    adb("logcat", "-c")
    cold = start()
    for _ in range(130):
        time.sleep(.5)
        log = adb("logcat", "-d", "-s", "ReddyBench:I")
        failure = re.search(r"ReddyBench\s*:\s*Failed step ([a-z ]+)",log)
        if failure:
            raise RuntimeError(failure[1])
        match = re.search(r"ReddyBench\s*:\s*(\d+) (\d+) (\d+) (\[.*?\])", log)
        if match:
            break
    else:
        crash = adb("logcat", "-b", "crash", "-d", "-t", "80")
        # The isolated emulator never opens remote pages. Report the exception class only.
        cause = re.search(r"AndroidRuntime:\s+([\w.]+(?:Exception|Error))\b", crash)
        raise RuntimeError(f"{count} tabs: " + (cause[1] if cause else "no completed workload"))
    adb("shell", "input", "keyevent", "HOME")
    time.sleep(.8)
    warm = start()
    switches = json.loads(match[4])
    return dict(cold_ms=cold, resume_ms=warm, ui_two_frames_ms=int(match[1]),
                app_cpu_over_3s_ms=int(match[2]), app_pss_kib=int(match[3]),
                switch_median_ms=statistics.median(switches) if switches else None,
                slowest_switch_ms=max(switches, default=None), battery=None, gpu=None)


def run(root, out):
    installed = False
    previous = private_probe.ANDROID
    pkg = "org.reddybrowser.bench"+uuid.uuid4().hex[:10]
    private_probe.ANDROID = root
    try:
        with tempfile.TemporaryDirectory() as tmp:
            apk = private_probe.build(Path(tmp), pkg, transform=instrument)
            adb("install","-t",str(apk))
            installed = True
        for count in (1,10):
            rows = [record(pkg, count) for _ in range(5)]
            medians = {k:statistics.median(row[k] for row in rows) if all(row[k] is not None for row in rows) else None
                       for k in rows[0]}
            out[count] = dict(runs=rows, medians=medians,
                              worst_ms=max((r["slowest_switch_ms"] for r in rows if r["slowest_switch_ms"]), default=None))
    finally:
        private_probe.ANDROID = previous
        if installed:
            adb("uninstall",pkg)


if __name__ == "__main__":
    if not os.getenv("ANDROID_SERIAL","").startswith("emulator-"):
        raise SystemExit("Select a disposable Android emulator")
    data = {"baseline":"ee1449422c2b71d200682d9c1e6d674c06d14bc9", "candidate":os.getenv("GITHUB_SHA","workspace")}
    for key, path in [("before",Path("baseline/android")), ("after",private_probe.ANDROID)]:
        data[key] = {}
        try:
            run(path, data[key])
        except Exception as exc:
            import traceback
            traceback.print_exc()
            data[key]["error"] = str(exc)
        Path("performance.json").write_text(json.dumps(data,indent=2))
    if any("error" in data[group] for group in ("before","after")):
        raise SystemExit("A measurement failed. See performance.json")
    report = ["## Reddy Android performance versus build 58",
              "Five runs each on one emulator. Negative changes mean a smaller measurement.",
              "", "| Tabs | Metric | Before | After | Change |", "|---|---|---|---|---|"]
    for count in (1,10):
        first,second = data["before"][count],data["after"][count]
        for key,base in first["medians"].items():
            value=second["medians"][key]
            if base is None or value is None:
                report.append(f"| {count} | {key} | {base if base is not None else 'unknown'} | {value if value is not None else 'unknown'} | — |")
            else:
                report.append(f"| {count} | {key} | {base} | {value} | {value-base:+.1f} |")
        if count==10:
            report.append(f"| 10 | worst switch (ms) | {first['worst_ms']} | {second['worst_ms']} | — |")
    report += ["", "Switch latency covers two UI frames. Physical display FPS, GPU and battery are unmeasured."]
    print("\n".join(report))
    if os.getenv("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"],"a",encoding="utf8") as summary:
            print("\n".join(report),file=summary)
