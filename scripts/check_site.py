"""Exercise the static download site without contacting the release API."""
from pathlib import Path
from playwright.sync_api import sync_playwright, expect

url = Path('docs/index.html').resolve().as_uri()
with sync_playwright() as p:
    browser = p.chromium.launch(channel='chrome', chromium_sandbox=True)
    for w,h in [(1440,900),(900,800),(390,844),(320,650)]:
        page = browser.new_page(viewport=dict(width=w,height=h),
            reduced_motion='reduce' if w < 500 else 'no-preference')
        errors = []
        page.on('pageerror', lambda error: errors.append(error))
        page.on('pageerror', lambda error: print(error.stack))
        release = dict(tag_name='v1.0.0-build.62', prerelease=True, draft=False, assets=[])
        page.route('https://api.github.com/**', lambda route: route.fulfill(
            json=release, headers={'Access-Control-Allow-Origin':'*'}))
        page.goto(url)
        page.wait_for_timeout(950)
        assert page.evaluate('document.documentElement.scrollWidth <= innerWidth')
        assert not page.locator('[data-file][href]').count()
        release['assets'] = [dict(name=name, size=100, state='uploaded')
            for name in ['SHA256SUMS.txt','Reddy-Mac-arm64.dmg','Reddy-Windows-x64-Setup.exe','Reddy-Android.apk']]
        page.reload()
        page.wait_for_timeout(350)
        assert not page.locator('[data-file][href]').count()
        release['prerelease'] = False
        page.reload()
        expect(page.locator('[data-file][href]')).to_have_count(4)
        page.wait_for_timeout(1100)
        page.screenshot(path=f'build/start-site-{w}.png', full_page=True)
        page.screenshot(path=f'build/start-hero-{w}.png')
        page.locator('#watch').click()
        expect(page.locator('#tour')).to_be_visible()
        page.get_by_label("Next scene").click()
        expect(page.locator('#sceneCount')).to_have_text('02 / 03')
        page.wait_for_timeout(500)
        page.locator('#tour').screenshot(path=f'build/start-film-{w}.png')
        page.get_by_label("Previous scene").click()
        page.get_by_label("Close tour").click()
        page.keyboard.press("Control+k")
        expect(page.locator('#palette')).to_be_visible()
        page.locator('#palette input').fill('islands')
        expect(page.locator('.results a:visible')).to_have_count(1)
        page.keyboard.press('Escape')
        expect(page.locator('#palette')).to_be_hidden()
        page.locator('.motion').click()
        page.locator('.motion').click()
        if w==1440:
            print("Interactive WebGL rendering",page.locator('.object.ready').count())
            if page.locator('.object.ready').count():
                page.locator('#orbit').press('ArrowRight')
                page.locator('#orbit').press('Home')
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
        assert not errors, errors
        page.close()
    browser.close()
