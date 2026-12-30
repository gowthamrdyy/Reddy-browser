"""Package the full inspected CEF application and its notices for test releases."""
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

target = sys.argv[1]
mac = target == "macosarm64"
root = Path("build") / target
app = root / (root / "report.txt").read_text().splitlines()[1]
out = root / "Reddy"
out.mkdir()
if mac:
    bundle = app.parents[2]
    assert bundle.name == "Reddy.app"
    subprocess.run(["ditto", str(bundle), str(out / bundle.name)], check=True)
else:
    assert app.name == "Reddy.exe" and (app.parent / "locales").is_dir()
    shutil.copytree(app.parent, out, dirs_exist_ok=True,
                    ignore=shutil.ignore_patterns("*.pdb", "*.ilk", "*.lib", "*.exp", "*.obj"))
# Ship fixed choices alongside the unmodified app bundle and sandbox helpers.
for mode in ("default", "work", "study", "private"):
    label = {"default": "Personal", "private": "Private"}.get(mode, mode.title())
    if mac:
        launcher = out / f"Reddy {label}.command"
        launcher.write_text(
            '#!/bin/sh\nset -eu\ncd "$(dirname "$0")"\n'
            f'export REDDY_PROFILE={mode}\nexec "./Reddy.app/Contents/MacOS/Reddy"\n',
            encoding="utf-8")
        launcher.chmod(0o755)
    else:
        launcher = out / f"Reddy {label}.cmd"
        launcher.write_bytes((
            '@echo off\r\nsetlocal\r\n'
            f'set "REDDY_PROFILE={mode}"\r\nstart "" "%~dp0Reddy.exe"\r\n'
        ).encode("ascii"))
# Explicit user handoff to Cloudflare. Never enable, enroll or change DNS on launch.
if mac:
    warp = out / "Open Cloudflare WARP.command"
    warp.write_text(
        '#!/bin/sh\nif [ -d "/Applications/Cloudflare WARP.app" ]; then\n'
        '  exec /usr/bin/open "/Applications/Cloudflare WARP.app"\nfi\n'
        'exec /usr/bin/open "https://one.one.one.one/"\n', encoding="utf-8")
    warp.chmod(0o755)
else:
    warp = out / "Open Cloudflare WARP.cmd"
    warp.write_bytes((
        '@echo off\r\nsetlocal\r\n'
        'set "CLIENT=%ProgramFiles%\\Cloudflare\\Cloudflare WARP\\Cloudflare WARP.exe"\r\n'
        'if exist "%CLIENT%" (\r\n  start "" "%CLIENT%"\r\n) else (\r\n'
        '  start "" "https://one.one.one.one/"\r\n)\r\n'
    ).encode("ascii"))
sdk = next(root.glob("cef_binary_*/LICENSE.txt"))
shutil.copyfile(sdk, out / "CEF-LICENSE.txt")
for doc in ("LICENSE", "THIRD_PARTY_NOTICES.md", "SECURITY.md", "RELEASE.md"):
    shutil.copyfile(doc, out / doc)
shutil.copyfile("docs/PRIVACY.md", out / "PRIVACY.md")
(out / "docs").mkdir(exist_ok=True)
for page in ("NETWORK_SCOPE.md", "VPN_PILOT.md"):
    shutil.copyfile("docs/" + page, out / "docs" / page)
shutil.copyfile("docs/Inter-LICENSE.txt", out / "Inter-LICENSE.txt")
name = "Reddy-" + target + ".zip"
if mac:
    subprocess.run(["ditto", "-c", "-k", "--keepParent", str(out), name], check=True)
else:
    shutil.make_archive(name[:-4], "zip", root, "Reddy")
with zipfile.ZipFile(name) as z:
    assert "Reddy/CEF-LICENSE.txt" in z.namelist()
    assert "Reddy/" + warp.name in z.namelist()
    assert ("Reddy/Reddy.app/Contents/MacOS/Reddy" if mac else "Reddy/Reddy.exe") in z.namelist()
    if z.testzip():
        raise RuntimeError("Damaged release archive")
