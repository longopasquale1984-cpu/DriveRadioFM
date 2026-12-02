"""Guard the diagnostic app: two reviewed getters, one explicit OEM tuning request, and a flags-zero binding."""
from pathlib import Path
import re

source_dir = Path('app/src/main/java')
for path in source_dir.rglob('*.java'):
    source = path.read_text()
    for pattern in [r'\b(?:startForegroundService|sendBroadcast|sendOrderedBroadcast|loadClass)\s*\(',
                    r'\b(?:DexClassLoader|PathClassLoader|ProcessBuilder)\b',
                    r'Class\s*\.\s*forName\s*\(', r'Runtime\s*\.\s*getRuntime\s*\(',
                    r'System\s*\.\s*load(?:Library)?\s*\(']:
        if re.search(pattern, source): raise SystemExit(f'Forbidden vendor-control capability in {path}: {pattern}')
    if ('fmradio.freq.valid' in source and path.name != 'OriginalFmRequest.java') or 'fmradio.seek.' in source:
        raise SystemExit(f'FM command remains in {path}')
    if re.search(r'\bstartService\s*\(', source):
        if path.name != 'MainActivity.java' or re.findall(r'\bstartService\([^)]*\)', source) != ['startService(command)']:
            raise SystemExit(f'Unexpected service command in {path}')
    if re.search(r'\bbindService\s*\(', source):
        if not ((path.name == 'MainActivity.java' and re.findall(r'\bbindService\s*\([^;]+;', source) == ['bindService(request, liveConnection, 0);']) or (path.name == 'RadioAudioSession.java' and re.findall(r'\bbindService\s*\([^;]+;', source) == ['bindService(request, connection, Context.BIND_AUTO_CREATE);'])):
            raise SystemExit(f'Unexpected service binding in {path}')
    if re.search(r'\.\s*transact\s*\(', source):
        expected = ['service.transact(RadioReadPolicy.GET_FREQUENCY, request, reply, 0)',
                    'service.transact(RadioReadPolicy.GET_BAND, request, reply, 0)']
        actual = re.findall(r'service\.transact\([^)]*\)', source)
        if path.name == 'RadioFrequencyReader.java':
            valid = actual == expected
        elif path.name == 'AudioStartupTransport.java':
            valid = actual == ['service.transact(1, request, reply, 0)', 'service.transact(29, request, reply, 0)', 'service.transact(2, request, reply, 0)']
        else:
            valid = False
        if not valid: raise SystemExit(f'Unexpected transaction in {path}')
policy = (source_dir / 'it/driveradio/fm/RadioReadPolicy.java').read_text()
if 'GET_FREQUENCY = 4;' not in policy or 'GET_BAND = 6;' not in policy:
    raise SystemExit('Reviewed getter transaction IDs changed')
manifest = Path('app/src/main/AndroidManifest.xml').read_text()
if re.search(r'<(?:service|receiver)\b', manifest):
    raise SystemExit('Diagnostic APK must not declare background services or receivers')
print('Constrained-service checks passed: getters, explicit OEM tuning, isolated open/unMute/close test, no boot/configuration commands')
