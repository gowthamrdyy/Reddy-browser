"""Create a signed test DMG from the inspected Apple Silicon build."""
import json
import plistlib
import os
import re
from pathlib import Path
import shutil
import subprocess
import tempfile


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
        (stage / "Applications").symlink_to("/Applications")
        notes = stage / "Notices"
        notes.mkdir()
        for item in source.iterdir():
            if item.suffix in {".md", ".txt"} or item.name == "LICENSE":
                shutil.copyfile(item, notes / item.name)
        (stage / "Read me.txt").write_text(
            f"Reddy {version} for Apple Silicon\n\n"
            "Drag Reddy to Applications. This stable build is ad-hoc signed and is not notarized. "
            "Keep macOS security settings enabled. Use sample data only.\n")
        run("hdiutil", "create", "-volname", "Reddy Browser", "-format", "UDZO",
            "-fs", "HFS+", "-srcfolder", stage, output)
        run("hdiutil", "verify", output)
        print(output.name)


if __name__ == "__main__":
    main()
