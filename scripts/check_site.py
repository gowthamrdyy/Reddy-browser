"""Exercise the static download site without contacting the release API."""
from pathlib import Path
from playwright.sync_api import sync_playwright, expect

url = Path('docs/index.html').resolve().as_uri()
with sync_playwright() as p:
    browser = p.chromium.launch(channel='chrome', chromium_sandbox=True)
    # Check automatic playback on entry and refresh, separately from manual replay.
    for width, height in [(1440, 900), (390, 844)]:
        page = browser.new_page(viewport=dict(width=width, height=height), reduced_motion='no-preference',
                                is_mobile=width==390, has_touch=width==390)
        errors = []
        page.on('pageerror', lambda error: errors.append(error))
        page.route('https://api.github.com/**', lambda route: route.abort())
        page.goto(url)
        cover = page.locator('#flight')
        expect(cover).to_be_visible()
        expect(page.locator('.sound')).to_have_attribute('aria-pressed', 'false')
        print('Intro layout',width,page.evaluate("""() => ({
            innerWidth, scrollWidth: document.documentElement.scrollWidth, visualWidth:visualViewport.width,
            rects:['#flight','#valley','.sound','#skip','.hero'].map(s=>[s,document.querySelector(s).getBoundingClientRect().toJSON()])
        })"""),flush=True)
        page.wait_for_timeout(1150)
        page.screenshot(path=f'build/start-sunrise-{width}.png')
        page.wait_for_timeout(635)
        page.screenshot(path=f'build/start-comet-{width}.png')
        expect(cover).to_be_hidden(timeout=7000)
        expect(page.locator('.intro')).to_be_visible()
        page.wait_for_timeout(600)
        page.screenshot(path=f'build/start-arrival-{width}.png')
        assert page.evaluate('document.documentElement.scrollWidth <= document.documentElement.clientWidth')
        assert page.locator('#watch').bounding_box()['y'] < height
        page.reload()
        expect(cover).to_be_visible()
        expect(page.locator('.sound')).to_have_attribute('aria-pressed', 'false')
        page.locator('#skip').click()
        expect(cover).to_be_hidden()
        page.locator('#replay').click()
        expect(cover).to_be_visible()
        expect(page.locator('.sound')).to_have_attribute('aria-pressed', 'true')
        if width == 390:
            page.locator('.sound').tap(timeout=2500)
        else:
            page.locator('.sound').click(timeout=2500)
        expect(page.locator('.sound')).to_have_attribute('aria-pressed', 'false')
        page.locator('#skip').click()
        expect(cover).to_be_hidden()
        expect(page.locator('#replay')).to_be_focused()
        page.locator('#replay').click()
        page.keyboard.press('Escape')
        expect(cover).to_be_hidden()
        page.goto('about:blank')
        page.goto(url + '#download')
        expect(cover).to_be_hidden()
        page.reload()
        expect(cover).to_be_visible()
        page.locator('#skip').click()
        expect(cover).to_be_hidden()
        assert not errors, errors
        page.close()
    for w,h in [(1440,900),(900,800),(390,844),(320,650)]:
        page = browser.new_page(viewport=dict(width=w,height=h),
            reduced_motion='reduce' if w < 500 else 'no-preference')
        errors = []
        page.on('pageerror', lambda error: errors.append(error))
        page.on('pageerror', lambda error: print(error.stack))
        release = dict(tag_name='v1.0.0-build.63', prerelease=True, draft=False, assets=[])
        page.route('https://api.github.com/**', lambda route: route.fulfill(
            json=release, headers={'Access-Control-Allow-Origin':'*'}))
        page.goto(url)
        if w < 500:
            expect(page.locator('#flight')).to_be_hidden()
        elif page.locator('#flight').is_visible():
            page.locator('#skip').click()
        page.wait_for_timeout(950)
        assert page.evaluate('document.documentElement.scrollWidth <= innerWidth')
        assert not page.locator('[data-file][href]').count()
        release['assets'] = [dict(name=name, size=100, state='uploaded')
            for name in ['SHA256SUMS.txt','Reddy-Mac-arm64.dmg','Reddy-Windows-x64-Setup.exe','Reddy-Android.apk']]
        page.reload()
        if w >= 500:
            page.locator('#skip').click()
        else:
            expect(page.locator('#flight')).to_be_hidden()
        page.wait_for_timeout(350)
        assert not page.locator('[data-file][href]').count()
        release['prerelease'] = False
        page.reload()
        if w >= 500:
            page.locator('#skip').click()
        expect(page.locator('[data-file][href]')).to_have_count(4)
        page.wait_for_timeout(1100)
        page.screenshot(path=f'build/start-site-{w}.png', full_page=True)
        page.screenshot(path=f'build/start-hero-{w}.png')
        assert page.locator('#watch').bounding_box()['y'] < h
        assert page.locator('.actions').bounding_box()['y'] + 44 < page.locator('.horizon').bounding_box()['y']
        page.locator('#watch').click()
        expect(page.locator('#tour')).to_be_visible()
        if w >= 500:
            page.locator('#pause').click()
            expect(page.locator('#pause')).to_have_text('Play')
        page.get_by_label("Next scene").click()
        expect(page.locator('#sceneCount')).to_have_text('02 / 03')
        page.wait_for_timeout(500)
        page.locator('#tour').screenshot(path=f'build/start-film-{w}.png')
        page.get_by_label("Previous scene").click()
        expect(page.locator('#sceneCount')).to_have_text('01 / 03')
        page.keyboard.press('ArrowLeft')
        expect(page.locator('#sceneCount')).to_have_text('03 / 03')
        page.get_by_label("Close tour").click()
        expect(page.locator('#watch')).to_be_focused()
        page.keyboard.press("Control+k")
        expect(page.locator('#palette')).to_be_visible()
        page.locator('#palette input').fill('islands')
        expect(page.locator('.results a:visible')).to_have_count(1)
        page.keyboard.press('ArrowDown')
        expect(page.locator('.results a:visible')).to_be_focused()
        page.keyboard.press('ArrowUp')
        expect(page.locator('#palette input')).to_be_focused()
        page.keyboard.press('Escape')
        expect(page.locator('#palette')).to_be_hidden()
        page.locator('.motion').click()
        page.locator('.motion').click()
        if w==1440:
            print("Interactive WebGL rendering",page.locator('.object.ready').count())
            if page.locator('.object.ready').count():
                page.locator('#bird').press('ArrowRight')
                page.locator('#bird').press('Home')
        if w < 500:
            page.locator('#menu').click()
            page.locator('nav a[href="#features"]').click()
            expect(page.locator('nav')).to_be_hidden()
        if w==1440:
            page.mouse.move(200,225)
            expect(page.locator('#cursor')).to_have_css('opacity','1')
            page.locator('nav a[href="#compare"]').hover()
            expect(page.locator('#cursor')).to_have_class('over')
        page.get_by_text('Lantern',exact=True).click()
        expect(page.locator('.scene')).to_have_attribute('src','lantern.webp')
        page.locator('.modes button').nth(0).click()
        page.get_by_text('Group by website',exact=True).click()
        expect(page.locator('.islands')).to_have_class('panel islands active')
        page.locator('.modes button').nth(1).press('Enter')
        page.get_by_text('Switch to College',exact=True).click()
        expect(page.locator('.inbox b')).to_have_text('College')
        page.locator('.modes button').nth(2).click()
        page.get_by_text('Float over notes',exact=True).click()
        expect(page.locator('.video')).to_have_class('panel video active')
        page.wait_for_timeout(1200)
        expect(page.locator('.video')).to_be_visible()
        page.locator('.stage').screenshot(path=f'build/start-tour-{w}.png')
        expect(page.locator('#about img')).to_have_count(1)
        expect(page.locator('#about img')).to_have_attribute('src','gowtham-3.jpg')
        page.wait_for_function('Array.from(document.images).every(i=>i.naturalWidth>0)')
        if w == 320:
            page.unroute('https://api.github.com/**')
            page.route('https://api.github.com/**',lambda route:route.abort())
            page.add_init_script('HTMLCanvasElement.prototype.getContext=()=>null')
            page.reload()
            expect(page.locator('.backup')).to_be_visible()
            expect(page.locator('[data-file][href]')).to_have_count(4)
            for link in page.locator('[data-file]').all():
                expect(link).to_have_attribute('href', 'https://github.com/gowthamrdyy/Reddy-browser/releases/tag/v1.0.0-build.63')
        assert not errors, errors
        page.close()
    browser.close()
