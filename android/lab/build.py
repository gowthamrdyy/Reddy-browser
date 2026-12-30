"""Build a testOnly emulator app without packaging Reddy's browser code."""
from pathlib import Path
import shutil
import subprocess
import tempfile

lab = Path(__file__).resolve().parent
android = lab.parent
name = "org.reddybrowser.vpnlab"
package = name.replace(".", "/")
with tempfile.TemporaryDirectory() as tmp:
    root = Path(tmp)
    sources = root / "src" / package
    sources.mkdir(parents=True)
    for file in ("LabActivity.java", "LabService.java"):
        (sources / file).write_text((lab / file).read_text().replace("org.reddybrowser.mobile", name))
    (root / "res/values").mkdir(parents=True)
    (root / "res/values/strings.xml").write_text('<resources><string name="app_name">Reddy VPN lab</string></resources>')
    (root / "AndroidManifest.xml").write_text(f"""<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{name}">
      <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="34"/>
      <uses-permission android:name="android.permission.INTERNET"/>
      <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE"/>
      <application android:testOnly="true" android:allowBackup="false" android:label="@string/app_name"
                   android:theme="@android:style/Theme.Material.Light">
        <activity android:name=".LabActivity" android:exported="true">
          <intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter>
        </activity>
        <service android:name=".LabService" android:exported="false" android:permission="android.permission.BIND_VPN_SERVICE">
          <intent-filter><action android:name="android.net.VpnService"/></intent-filter>
          <meta-data android:name="android.net.VpnService.SUPPORTS_ALWAYS_ON" android:value="false"/>
        </service>
      </application>
    </manifest>""")
    script = (android / "build.sh").read_text().replace("org/reddybrowser/mobile", package)
    (root / "build.sh").write_text(script)
    (root / "check.sh").write_text('set -e\nmkdir -p tests\njavac -d tests lab/Pilot*.java\njava -ea -cp tests org.reddybrowser.mobile.PilotTest\n')
    (root / "lab").mkdir()
    for file in lab.glob("Pilot*.java"):
        shutil.copyfile(file, root / "lab" / file.name)
    subprocess.run(["bash", "build.sh"], cwd=root, check=True)
    out = android / "build/Reddy-VPN-lab-test.apk"
    out.parent.mkdir(exist_ok=True)
    shutil.copyfile(root / "build/Reddy-Android-test.apk", out)
    print(out)
