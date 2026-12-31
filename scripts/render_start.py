"""Render the exact desktop launch page for testing without a native SDK."""
from pathlib import Path
import sys

root = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(root / "browser/desktop"))
from build import landing

out = root / "build/Reddy-Desktop-Start.html"
out.parent.mkdir(exist_ok=True)
out.write_text(landing(), encoding="utf-8")
if (root/'themes').is_dir():
    import shutil
    shutil.copytree(root/'themes',out.parent/'themes',dirs_exist_ok=True)
print(out)
