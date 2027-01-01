"""Build against a CEF standard binary kit, keeping all generated files local."""
import argparse
import base64
import hashlib
import json
from pathlib import Path
import platform
import re
import shutil
import subprocess
import sys
import tarfile
import urllib.request

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
# Same baseline as chromiumembedded/cef-project's CMake example at selection time.
VERSION = '158.0.7+g8900448+chromium-158.0.8127.108'
DIST = 'https://cef-builds.spotifycdn.com/'
ARCHES = {'macosarm64', 'macosx64', 'windows64'}


def download(directory, name):
    archive = directory / (name + '.tar.bz2')
    url = DIST + archive.name.replace('+', '%2B')
    # Transport + upstream's published corruption check, not a release signature.
    with urllib.request.urlopen(url + '.sha1', timeout=40) as f:
        digest = f.read(200).decode('ascii').split()[0].lower()
    if not re.fullmatch('[a-f0-9]{40}', digest):
        raise ValueError('Invalid CEF checksum response')
    if not archive.exists():
        with urllib.request.urlopen(url, timeout=180) as response, \
                archive.with_suffix('.partial').open('wb') as tmp:
            shutil.copyfileobj(response, tmp)
        archive.with_suffix('.partial').replace(archive)
    with archive.open('rb') as f:
        if hashlib.file_digest(f, 'sha1').hexdigest() != digest:
            raise ValueError('CEF archive mismatch. Discard the cached archive.')
    with archive.open('rb') as f:
        print('SDK archive SHA-256:', hashlib.file_digest(f, 'sha256').hexdigest())
    return archive


def landing():
    html = (HERE / 'start.html').read_text(encoding='utf-8')
    html = html.replace('@style@', (HERE / 'start.css').read_text(encoding='utf-8'))
    for key, file, mime in [
        ('mark', 'design/branding/kingfisher.svg', 'svg+xml'),
    ]:
        encoded = base64.b64encode((ROOT / file).read_bytes()).decode('ascii')
        html = html.replace('@' + key + '@', 'data:image/' + mime + ';base64,' + encoded)
    font = base64.b64encode((ROOT / 'docs/inter.woff2').read_bytes()).decode('ascii')
    html = html.replace('@inter@', 'data:font/woff2;base64,' + font)
    controller = (HERE / "start.js").read_text(encoding="utf-8")
    names = sorted(p.stem for p in (ROOT/'themes').glob('*.webp') if re.fullmatch('[a-z0-9_]+',p.stem))
    controller = controller.replace('/*pack*/[]', json.dumps(names))
    controller += "\n" + (HERE / "study.js").read_text(encoding="utf-8")
    controller += "\n" + (HERE / "transfer.js").read_text(encoding="utf-8")
    digest = base64.b64encode(hashlib.sha256(controller.encode("utf-8")).digest()).decode("ascii")
    return html.replace("@digest@", digest).replace("@controller@", controller)


def configure_host(src, mac):
    declaration = 'CefSettings settings;'
    if src.count(declaration) != 1:
        raise RuntimeError('CEF entry point changed. Review sandbox and profile setup.')
    # Refuse to run if the platform bootstrap cannot initialize the sandbox.
    src = re.sub(r'settings\.no_sandbox\s*=\s*(true|1)\s*;', 'return 1;', src)
    if mac:
        # Our AppKit host installs the application menu. Loading the sample
        # nib later would replace it and reclaim Command-key equivalents.
        src = re.sub(r'\[\[NSBundle mainBundle\] loadNibNamed:@"MainMenu"\s+'
                     r'owner:NSApp\s+topLevelObjects:nil\];', '', src)
        if 'loadNibNamed:@"MainMenu"' in src:
            raise RuntimeError("Review CEF application menu bootstrap")
        profile = '''
  const char* home = std::getenv("HOME");
  if (!home || home[0] != '/') { return 1; }
  const char* reddy_mode = std::getenv("REDDY_PROFILE");
  const bool private_session = reddy_mode && std::string(reddy_mode) == "private";
  const auto profile_root = reddy::MacProfile(home, reddy_mode ? reddy_mode : "");
  if (profile_root.empty()) { return 1; }
'''
    else:
        profile = r'''
  wchar_t folder[32768];
  const DWORD count = GetEnvironmentVariableW(L"LOCALAPPDATA", folder, 32768);
  if (count == 0 || count >= 32768) { return 1; }
  wchar_t reddy_mode[16] = {};
  const DWORD mode_size = GetEnvironmentVariableW(L"REDDY_PROFILE", reddy_mode, 16);
  if (mode_size >= 16) { return 1; }
  const bool private_session = std::wstring(reddy_mode, mode_size) == L"private";
  const auto profile_root = reddy::WindowsProfile(std::wstring(folder, count),
                                                 std::wstring(reddy_mode, mode_size));
  if (profile_root.empty()) { return 1; }
'''
    setting = (declaration + profile + '''
  CefString(&settings.root_cache_path) = profile_root;
  // CEF uses an in-memory browser cache when cache_path is empty.
  // Each launch mode still needs its own installation root and process lock.
  if (!private_session) {
    CefString(&settings.cache_path) = profile_root;
  }
  settings.background_color = CefColorSetARGB(255, 246, 247, 250);
  settings.command_line_args_disabled = true;
  settings.log_severity = LOGSEVERITY_DISABLE;
''')
    return '#include "tests/cefsimple/profile.h"\n#include <cstdlib>\n#include <string>\n' + src.replace(declaration, setting)


