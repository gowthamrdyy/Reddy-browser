"""Check build products without distributing a native runtime or private logs."""
import sys
from pathlib import Path

target = sys.argv[1]
root = Path('build') / target
mac = target.startswith('macos')
candidates = [p for p in (root / 'native').rglob('Reddy.app' if mac else 'Reddy.exe')
              if 'Release' in p.parts]
if not candidates:
    raise SystemExit('Missing native Reddy output')
app = candidates[0]
files = [app / 'Contents/MacOS/Reddy', app / 'Contents/Resources/ReddyStart.html',
         app / 'Contents/Frameworks/Chromium Embedded Framework.framework'] if mac else [
         app, app.with_suffix('.dll'), app.parent / 'libcef.dll', app.parent / 'ReddyStart.html']
for file in files:
    if not file.exists():
        raise SystemExit('Missing ' + file.name)
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "browser/desktop"))
from build import landing

page = next(p for p in files if p.name == "ReddyStart.html")
if page.read_text(encoding="utf-8") != landing():
    raise SystemExit("Bundled start page does not match this checkout")
photos = list(Path('themes').rglob('*.webp'))
if len(photos) != 38 or any((page.parent / p).read_bytes() != p.read_bytes() for p in photos):
    raise SystemExit("Incomplete theme bundle")
report = 'Build output check only. Launch and sandbox status unverified.\n'
report += '\n'.join(str(p.relative_to(root)) for p in files)
(root / 'report.txt').write_text(report, encoding='utf-8')
print(report)
