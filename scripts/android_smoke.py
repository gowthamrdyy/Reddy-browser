"""Exercise the actual APK with Android's accessibility tree in a fresh emulator."""
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PACKAGE = "org.reddybrowser.mobile"


def adb(*args):
    return subprocess.check_output(["adb", *map(str, args)], timeout=25, text=True)


def find(label, timeout=40, *, focused=False, expected_text=None):
    end = time.monotonic() + timeout
    counts = set()
    packages = set()
    dump_status = "no dump"
    while time.monotonic() < end:
        try:
            xml = adb("exec-out", "uiautomator", "dump", "/dev/tty")
        except (subprocess.TimeoutExpired, subprocess.CalledProcessError) as exc:
            dump_status = type(exc).__name__
            time.sleep(0.5)
            continue
        dump_status = "missing hierarchy"
        if "<hierarchy" in xml and "</hierarchy>" in xml:
            tree = ET.fromstring(xml[xml.index("<hierarchy"):xml.index("</hierarchy>") + len("</hierarchy>")])
            dump_status = "valid hierarchy"
            packages = {node.get("package", "") for node in tree.iter("node")}
            for node in tree.iter("node"):
                if node.get("package") != PACKAGE:
                    continue
                if re.fullmatch(r"Show tabs, [0-9]+ open", node.get("content-desc", "")):
                    counts.add(node.get("content-desc"))
                if focused and node.get("focused") != "true":
                    continue
                if expected_text is not None and node.get("text") != expected_text:
                    continue
                values = (node.get("text", ""), node.get("content-desc", ""))
                if any(value.casefold().split() == label.casefold().split() for value in values):
                    print("Found", label, flush=True)
                    return node
        time.sleep(0.5)
    raise TimeoutError(f"Missing visible control or content: {label}. Tab controls seen: {sorted(counts)}. Last dump: {dump_status}, packages: {sorted(packages)}, focus required: {focused}, checking text: {expected_text is not None}")


