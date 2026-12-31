"""Compare the desktop pin to official CEF stable standard kits without changing it."""
import json
from pathlib import Path
import re
import sys
import urllib.request

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "browser/desktop"))
from build import VERSION, DIST


def latest(index):
    def releases(platform):
        return {v["cef_version"] for v in index[platform]["versions"]
                if v.get("channel") == "stable" and any(f.get("type") == "standard" for f in v["files"])}

    def order(version):
        match = re.fullmatch(r"(\d+\.\d+\.\d+)\+g[0-9a-f]+\+chromium-(\d+\.\d+\.\d+\.\d+)", version)
        if not match:
            return ()
        return tuple(map(int, (match[2] + "." + match[1]).split(".")))

    common = releases("macosarm64") & releases("windows64")
    return max((v for v in common if order(v) > order(VERSION)), key=order, default=None)


if __name__ == "__main__":
    print("Current CEF pin:", VERSION)
    try:
        with urllib.request.urlopen(DIST+"index.json", timeout=20) as response:
            candidate = latest(json.load(response))
        if candidate:
            print("::warning::Review newer CEF kit on both platforms:", candidate)
        else:
            print("No newer shared stable standard kit found.")
    except (OSError, ValueError, KeyError, TypeError) as error:
        print("::warning::CEF version check unavailable:", type(error).__name__)
