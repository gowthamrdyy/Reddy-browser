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
sdk = next(root.glob("cef_binary_*/LICENSE.txt"))
shutil.copyfile(sdk, out / "CEF-LICENSE.txt")
for doc in ("LICENSE", "THIRD_PARTY_NOTICES.md", "SECURITY.md", "RELEASE.md"):
    shutil.copyfile(doc, out / doc)
name = "Reddy-" + target + ".zip"
if mac:
    subprocess.run(["ditto", "-c", "-k", "--keepParent", str(out), name], check=True)
else:
    shutil.make_archive(name[:-4], "zip", root, "Reddy")
with zipfile.ZipFile(name) as z:
    assert "Reddy/CEF-LICENSE.txt" in z.namelist()
    assert ("Reddy/Reddy.app/Contents/MacOS/Reddy" if mac else "Reddy/Reddy.exe") in z.namelist()
    if z.testzip():
        raise RuntimeError("Damaged release archive")