def tap(label):
    node = find(label)
    x, y, right, bottom = map(int, re.findall(r"-?\d+", node.get("bounds")))
    adb("shell", "input", "tap", (x + right) // 2, (y + bottom) // 2)


def restart_after_save(enabled):
    # The native save dialog stays modal until commit succeeds. Check the resulting
    # menu state before killing the process, not just the tap on the confirmation.
    tap("Browser menu")
    find("Restore tabs · " + ("On" if enabled else "Off"))
    adb("shell", "am", "force-stop", PACKAGE)
    if enabled and os.getenv("REDDY_REINSTALL_APK"):
        # Exercise a same-signer package replacement without clearing profile data.
        result=adb("install","--no-incremental","-r",os.environ["REDDY_REINSTALL_APK"])
        if "Success" not in result:
            raise AssertionError("In-place install failed")
    adb("shell", "am", "start", "-W", "-n", PACKAGE + "/.MainActivity")
    find("Show tabs, 1 open")
    if not enabled:
        find("Search DuckDuckGo")
        return
    try:
        find("https://example.org", timeout=20)
        find("Remove bookmark", timeout=10)
    except TimeoutError as exc:
        raise AssertionError("The saved origin or bookmarked URL was missing after restart") from exc
    try:
        find("Example Domain", timeout=60)
    except TimeoutError as exc:
        raise AssertionError("URL restored, but WebView did not expose the example page. Check network and rendering.") from exc


def main():
    if not os.environ.get("ANDROID_SERIAL", "").startswith("emulator-"):
        raise SystemExit("Choose a fresh test emulator using ANDROID_SERIAL")
    for key in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
        adb("shell", "settings", "put", "global", key, "0")
    adb("shell", "am", "start", "-W", "-n", PACKAGE + "/.MainActivity")
    find("Show tabs, 1 open")
    tap("New tab")
    tap("Open tab 1, New Tab")
    tap("Open tab 2, New Tab")
    tap("Show tabs, 2 open")
    tap("Close current")
    find("Show tabs, 1 open")
    tap("Protection")
    tap("VPN and network")
    find("Default routes and DNS")
    find("Selected sites")
    find("Android VPN settings")
    tap("Dismiss VPN and network")
    find("Show tabs, 1 open")
    tap("Choose search engine")
    tap("Google")
    find("Search Google")
    tap("Browser menu")
    tap("Settings")
    tap("Search engine · Google")
    tap("DuckDuckGo")
    tap("Browser menu")
    tap("Settings")
    tap("Website text · 100%")
    tap("125%")
    tap("Browser menu")
    tap("Settings")
    tap("Background · Munnar")
    tap("Twilight")
    tap("Search DuckDuckGo")
    find("Address and search", focused=True)
    adb("shell", "input", "text", "example.org")
    find("Address and search", focused=True, expected_text="example.org")
    adb("shell", "input", "keyevent", "KEYCODE_ENTER")
    find("https://example.org")
    find("Example Domain", timeout=60)
    tap("Browser menu")
    tap("Find in page")
    find("Next")
    tap("Done")
    tap("New tab")
    tap("Show tabs, 2 open")
    tap("Switch to tab 1, https://example.org")
    find("Example Domain")
    tap("Show tabs, 2 open")
    tap("Close tab 2")
    tap("Dismiss Tabs")
    find("Example Domain")
    tap("Add bookmark")
    find("Remove bookmark")
    tap("Show start page")
    tap("Bookmarks")
    tap("https://example.org/")
    find("Example Domain")
    tap("Browser menu")
    tap("Close tab")
    tap("Browser menu")
    tap("Reopen closed tab")
    find("Show tabs, 1 open")
    find("Example Domain")
    tap("Browser menu")
    tap("Settings")
    tap("Address bar · Top")
    tap("Browser menu")
    tap("Restore tabs · Off")
    tap("Turn on")
    restart_after_save(True)
    tap("Browser menu")
    tap("Settings")
    tap("Address bar · Bottom")
    tap("Browser menu")
    tap("Settings")
    tap("Background · Twilight")
    tap("Munnar")
    tap("Browser menu")
    tap("Settings")
    tap("Website text · 125%")
    tap("100%")
    tap("Browser menu")
    tap("Restore tabs · On")
    tap("Turn off")
    restart_after_save(False)
    tap("Bookmarks")
    tap("https://example.org/")
    find("Example Domain")
    tap("New tab")
    tap("Show tabs, 2 open")
    tap("Search tabs")
    adb("shell", "input", "text", "example")
    tap("Close tab 1")
    find("No matching tabs")
    tap("Dismiss Tabs")
    tap("Search DuckDuckGo")
    find("Address and search", focused=True)
    adb("shell", "input", "text", "exam")
    tap("Bookmark · example.org/")
    find("Example Domain", timeout=60)
    find("Remove bookmark")
    tap("Browser menu")
    tap("Switch profile · Personal")
    tap("Save open tabs")
    tap("Save")
    tap("Browser menu")
    tap("Switch profile · Personal")
    find("Restore backup · 1 tab")
    tap("Work")
    find("Reddy  /  Work · Use sample data")
    tap("Bookmarks")
    find("Use the star to save a page")
    tap("Dismiss Bookmarks")
    tap("Choose search engine")
    tap("Google")
    find("Search Google")
    tap("Browser menu")
    tap("Switch profile · Work")
    tap("Study")
    find("Reddy  /  Study · Use sample data")
    find("Search DuckDuckGo")
    tap("Browser menu")
    tap("Switch profile · Study")
    tap("Personal")
    find("Remove bookmark")
    tap("Show start page")
    find("Search DuckDuckGo")
    tap("Browser menu")
    tap("Switch profile · Personal")
    tap("Restore backup · 1 tab")
    find("Remove bookmark")
    find("Example Domain", timeout=60)
    tap("Browser menu")
    tap("Site controls")
    find("Camera and microphone blocked")
    tap("Pause history · Off")
    tap("Browser menu")
    tap("Site controls")
    find("Pause history · On")
    tap("Forget visits")
    tap("Forget")
    find("Remove bookmark")
    tap("Browser menu")
    tap("Switch profile · Personal")
    tap("Private")
    tap("Open Private")
    find("Private session · How it works")
    tap("Protection")
    find("1.1.1.1 with WARP")
    tap("Dismiss Protection")
    tap("Browser menu")
    tap("End Private")
    find("Remove bookmark")
    tap("Protection")
    switch = "Ad blocker for example.org"
    for expected in ("true", "false"):
        if find(switch).get("checked") != expected:
            raise AssertionError("Unexpected ad blocker switch state")
        tap(switch)
        find("Example Domain", timeout=60)
        tap("Protection")
    if find(switch).get("checked") != "true":
        raise AssertionError("Ad blocker did not turn back on")
    tap("Pause for example.org")
    tap("Protection paused")
    tap("Resume for example.org")
    find("Protection")
    print("Navigation, recovery, autocomplete, profiles and site controls passed.")


if __name__ == "__main__":
    try:
        main()
        if os.environ.get("GITHUB_ACTIONS") == "true":
            import private_probe
            import sys
            private_probe.run(sys.modules[__name__])
    except (TimeoutError, AssertionError):
        # Only report process status and numeric exit reasons, never visited URLs.
        for line in adb("shell","dumpsys","activity","exit-info",PACKAGE).splitlines():
            for reason in re.findall(r"\b(?:reason|subreason|status|importance)=\d+",line):
                print("Activity exit",reason,flush=True)
        for line in adb("shell", "dumpsys", "window", "windows").splitlines():
            if "mCurrentFocus=" in line or "mFocusedApp=" in line:
                print(line.strip(), flush=True)
        for line in adb("logcat", "-b", "crash", "-d", "-t", "300").splitlines():
            if any(tag in line for tag in ("AndroidRuntime","Fatal signal","Abort message","backtrace:", "libwebviewchromium")):
                print(line, flush=True)
        raise
