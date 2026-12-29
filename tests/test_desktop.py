from pathlib import Path
import tempfile
import unittest
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "browser" / "desktop"))
import build


class OverlayTest(unittest.TestCase):
    def test_kit_wiring(self):
        for mac in [False, True]:
            with self.subTest(mac=mac), tempfile.TemporaryDirectory() as temp:
                root = Path(temp)
                sample = root / "tests/cefsimple"
                (sample / "mac").mkdir(parents=True)
                config = sample / "CMakeLists.txt"
                config.write_text('set(CEF_TARGET "cefsimple")\nset(CEF_HELPER_OUTPUT_NAME "cefsimple Helper")')
                entry = sample / ("cefsimple_mac.mm" if mac else "cefsimple_win.cc")
                entry.write_text('CefSettings settings;\nif (!sandbox_info) { settings.no_sandbox = true; }')
                build.overlay(root, mac)
                text = entry.read_text()
                self.assertIn("settings.root_cache_path", text)
                self.assertIn("REDDY_PROFILE", text)
                self.assertIn("MacProfile" if mac else "WindowsProfile", text)
                self.assertTrue((sample / "profile.h").is_file())
                self.assertIn("profile_root.empty()",text)
                self.assertIn("command_line_args_disabled = true", text)
                self.assertNotIn("no_sandbox", text)
                self.assertIn("if(NOT USE_SANDBOX)", config.read_text())
                self.assertIn('set(CEF_TARGET "Reddy")', config.read_text())
                self.assertTrue((sample / "file_url.h").is_file())
                self.assertIn("CEF_RUNTIME_STYLE_CHROME", (sample / "simple_app.cc").read_text())
                self.assertIn("ReddyStart.html", config.read_text())
                page = (sample / "ReddyStart.html").read_text(encoding="utf-8")
                self.assertEqual(page, build.landing())
                self.assertIn('action="https://duckduckgo.com/"',page)
                for host in ("www.google.com","www.bing.com"):
                    self.assertIn('formaction="https://' + host + '/search"',page)
                self.assertIn('id="large"',page)
                self.assertEqual(page.count('name="q"'),1)

    def test_changed_host_stops_build(self):
        for stub in ["", "CefSettings settings;\nCefSettings settings;"]:
            with self.assertRaises(RuntimeError):
                build.configure_host(stub, False)

    def test_start_page_has_no_script_or_subresource_requests(self):
        html = build.landing()
        self.assertNotIn("<script", html)
        self.assertNotIn("@wallpaper@", html)
        self.assertNotIn("@mark@", html)
        self.assertNotIn("@evening@", html)
        self.assertEqual(html.count("data:image/webp;base64,"),2)
        self.assertEqual(html.count('name="wallpaper"'),3)
        self.assertIn("default-src 'none'", html)
        self.assertIn("form-action https://duckduckgo.com", html)
        self.assertIn("data:image/webp;base64,", html)
        self.assertIn('name="referrer" content="no-referrer"', html)

    def test_android_manifest(self):
        tree = ET.parse(ROOT / 'android/AndroidManifest.xml')
        attr = '{http://schemas.android.com/apk/res/android}'
        self.assertEqual([p.get(attr+'name') for p in tree.findall('uses-permission')],
                         ['android.permission.INTERNET'])
        for key in ('allowBackup', 'usesCleartextTraffic'):
            self.assertEqual(tree.find('application').get(attr+key), 'false')
        source = (ROOT / 'android/src/org/reddybrowser/mobile/MainActivity.java').read_text()
        for bad in ('addJavascriptInterface(', 'setAllowFileAccess(true)', 'handler.proceed('):
            self.assertNotIn(bad, source)


if __name__ == '__main__':
    unittest.main()
