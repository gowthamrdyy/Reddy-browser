"""Create and inspect a Finder-ready DMG from the inspected Apple Silicon build."""
import json
import plistlib
import os
import re
from pathlib import Path
import shutil
import subprocess
import tempfile

from dmgbuild import build_dmg
from ds_store import DSStore


def run(*args):
    subprocess.run(args, check=True)


def main():
    # Use the same identity for every nested component across local upgrades.
    identity = os.environ.get("REDDY_MAC_SIGN_IDENTITY", "-")
    if identity != "-" and not re.fullmatch(r"[0-9a-fA-F]{40}", identity):
        raise ValueError("Expected a codesigning certificate SHA-1 fingerprint")
    version = json.loads(Path("package.json").read_text())["version"]
    source = Path("build/macosarm64/Reddy")
    output = Path(f"Reddy-{version}-arm64.dmg").resolve()
    with tempfile.TemporaryDirectory() as temp:
        stage = Path(temp) / "image"
        stage.mkdir()
        app = stage / "Reddy.app"
        run("ditto", source / app.name, app)
        with (app / "Contents/Info.plist").open("rb") as handle:
            info = plistlib.load(handle)
        for key in ("NSCameraUsageDescription", "NSMicrophoneUsageDescription"):
            if not info.get(key):
                raise ValueError(f"Missing macOS consent description: {key}")
        run("lipo", app / "Contents/MacOS/Reddy", "-verify_arch", "arm64")
        # Keep the notices with the installed application and seal them before signing.
        notices = app / "Contents/Resources/Notices"
        notices.mkdir(exist_ok=True)
        for item in source.iterdir():
            if item.suffix in {".md", ".txt"} or item.name == "LICENSE":
                shutil.copyfile(item, notices / item.name)
        if not (notices / "CEF-LICENSE.txt").is_file():
            raise ValueError("Missing CEF license")
        framework = app / "Contents/Frameworks/Chromium Embedded Framework.framework"
        run("codesign", "--force", "--sign", identity, "--timestamp=none", framework)
        for bundle in sorted((app / "Contents/Frameworks").glob("*.app")):
            run("codesign", "--force", "--sign", identity, "--timestamp=none", bundle)
        run("codesign", "--force", "--sign", identity, "--timestamp=none", app)
        run("codesign", "--verify", "--deep", "--strict", app)
        identity_report = subprocess.check_output(
            ["codesign", "--display", "--verbose=4", str(app)], stderr=subprocess.STDOUT, text=True)
        if "Identifier=" + info["CFBundleIdentifier"] + "\n" not in identity_report:
            raise ValueError("Signed identifier does not match Info.plist")
        if identity == "-":
            print("::warning::Ad-hoc Mac build. Updates may require fresh Keychain consent.")
        elif "Signature=adhoc" in identity_report:
            raise ValueError("Expected an identity-signed Mac build")
        # dmgbuild combines this pair into a multi-resolution Finder TIFF.
        background = stage / "window.png"
        for edge, name in [(720, background), (1440, stage / "window@2x.png")]:
            run("sips", "-s", "format", "png", "--resampleWidth", str(edge),
                "design/install/window.jpg", "--out", name)
        # Repacking a verified ZIP must use its own app icon, even on a clean runner.
        icon = Path("build/icons/Reddy.icns")
        if not icon.is_file():
            icon, = (app / "Contents/Resources").glob("*.icns")
        locations = {"Reddy.app": (180, 236), "Applications": (540, 236)}
        build_dmg(str(output), "Reddy Browser", settings={
            "format": "UDZO", "filesystem": "HFS+",
            "files": [str(app)], "symlinks": {"Applications": "/Applications"},
            "background": str(background), "icon": str(icon.resolve()),
            "icon_locations": locations, "window_rect": ((120, 96), (720, 460)),
            "arrange_by": None, "default_view": "icon-view", "grid_spacing": 80,
            "show_status_bar": False, "show_toolbar": False, "show_tab_view": False,
            "show_pathbar": False, "show_sidebar": False, "show_icon_preview": False,
            "icon_size": 100, "text_size": 13, "label_pos": "bottom",
        })
        run("hdiutil", "verify", output)
        mount = Path(temp) / "review"
        mount.mkdir()
        run("hdiutil", "attach", "-readonly", "-nobrowse", "-mountpoint", mount, output)
        try:
            if os.readlink(mount / "Applications") != "/Applications":
                raise ValueError("Wrong installation destination")
            if not (mount / ".background.tiff").is_file() or not (mount / ".VolumeIcon.icns").is_file():
                raise ValueError("Missing Finder artwork")
            with DSStore.open(str(mount / ".DS_Store"), "r") as layout:
                for item, point in locations.items():
                    if tuple(layout[item]["Iloc"]) != point:
                        raise ValueError("Unexpected icon position for " + item)
            run("codesign", "--verify", "--deep", "--strict", mount / "Reddy.app")
            print("Verified mounted application, artwork and Finder drag targets")
        finally:
            run("hdiutil", "detach", mount)
        print(output.name)


if __name__ == "__main__":
    main()
