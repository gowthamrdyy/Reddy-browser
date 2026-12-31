from pathlib import Path
import tempfile
import json
import base64
import hashlib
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
                plist = sample / "mac/Info.plist.in"
                plist.write_text("<plist><dict><key>Nested</key><dict></dict></dict></plist>")
                build.overlay(root, mac)
                if mac:
                    import plistlib
                    info = plistlib.loads(plist.read_bytes())
                    self.assertTrue(info["NSCameraUsageDescription"])
                    self.assertTrue(info["NSMicrophoneUsageDescription"])
                player = (ROOT / 'android/res/raw/player_filter.js').read_text()
                self.assertEqual(json.loads((sample / 'player_filter.inc').read_text()), '(' + player + ')')
                for generated in ("page_guard.inc", "player_filter.inc", "site_style.inc", "protection.inc"):
                    self.assertTrue((sample / generated).read_bytes().endswith(b"\n"))
                text = entry.read_text()
                self.assertIn("settings.root_cache_path", text)
                self.assertIn("REDDY_PROFILE", text)
                self.assertIn("MacProfile" if mac else "WindowsProfile", text)
                self.assertTrue((sample / "profile.h").is_file())
                self.assertTrue((sample / "protection.h").is_file())
                self.assertTrue((sample / "download_source.h").is_file())
                if mac:
                    self.assertTrue((sample / "mac_downloads.h").is_file())
                self.assertTrue((sample / "network_status.cc").is_file())
                self.assertTrue((sample / "network_status.h").is_file())
                self.assertIn("target_sources(Reddy PRIVATE network_status.cc)",config.read_text())
                self.assertEqual((sample / "protection.inc").read_text(), build.protection_rules())
                self.assertIn("GetResourceRequestHandler", (sample / "simple_app.cc").read_text())
                self.assertIn("requested_private && !context->GetCachePath().empty()", (sample / "simple_app.cc").read_text())
                self.assertIn("profile_root.empty()",text)
                self.assertIn("if (!private_session) {",text)
                self.assertEqual(text.count("settings.cache_path"),1)
                self.assertIn("command_line_args_disabled = true", text)
                self.assertNotIn("no_sandbox", text)
                self.assertIn("if(NOT USE_SANDBOX)", config.read_text())
                self.assertIn('set(CEF_TARGET "Reddy")', config.read_text())
                self.assertTrue((sample / "file_url.h").is_file())
                self.assertIn("CEF_RUNTIME_STYLE_CHROME", (sample / "simple_app.cc").read_text())
                self.assertTrue((sample / "tab_actions.h").is_file())
                app_code = (sample / "simple_app.cc").read_text()
                self.assertIn("new ReddyClient()", app_code)
                self.assertEqual((sample / "mac_window.mm").exists(), mac)
                for inc, path in [('media_save.inc','android/res/raw/media_save.js'),('page_tools.inc','browser/desktop/page_tools.js')]:
                    script = (ROOT / path).read_text(encoding="utf-8")
                    literals = (sample / inc).read_text().splitlines()
                    self.assertTrue(all(len(line) < 16384 for line in literals))
                    self.assertEqual(''.join(map(json.loads, literals)), '('+script+')' if inc=='page_tools.inc' else script)
                if mac:
                    self.assertIn("mac_window.mm", config.read_text())
                    host = (sample / "mac_host.inc").read_text()
                    self.assertIn("CEF_RUNTIME_STYLE_ALLOY", host)
                    self.assertIn("SetAsChild", host)
                    self.assertIn("reddy::mac::Start(", app_code)
                    tools = (sample / "page_tools.inc").read_text()
                    self.assertTrue(tools.endswith("\n"))
                    self.assertEqual(json.loads(tools), "(" + (build.HERE / "page_tools.js").read_text() + ")")
                else:
                    self.assertNotIn("mac_window.mm", config.read_text())
                self.assertIn("ReddyStart.html", config.read_text())
                page = (sample / "ReddyStart.html").read_text(encoding="utf-8")
                self.assertEqual(page, build.landing())
                self.assertIn('action="https://duckduckgo.com/"',page)
                for host in ("www.google.com","www.bing.com","search.brave.com"):
                    self.assertIn('"https://' + host + '/search"',page)
                self.assertIn('id="size"',page)
                self.assertEqual(page.count('name="q"'),1)

    def test_stock_mac_menu_cannot_replace_our_menu(self):
        host = 'CefSettings settings;\n[[NSBundle mainBundle] loadNibNamed:@"MainMenu"\n owner:NSApp topLevelObjects:nil];'
        self.assertNotIn('loadNibNamed:', build.configure_host(host, True))
        with self.assertRaises(RuntimeError):
            build.configure_host('CefSettings settings; loadNibNamed:@"MainMenu" modified', True)

    def test_changed_host_stops_build(self):
        for stub in ["", "CefSettings settings;\nCefSettings settings;"]:
            with self.assertRaises(RuntimeError):
                build.configure_host(stub, False)

    def test_start_page_pins_only_local_controller_and_has_no_remote_subresources(self):
        html = build.landing()
        self.assertEqual(html.count("<script"), 1)
        code = html.split("<script>")[1].split("</script>")[0]
        digest = base64.b64encode(hashlib.sha256(code.encode()).digest()).decode()
        self.assertIn("script-src 'sha256-" + digest + "';",html)
        self.assertNotRegex(html,r'(src="https?:|fetch\(|XMLHttpRequest|innerHTML|eval\()')
        self.assertNotIn("@controller@",html)
        self.assertNotIn("@style@",html)
        self.assertNotIn("<select", html)
        self.assertIn('id="picker"', html)
        self.assertNotIn('value="Bengal"', html)
        photos = sorted((ROOT/"themes").glob("*.webp"))
        self.assertEqual(len(photos),22)
        for p in photos:
            self.assertIn('"'+p.stem+'"',html)
            self.assertTrue((p.parent/"thumbs"/p.name).is_file())
        self.assertIn("settings.background_color",build.configure_host("CefSettings settings;", True))
        self.assertNotIn("@wallpaper@", html)
        self.assertNotIn("@mark@", html)
        self.assertNotIn("@evening@", html)
        self.assertEqual(html.count("data:image/webp;base64,"),0)
        self.assertEqual(html.count('<input type="radio" name="wallpaper"'),3)
        self.assertIn("default-src 'none'", html)
        self.assertIn("form-action https://duckduckgo.com", html)
        self.assertIn("themes/thumbs/",html)
        self.assertIn('name="referrer" content="no-referrer"', html)

    def test_profile_processes_are_internal_and_distinct(self):
        manifest = ET.parse(ROOT / "android/AndroidManifest.xml")
        attr = "{http://schemas.android.com/apk/res/android}"
        app = manifest.find("application")
        self.assertEqual(app.get(attr+"name"),".ProfileApp")
        activities = {a.get(attr+"name"):a for a in app.findall("activity")}
        for name in ("Work", "Study", "Private"):
            a = activities["."+name+"Activity"]
            self.assertEqual(a.get(attr+"exported"),"false")
            self.assertEqual(a.get(attr+"process"),":"+name.lower())
            self.assertEqual(a.get(attr+"taskAffinity"),"org.reddybrowser.mobile."+name.lower())
            self.assertEqual(a.get(attr+"launchMode"),"singleTask")
            self.assertIsNone(a.find("intent-filter"))
            if name=="Private":
                self.assertEqual(a.get(attr+"excludeFromRecents"),"true")

    def test_bundled_rules_and_network_handoff(self):
        rules = build.protection_rules()
        self.assertIn('{"doubleclick.net", reddy::Category::ad}',rules)
        self.assertIn('{"google-analytics.com", reddy::Category::tracker}',rules)
        self.assertEqual(len(rules.splitlines()),len((ROOT/"android/res/raw/protection.txt").read_text().splitlines()))
        self.assertIn('href="https://one.one.one.one/"',build.landing())

    def test_android_manifest(self):
        tree = ET.parse(ROOT / 'android/AndroidManifest.xml')
        attr = '{http://schemas.android.com/apk/res/android}'
        self.assertEqual([p.get(attr+'name') for p in tree.findall('uses-permission')],
                         ['android.permission.INTERNET', 'android.permission.ACCESS_NETWORK_STATE',
                          'android.permission.CAMERA', 'android.permission.RECORD_AUDIO', 'android.permission.USE_BIOMETRIC',
                          'android.permission.CREDENTIAL_MANAGER_SET_ORIGIN'])
        self.assertTrue(all(f.get(attr+'required')=='false' for f in tree.findall('uses-feature')))
        for key in ('allowBackup', 'usesCleartextTraffic'):
            self.assertEqual(tree.find('application').get(attr+key), 'false')
        source = (ROOT / 'android/src/org/reddybrowser/mobile/MainActivity.java').read_text()
        for bad in ('addJavascriptInterface(', 'setAllowFileAccess(true)', 'handler.proceed('):
            self.assertNotIn(bad, source)


if __name__ == '__main__':
    unittest.main()
