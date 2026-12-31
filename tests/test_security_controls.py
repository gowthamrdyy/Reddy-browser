import unittest
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'scripts'))
import check_engine


class SecurityControls(unittest.TestCase):
    def test_shared_images_are_not_public(self):
        android = '{http://schemas.android.com/apk/res/android}'
        manifest = ET.parse(ROOT/'android/AndroidManifest.xml')
        provider = manifest.find('application/provider')
        self.assertEqual(provider.get(android+'name'), '.SharedImage')
        self.assertEqual(provider.get(android+'exported'), 'false')
        self.assertEqual(provider.get(android+'grantUriPermissions'), 'true')
        self.assertEqual(provider.get(android+'authorities'), manifest.getroot().get('package')+'.images')

    def test_engine_comparison(self):
        def kit(n):
            return dict(cef_version=f'999.{n}.0+gabcdef+chromium-999.0.0.{n}',
                        channel='stable', files=[dict(type='standard')])
        builds = dict(windows64=dict(versions=[kit(3),kit(10),kit(11)]),
                      macosarm64=dict(versions=[kit(10),kit(3),dict(kit(11),channel='beta')]))
        self.assertEqual(check_engine.latest(builds),kit(10)['cef_version'])
        builds['macosarm64']['versions'] = [dict(kit(11),files=[dict(type='minimal')])]
        self.assertIsNone(check_engine.latest(builds))

    def test_android_versions(self):
        for file in ('android/AndroidManifest.xml','android/sites/AndroidManifest.xml'):
            import json
            self.assertEqual(ET.parse(ROOT/file).getroot().get('{http://schemas.android.com/apk/res/android}versionName'),
                             json.loads((ROOT/'package.json').read_text())['version'])

    def test_activity_timings(self):
        from unittest.mock import patch
        import performance_probe as probe
        def mock_adb(*args):
            if "start" in args:
                return "Status: ok" if "warm" in launches else launches.append("warm") or "Status: ok\nTotalTime: 452"
            return "ReddyBench: 19 120 40000 [23,43]"
        launches = []
        with patch.object(probe, "adb", mock_adb), patch.object(probe.time, "sleep"):
            result = probe.record("test", 10)
            self.assertEqual(result["cold_ms"],452)
            self.assertIsNone(result["resume_ms"])
            self.assertEqual(result["switch_median_ms"],33)
        with patch.object(probe, "adb", return_value="Status: error"):
            with self.assertRaises(RuntimeError):
                probe.record("test", 1)

    def test_engine_boundaries(self):
        activity = (ROOT/'android/src/org/reddybrowser/mobile/MainActivity.java').read_text()
        for setting in ('setSafeBrowsingEnabled(true)', 'setAllowFileAccess(false)',
                        'setAllowContentAccess(false)', 'MIXED_CONTENT_NEVER_ALLOW',
                        'setAcceptThirdPartyCookies(web,false)', 'WEB_AUTHENTICATION_SUPPORT_NONE'):
            self.assertIn(setting, activity)
        for unsafe in ('addJavascriptInterface(', 'setWebContentsDebuggingEnabled(true)',
                       'grant(request.getResources())', 'onReceivedSslError('):
            self.assertNotIn(unsafe, activity)
        desktop = '\n'.join((ROOT/'browser/desktop'/name).read_text()
                            for name in ('build.py','mac_window.mm','reddy_app.cc'))
        for unsafe in ('use-mock-keychain', 'disable-encryption', 'password-store=basic',
                       'ignore-certificate-errors','enable-media-stream'):
            self.assertNotIn(unsafe, desktop)

    def test_performance_failed_build_preserves_cause(self):
        from unittest.mock import patch
        import performance_probe as probe
        root = probe.private_probe.ANDROID
        with patch.object(probe.private_probe, 'build', side_effect=RuntimeError('compile failed')), \
             patch.object(probe, 'adb') as adb:
            with self.assertRaisesRegex(RuntimeError, 'compile failed'):
                probe.run(root, {})
            adb.assert_not_called()
            self.assertEqual(probe.private_probe.ANDROID,root)

    def test_failed_benchmark_step_reports_cause(self):
        from unittest.mock import patch
        import performance_probe as probe
        with patch.object(probe,'adb',return_value="Status: ok\nReddyBench: Failed step article ready"), \
             patch.object(probe.time,'sleep'):
            with self.assertRaisesRegex(RuntimeError,'article ready'):
                probe.record('test',10)
