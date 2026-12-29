from html.parser import HTMLParser
from pathlib import Path
import re
import unittest


class Links(HTMLParser):
    def __init__(self):
        super().__init__()
        self.ids = []
        self.links = []

    def handle_starttag(self, tag, attrs):
        for key, value in attrs:
            if key == 'id':
                self.ids.append(value)
            if key in ('src', 'href', 'action'):
                self.links.append(value)


class Site(unittest.TestCase):
    def test_site_assets(self):
        root = Path(__file__).resolve().parents[1]
        docs = root / 'docs'
        html = Links()
        html.feed((docs / 'index.html').read_text())
        self.assertEqual(len(html.ids), len(set(html.ids)))
        script = (root / 'scripts/deploy-site.sh').read_text()
        for ref in html.links + re.findall(r'url\(([^)]+)\)', (docs / 'site.css').read_text()):
            if ref.startswith('#'):
                self.assertIn(ref[1:], html.ids)
            elif not ref.startswith('https://'):
                self.assertTrue((docs / ref).is_file(), ref)
                self.assertIn(ref, script)
