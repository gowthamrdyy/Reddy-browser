from pathlib import Path
from playwright.sync_api import sync_playwright
import shutil,sys
sys.path.insert(0,str(Path("browser/desktop").resolve()))
import build
dest=Path('out/ReddyStart.html').absolute()
dest.parent.mkdir(exist_ok=True)
dest.write_text(build.landing())
with sync_playwright() as w:
 b=w.chromium.launch(executable_path=shutil.which('google-chrome'))
 p=b.new_page(viewport=dict(width=1280,height=720))
 p.set_default_timeout(7000)
 errors=[]
 p.on('pageerror',lambda e:errors.append(str(e)))
 p.goto(dest.as_uri())
 print('load',errors)
 if p.is_visible('#welcome'):p.click('#skipSetup')
 for width in [1280,820,390]:
  p.set_viewport_size({'width':width,'height':720})
  if width==1280:p.screenshot(animations='disabled',path='out/new-tab.png')
  p.click('#account')
  assert p.is_visible('#accountPanel')
  assert p.locator('#accountPanel a').count()==4
  if width==1280:p.screenshot(animations='disabled',path='out/home.png')
  assert p.locator('#accountPanel').bounding_box()['y'] > p.locator('#account').bounding_box()['y']+40
  p.keyboard.press("Escape")
  p.click('#campus')
  if width==1280:p.screenshot(animations='disabled',path='out/apps.png')
  p.click('#pinPortal')
  assert p.is_visible('#edit')
  p.click('#cancelEdit')
  p.click('#custom')
  p.click('#connect')
  assert p.is_visible('#connection')
  p.click('#closeConnect')
  p.click('#close')
  assert not p.is_visible('.tools')
  print(width,'pass')
 p.goto(dest.as_uri()+'#private');p.reload()
 assert not p.is_visible('#account')
 print('private pass',errors)
 assert not errors
