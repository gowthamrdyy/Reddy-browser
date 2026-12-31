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
    expect(page.locator('#gallery button')).to_have_count(19, timeout=15000)
    expect(page.locator('#gallery [data-id="bundle-alpine"]')).to_have_attribute('aria-pressed', 'true', timeout=15000)
    expect(page.locator('html')).to_have_attribute('data-photo', 'true')
    for width, height in [(1440, 900), (420, 760)]:
        page.set_viewport_size({'width': width, 'height': height})
        page.screenshot(path=f'build/start-{width},{height}.png')
    private = context.new_page()
    private.goto(url+'#private')
    expect(private.locator('html')).to_have_attribute('data-private', 'true')
    expect(private.locator('#gallery button')).to_have_count(0)
    expect(private.locator('#studio')).to_be_hidden()
    browser.close()
