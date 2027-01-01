"""Wait for the actual gallery and decoded background in the packaged page."""
from pathlib import Path
from playwright.sync_api import sync_playwright, expect

url = Path('build/Reddy-Desktop-Start.html').resolve().as_uri()
with sync_playwright() as playwright:
    browser = playwright.chromium.launch(channel='chrome', chromium_sandbox=True)
    context = browser.new_context()
    page = context.new_page()
    page.on('pageerror', lambda error: print('Page error', error))
    page.goto(url)
    expect(page.locator('#hint')).to_have_text('Enter to search with DuckDuckGo')
    expect(page.locator('#gallery button')).to_have_count(22, timeout=15000)
    expect(page.locator('#gallery [data-id="bundle-meadow"]')).to_have_attribute('aria-pressed', 'true', timeout=15000)
    expect(page.locator('html')).to_have_attribute('data-photo', 'true')
    for width, height in [(1440, 900), (420, 760)]:
        page.set_viewport_size({'width': width, 'height': height})
        box = page.locator('form[role="search"]').bounding_box()
        assert box and abs(box["x"] + box["width"]/2 - page.evaluate("document.documentElement.clientWidth")/2) < 2, box
        page.screenshot(path=f'build/start-{width},{height}.png')
    assert page.evaluate("document.documentElement.style.getPropertyValue('--accent')") == "#ff88b1"
    page.evaluate("document.querySelector('dialog[open]')?.close()")
    page.locator('#gallery [data-id="bundle-lantern"]').evaluate("(button) => button.click()")
    expect(page.locator('#gallery [data-id="bundle-lantern"]')).to_have_attribute('aria-pressed','true',timeout=15000)
    expect(page.locator('#customColor')).to_have_value('#64dfd5', timeout=15000)
    assert page.evaluate("document.documentElement.style.getPropertyValue('--accent')") == "#64dfd5"
    page.set_viewport_size({'width': 1440, 'height': 900})
    page.wait_for_timeout(900)
    expect(page.locator('.brand img')).to_be_visible()
    page.screenshot(path='build/start-lantern.png')
    page.reload()
    expect(page.locator('#gallery [data-id="bundle-lantern"]')).to_have_attribute('aria-pressed','true',timeout=15000)
    expect(page.locator('#customColor')).to_have_value('#64dfd5', timeout=15000)
    assert page.evaluate("document.documentElement.style.getPropertyValue('--accent')") == "#64dfd5"
    for name,color in [('zenith','#b7caff'),('zephyr','#7bead2'),('zinnia','#ffb782')]:
        page.locator(f'#gallery [data-id="bundle-{name}"]').evaluate("(button) => button.click()")
        expect(page.locator('#customColor')).to_have_value(color,timeout=15000)
    private = context.new_page()
    private.goto(url+'#private')
    expect(private.locator('html')).to_have_attribute('data-private', 'true')
    expect(private.locator('#gallery button')).to_have_count(0)
    expect(private.locator('#studio')).to_be_hidden()
    browser.close()
