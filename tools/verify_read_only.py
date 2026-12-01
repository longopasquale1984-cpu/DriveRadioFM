"""Guard the diagnostic app: only two reviewed getters and a flags-zero binding."""
from pathlib import Path
import re

source_dir = Path('app/src/main/java')
for path in source_dir.rglob('*.java'):
    source = path.read_text()
    for pattern in [r'\b(?:startService|startForegroundService|sendBroadcast|sendOrderedBroadcast|loadClass)\s*\(',
                    r'\b(?:DexClassLoader|PathClassLoader|ProcessBuilder)\b',
                    r'Class\s*\.\s*forName\s*\(', r'Runtime\s*\.\s*getRuntime\s*\(',
                    r'System\s*\.\s*load(?:Library)?\s*\(']:
        if re.search(pattern, source): raise SystemExit(f'Forbidden vendor-control capability in {path}: {pattern}')
    if 'fmradio.freq.valid' in source or 'fmradio.seek.' in source:
        raise SystemExit(f'FM command remains in {path}')
    if re.search(r'\bbindService\s*\(', source):
        if path.name != 'MainActivity.java' or re.findall(r'\bbindService\s*\([^;]+;', source) != ['bindService(request, liveConnection, 0);']:
            raise SystemExit(f'Unexpected service binding in {path}')
    if re.search(r'\.\s*transact\s*\(', source):
        expected = ['service.transact(RadioReadPolicy.GET_FREQUENCY, request, reply, 0)',
                    'service.transact(RadioReadPolicy.GET_BAND, request, reply, 0)']
        if path.name != 'RadioFrequencyReader.java' or re.findall(r'service\.transact\([^)]*\)', source) != expected:
            raise SystemExit(f'Unexpected transaction in {path}')
policy = (source_dir / 'it/driveradio/fm/RadioReadPolicy.java').read_text()
if 'GET_FREQUENCY = 4;' not in policy or 'GET_BAND = 6;' not in policy:
    raise SystemExit('Reviewed getter transaction IDs changed')
manifest = Path('app/src/main/AndroidManifest.xml').read_text()
if re.search(r'<(?:service|receiver)\b', manifest):
    raise SystemExit('Diagnostic APK must not declare background services or receivers')
print('Read-only checks passed: two getters, flags-zero manual binding, no tuning/audio/startup commands')
