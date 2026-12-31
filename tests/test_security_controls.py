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
