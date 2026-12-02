"""Build this framework-only Android app using preinstalled SDK tools, without Maven."""
from pathlib import Path
import os
import re
import subprocess
import tempfile
import xml.etree.ElementTree as ET
import zipfile

root = Path(__file__).resolve().parents[1]
sdk = Path(os.environ.get('ANDROID_HOME') or os.environ['ANDROID_SDK_ROOT'])
android_jar = sdk / 'platforms/android-35/android.jar'
versions = [p for p in (sdk / 'build-tools').iterdir() if (p / 'aapt2').exists() and (p / 'd8').exists()]
def version_key(path):
    return tuple(int(part) for part in re.findall(r'\d+', path.name))
tools = max(versions, key=version_key)
config = (root / 'app/build.gradle').read_text()
code = re.search(r'\bversionCode\s+(\d+)', config).group(1)
version = re.search(r"\bversionName\s+'([0-9.]+)'", config).group(1)
package = re.search(r"\bapplicationId\s+'([a-zA-Z0-9_.]+)'", config).group(1)
minimum = re.search(r'\bminSdk\s+(\d+)', config).group(1)
target = re.search(r'\btargetSdk\s+(\d+)', config).group(1)
keystore = Path.home() / '.android/debug.keystore'
output = root / 'app/build/outputs/apk/debug/app-debug.apk'
output.parent.mkdir(parents=True, exist_ok=True)
def run(*args):
    subprocess.run([str(arg) for arg in args], check=True, cwd=root)

with tempfile.TemporaryDirectory(prefix='driveradio-sdk-') as directory:
    build = Path(directory)
    manifest = ET.parse(root / 'app/src/main/AndroidManifest.xml')
    manifest.getroot().set('package', package)
    ET.register_namespace('android', 'http://schemas.android.com/apk/res/android')
    manifest.write(build / 'AndroidManifest.xml', encoding='utf-8', xml_declaration=True)
    unsigned = build / 'unsigned.apk'
    run(tools / 'aapt2', 'link', '-I', android_jar, '--manifest', build / 'AndroidManifest.xml',
        '--min-sdk-version', minimum, '--target-sdk-version', target,
        '--version-code', code, '--version-name', version,
        '-A', root / 'app/src/main/assets', '-o', unsigned)
    classes = build / 'classes'
    classes.mkdir()
    sources = sorted((root / 'app/src/main/java').rglob('*.java'))
    run('javac', '-encoding', 'UTF-8', '-source', '8', '-target', '8',
        '-bootclasspath', android_jar, '-d', classes, *sources)
    jar = build / 'classes.jar'
    run('jar', 'cf', jar, '-C', classes, '.')
    dex = build / 'dex'
    dex.mkdir()
    run(tools / 'd8', '--lib', android_jar, '--min-api', minimum, '--output', dex, jar)
    with zipfile.ZipFile(unsigned, 'a', compression=zipfile.ZIP_DEFLATED) as apk:
        for path in sorted(dex.glob('classes*.dex')):
            apk.write(path, path.name)
    aligned = build / 'aligned.apk'
    run(tools / 'zipalign', '-f', '4', unsigned, aligned)
    run(tools / 'apksigner', 'sign', '--ks', keystore, '--ks-key-alias', 'androiddebugkey',
        '--ks-pass', 'pass:android', '--key-pass', 'pass:android', '--out', output, aligned)
    run(tools / 'apksigner', 'verify', '--verbose', output)
print(f'Built DriveRadio FM {version}, code {code}, package {package}')
