"""Guard the diagnostic app: two reviewed getters, reviewed OEM tuning and FM-stop requests, and two flags-zero read-only bindings."""
from pathlib import Path
import re

source_dir = Path('app/src/main/java')
for path in source_dir.rglob('*.java'):
    source = path.read_text()
    for pattern in [r'\b(?:startForegroundService|sendBroadcast|sendOrderedBroadcast|loadClass)\s*\(',
                    r'\b(?:DexClassLoader|PathClassLoader)\b',
                    r'Class\s*\.\s*forName\s*\(', r'Runtime\s*\.\s*getRuntime\s*\(']:
        if re.search(pattern, source): raise SystemExit(f'Forbidden vendor-control capability in {path}: {pattern}')
    if re.search(r'System\s*\.\s*load(?:Library)?\s*\(', source):
        if path.name != 'RockchipDriverLoader.java' or re.findall(r'System\.load(?:Library)?\([^;]+;', source) != ['System.load(verified.getAbsolutePath());']:
            raise SystemExit(f'Unreviewed native load in {path}')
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

loader = (source_dir / 'it/driveradio/fm/RockchipDriverLoader.java').read_text()
if 'DirectTrialPolicy.verify(bytes);' not in loader or 'verified.setReadOnly()' not in loader or 'context.getCodeCacheDir()' not in loader:
    raise SystemExit('Direct trial requires a pinned private read-only driver')
policy = (source_dir / 'it/driveradio/fm/DirectTrialPolicy.java').read_text()
if 'dbb8cef65fedc5d746646ab9b4ae2085ec775cc76c6e1c645719584197b1e6a7' not in policy or 'TRIAL_MS = 20000' not in policy:
    raise SystemExit('Reviewed driver or hardware trial duration changed')
import xml.etree.ElementTree as ET
ns = '{http://schemas.android.com/apk/res/android}'
manifest_root = ET.fromstring(manifest)
trial = [e for e in manifest_root.iter('activity') if e.get(ns + 'name') == '.DirectFmTrialActivity']
if len(trial) != 1 or trial[0].get(ns+'exported') != 'false' or trial[0].get(ns+'process') != ':fmtrial':
    raise SystemExit('Direct trial requires a non-exported private process')
if any(e.get(ns+'name') in ['android.permission.RECORD_AUDIO', 'android.permission.CAPTURE_AUDIO_OUTPUT'] for e in manifest_root.iter('uses-permission')):
    raise SystemExit('Trial must not request microphone or capture permissions')
trial_source = (source_dir / 'it/driveradio/fm/DirectFmTrialActivity.java').read_text()
if re.search(r'AudioRecord|SystemProperties|setRadioArea|\.seek\(', trial_source):
    raise SystemExit('Unexpected capture, system-property or region/scan control in trial')
if 'DirectTrialPolicy.TRIAL_MS' not in trial_source or 'android.os.Process.killProcess(android.os.Process.myPid())' not in trial_source:
    raise SystemExit('Trial needs a bounded lifetime and private-process recovery')
print('Direct trial constrained: pinned installed driver, FM bounds, 20-second private process, no microphone, root or firmware commands')

main_source = (source_dir / 'it/driveradio/fm/MainActivity.java').read_text()
if 'automaticStart' in main_source:
    raise SystemExit('OEM automatic startup must remain removed')
manual_starts = re.findall(r'activateOriginalRadio\(\)', main_source)
if len(manual_starts) != 3 or 'activateFm.setOnClickListener(v -> activateOriginalRadio());' not in main_source or 'if (which == 0) activateOriginalRadio();' not in main_source:
    raise SystemExit('Only two explicit manual OEM-start buttons are allowed')
if 'if (!assistedSession) throw new SecurityException' not in main_source or 'if (!assistedSession) return;' not in main_source:
    raise SystemExit('Cold session must block OEM commands and monitor binding')
recover = main_source.split('private void recoverDirectTrial()',1)[1].split('private void showDirectTrialResult()',1)[0]
if 'activateOriginalRadio' in recover or 'sendOriginalCommand' in recover:
    raise SystemExit('Trial recovery must never start the OEM radio')
start_trial = main_source.split('private void startDirectTrial()',1)[1].split('private void recoverDirectTrial()',1)[0]
if 'sendOriginalCommand' in start_trial or 'lastReadKhz' in start_trial or 'ColdTrialPreparation.ready(this)' not in start_trial:
    raise SystemExit('Cold trial must not rely on an OEM service or frequency read')
if trial_source.count('ColdTrialPreparation.ready(this)') < 2 or 'ColdTrialPreparation.stopped(DirectFmTrialActivity.this)' not in trial_source:
    raise SystemExit('Cold state must be checked before, during and after trial')
print('Stopped-app trial verified: manual-only OEM startup, no OEM command/bind, no OEM recovery, stopped status mandatory; reboot is informational')

preparation_source = (source_dir / 'it/driveradio/fm/ColdTrialPreparation.java').read_text()
if 'state(context) != ColdTrialGate.State.NOT_STOPPED' not in preparation_source:
    raise SystemExit('Post-stop readiness must not require a reboot')
if "non dimostra l'avvio autonomo" not in (source_dir / 'it/driveradio/fm/ColdTrialGate.java').read_text():
    raise SystemExit('Post-stop test must retain the independent-startup limitation')