def protection_rules():
    lines = (ROOT / "android/res/raw/protection.txt").read_text(encoding="ascii").splitlines()
    hosts = {}
    for line in lines:
        if not re.fullmatch(r"(ad|tracker) [a-z0-9-]+(?:[.][a-z0-9-]+)+", line):
            raise ValueError("Invalid filter rule")
        kind, host = line.split()
        if host in hosts:
            raise ValueError("Duplicate filter rule")
        hosts[host] = kind
    if not hosts:
        raise ValueError("Empty protection rules")
    return "".join('    {"%s", reddy::Category::%s},\n' % (h, k) for h, k in hosts.items())


def overlay(root, mac):
    sample = root / 'tests' / 'cefsimple'
    cmake = sample / 'CMakeLists.txt'
    code = cmake.read_text(encoding='utf-8')
    if 'set(CEF_TARGET "cefsimple")' not in code:
        raise RuntimeError('Unexpected CEF kit layout. Review target names.')
    code = code.replace('set(CEF_TARGET "cefsimple")','set(CEF_TARGET "Reddy")')
    code = code.replace('"cefsimple Helper"', '"Reddy Helper"')
    target = '$<TARGET_BUNDLE_DIR:Reddy>/Contents/Resources' if mac else '$<TARGET_FILE_DIR:Reddy>'
    code += '''
if(NOT USE_SANDBOX)
  message(FATAL_ERROR "Reddy requires the CEF sandbox")
endif()
target_sources(Reddy PRIVATE network_status.cc)
add_custom_command(TARGET Reddy POST_BUILD
  COMMAND ${CMAKE_COMMAND} -E copy_if_different
  "${CMAKE_CURRENT_SOURCE_DIR}/ReddyStart.html" "''' + target + '''/ReddyStart.html"
  COMMAND ${CMAKE_COMMAND} -E copy_directory
  "${CMAKE_CURRENT_SOURCE_DIR}/themes" "'''+target+'''/themes" VERBATIM)
'''
    if mac:
        code += """
target_sources(Reddy PRIVATE mac_window.mm)
target_link_libraries(Reddy "-framework QuartzCore")
set_source_files_properties(mac_window.mm PROPERTIES COMPILE_FLAGS "-fobjc-arc")
"""
        for file in ("mac_window.h", "mac_window.mm", "mac_host.inc", "mac_downloads.h"):
            shutil.copyfile(HERE / file, sample / file)
    tools = (HERE / "page_tools.js").read_text(encoding="utf-8")
    (sample / "page_tools.inc").write_text(json.dumps("(" + tools + ")") + "\n", encoding="ascii")
    cmake.write_text(code, encoding='utf-8')
    (sample/'themes').mkdir(exist_ok=True)
    for asset in (ROOT/'themes').glob('*.webp'):
        shutil.copyfile(asset, sample/'themes'/asset.name)
    if (ROOT/'themes'/'thumbs').is_dir():
        shutil.copytree(ROOT/'themes'/'thumbs',sample/'themes'/'thumbs',dirs_exist_ok=True)
    (sample / 'ReddyStart.html').write_text(landing(), encoding='utf-8')
    shutil.copyfile(HERE / 'reddy_app.cc', sample / 'simple_app.cc')
    shutil.copyfile(HERE / 'file_url.h', sample / 'file_url.h')
    shutil.copyfile(HERE / 'profile.h', sample / 'profile.h')
    shutil.copyfile(HERE / 'protection.h', sample / 'protection.h')
    media = (ROOT / "android/res/raw/media_save.js").read_text(encoding="utf-8")
    # Keep each quoted C++ literal below the Windows compiler limit.
    literals = (json.dumps(media[i:i+6000]) for i in range(0, len(media), 6000))
    (sample / "media_save.inc").write_text("\n".join(literals) + "\n", encoding="ascii")
    guard = (ROOT / "android/res/raw/page_guard.js").read_text(encoding="utf-8")
    (sample / "page_guard.inc").write_text(json.dumps("(" + guard + ")") + "\n", encoding="ascii")
    player = (ROOT / "android/res/raw/player_filter.js").read_text()
    (sample / "player_filter.inc").write_text(json.dumps("(" + player + ")") + "\n", encoding="ascii")
    css = (ROOT / "android/res/raw/site_style.css").read_text()
    script = ("(()=>{if(!document.head||document.getElementById('reddy-local-filter'))return;"
              "const s=document.createElement('style');s.id='reddy-local-filter';s.textContent="
              + json.dumps(css) + ";document.head.append(s)})()")
    (sample / "site_style.inc").write_text(json.dumps(script) + "\n", encoding="ascii")
    (sample / 'protection.inc').write_text(protection_rules(), encoding='ascii')
    shutil.copyfile(HERE / 'tab_actions.h', sample / 'tab_actions.h')
    for header in ('download_source.h', 'tab_order.h', 'tab_panel.h', 'network_status.h', 'network_status.cc'):
        shutil.copyfile(HERE / header, sample / header)
    ext = '*.mm' if mac else '*_win.cc'
    entries = [p for p in sample.glob(ext) if 'CefSettings settings;' in p.read_text(encoding='utf-8')]
    if len(entries) != 1:
        raise RuntimeError('Missing or ambiguous platform host')
    host = entries[0]
    host.write_text(configure_host(host.read_text(encoding='utf-8'), mac), encoding='utf-8')
    if mac:
        with host.open('a', encoding='utf-8') as impl:
            impl.write("""
#import <AppKit/AppKit.h>
bool ReddyDragPoint(int& x, int& y) {
  NSPoint point = [NSEvent mouseLocation];
  x = static_cast<int>(point.x);
  y = static_cast<int>(NSMaxY([[[NSScreen screens] firstObject] frame]) - point.y);
  return ([NSEvent pressedMouseButtons] & 1) != 0;
}
""")
        for plist in (sample / 'mac').glob('*.plist*'):
            data = plist.read_text(encoding='utf-8')
            # Keep the kit's suffixes for GPU, renderer and other helpers.
            data = re.sub(r'(<key>CFBundleIdentifier</key>\s*<string>)([^<]*)(</string>)',
                          lambda m: m[1] + 'org.reddybrowser.dev.' +
                          m[2].replace('cefsimple','reddy') + m[3], data)
            for key, value in [('CFBundleShortVersionString', '1.0.0'), ('CFBundleVersion', '63')]:
                field = f'<key>{key}</key><string>{value}</string>'
                data, found = re.subn(rf'<key>{key}</key>\s*<string>[^<]*</string>', field, data)
                if not found:
                    end = data.rindex('</dict>')
                    data = data[:end] + field + '\n' + data[end:]
            for key, purpose in [
                ('NSCameraUsageDescription', 'Use your camera on meeting sites you approve.'),
                ('NSMicrophoneUsageDescription', 'Use your microphone on meeting sites you approve.'),
            ]:
                if '<key>' + key + '</key>' not in data:
                    end = data.rfind('</dict>')
                    if end < 0:
                        raise ValueError('Unexpected CEF bundle plist template')
                    data = data[:end] + f'<key>{key}</key><string>{purpose}</string>\n' + data[end:]
            plist.write_text(data, encoding='utf-8')
    subprocess.run(['node', 'scripts/desktop-icons.cjs'], cwd=ROOT, check=True)
    for asset in sample.rglob('*.icns' if mac else '*.ico'):
        shutil.copyfile(ROOT / 'build' / 'icons' / ('Reddy' + asset.suffix), asset)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--target', required=True, choices=sorted(ARCHES))
    parser.add_argument('--fetch', action='store_true', help='Download the pinned standard binary kit')
    args = parser.parse_args()
    mac = args.target.startswith('macos')
    if sys.version_info < (3, 12):
        parser.error('Use Python 3.12 or newer')
    if platform.system() != ('Darwin' if mac else 'Windows'):
        parser.error('Build on the selected operating system')
    if not shutil.which('cmake'):
        parser.error('Install CMake before retrieving the kit')
    name = 'cef_binary_' + VERSION + '_' + args.target
    work = ROOT / 'build' / args.target
    work.mkdir(parents=True, exist_ok=True)
    if not args.fetch:
        parser.error('Pass --fetch to allow retrieval and extraction of the CEF SDK')
    archive = download(work, name)
    source = work / name
    # Restore inputs before each overlay. Never patch the archive itself.
    with tarfile.open(archive) as kit:
        kit.extractall(work, filter='data')
    overlay(source, mac)
    output = work / 'native'
    arch = 'arm64' if args.target == 'macosarm64' else 'x86_64'
    gen = ['-G','Xcode','-DPROJECT_ARCH=' + arch,'-DCMAKE_OSX_ARCHITECTURES=' + arch] if mac \
        else ['-G','Visual Studio 17 2022','-A','x64']
    subprocess.run(['cmake','-S',str(source),'-B',str(output),'-DUSE_SANDBOX=ON', *gen],check=True)
    subprocess.run(['cmake','--build',str(output),'--config','Release','--target','Reddy',
                    '--parallel','3'],check=True)
    print('Developer build output under', output)


if __name__ == '__main__':
    main()
