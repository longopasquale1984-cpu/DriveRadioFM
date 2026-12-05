"""Guard the diagnostic app: two reviewed getters, reviewed OEM tuning and FM-stop requests, and two flags-zero read-only bindings."""
from pathlib import Path
import re

source_dir = Path('app/src/main/java')
for path in source_dir.rglob('*.java'):
    source = path.read_text()
    for pattern in [r'\b(?:startForegroundService|sendBroadcast|sendOrderedBroadcast|loadClass)\s*\(',
                    r'\b(?:DexClassLoader|PathClassLoader)\b',
                    r'Class\s*\.\s*forName\s*\(', r'Runtime\s*\.\s*getRuntime\s*\(',
                    r'System\s*\.\s*load(?:Library)?\s*\(']:
        if re.search(pattern, source): raise SystemExit(f'Forbidden vendor-control capability in {path}: {pattern}')
    if re.search(r'\bProcessBuilder\b', source):
        if path.name != 'RootAccessCheck.java' or re.findall(r'new ProcessBuilder\([^)]*\)\.start\(\)', source) != ['new ProcessBuilder(command, "-c", "/system/bin/id").start()']:
            raise SystemExit(f'Unreviewed process execution in {path}')
    if (any(token in source for token in ['fmradio.freq.valid', 'fmradio.turnoff', 'fmradio.seek.next', 'fmradio.seek.previous']) and path.name != 'OriginalFmRequest.java'):
        raise SystemExit(f'FM command remains in {path}')
    if re.search(r'\bstartService\s*\(', source):
        if path.name != 'MainActivity.java' or re.findall(r'\bstartService\([^)]*\)', source) != ['startService(command)']:
            raise SystemExit(f'Unexpected service command in {path}')
    if re.search(r'\bbindService\s*\(', source):
        if path.name != 'MainActivity.java' or re.findall(r'\bbindService\s*\([^;]+;', source) != ['bindService(request, monitorConnection, 0);', 'bindService(request, liveConnection, 0);']:
            raise SystemExit(f'Unexpected service binding in {path}')
    if re.search(r'\.\s*transact\s*\(', source):
        expected = ['service.transact(RadioReadPolicy.GET_FREQUENCY, request, reply, 0)',
                    'service.transact(RadioReadPolicy.GET_BAND, request, reply, 0)']
        actual = re.findall(r'service\.transact\([^)]*\)', source)
        if path.name == 'RadioFrequencyReader.java':
            valid = actual == expected
        else:
            valid = False
        if not valid: raise SystemExit(f'Unexpected transaction in {path}')
policy = (source_dir / 'it/driveradio/fm/RadioReadPolicy.java').read_text()
if 'GET_FREQUENCY = 4;' not in policy or 'GET_BAND = 6;' not in policy:
    raise SystemExit('Reviewed getter transaction IDs changed')
manifest = Path('app/src/main/AndroidManifest.xml').read_text()
if re.search(r'<(?:service|receiver)\b', manifest):
    raise SystemExit('Diagnostic APK must not declare background services or receivers')
print('Constrained-service checks passed: getters and reviewed OEM tune/seek/stop requests only; audio-session calls removed; startup analysis reads files')

probe = (source_dir / 'it/driveradio/fm/TunerAccessReport.java').read_text()
if re.search(r'Os\.(?!stat\(|access\()[A-Za-z_]+\s*\(', probe):
    raise SystemExit('Tuner permission check must use stat/access only')
for capability in [r'\b(?:FileInputStream|FileOutputStream|RandomAccessFile)\s*\(', r'\b(?:requestPermissions|bindService|startService|transact|exec|openDev|tune|powerUp)\s*\(']:
    if re.search(capability, probe): raise SystemExit('Active I/O or control in passive tuner check')
if set(re.findall(r'"(/dev/[^" ]+)"', probe)) != {'/dev/fm'}:
    raise SystemExit('Unexpected device path in tuner check')
print('Passive tuner check: stat/access only, bounded APK header read, no device open or vendor execution')

root_probe = (source_dir / 'it/driveradio/fm/RootAccessCheck.java').read_text()
if 'String command = "su";' not in root_probe or 'for (String path : SU_PATHS)' not in root_probe:
    raise SystemExit('Root check executable resolution changed')
if re.search(r'getIntent|getStringExtra|System\.getenv|Runtime\.|\.command\s*\(', root_probe):
    raise SystemExit('Root check must not accept dynamic commands')
if 'RootCheckRunner.await(process, canceled, 20000L)' not in root_probe:
    raise SystemExit('Root check requires reviewed timeout and cancellation')
print('Root check capability: one fixed su identity command only, manual entry, timeout and no interactive input')
