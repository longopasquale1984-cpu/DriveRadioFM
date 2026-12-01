"""Fail CI if the diagnostic build regains vendor-control or dynamic-code calls."""
from pathlib import Path
import re

source_dir = Path('app/src/main/java')
for path in source_dir.rglob('*.java'):
    source = path.read_text()
    forbidden = [r'\.\s*(?:startService|startForegroundService|bindService|sendBroadcast|sendOrderedBroadcast|transact|loadClass)\s*\(',
                 r'\b(?:DexClassLoader|PathClassLoader|ProcessBuilder)\b',
                 r'Class\s*\.\s*forName\s*\(', r'Runtime\s*\.\s*getRuntime\s*\(',
                 r'System\s*\.\s*load(?:Library)?\s*\(']
    for pattern in forbidden:
        if re.search(pattern, source):
            raise SystemExit(f'Forbidden diagnostic capability in {path}: {pattern}')
    if 'fmradio.freq.valid' in source or 'fmradio.seek.' in source:
        raise SystemExit(f'FM command remains in {path}')
manifest = Path('app/src/main/AndroidManifest.xml').read_text()
if re.search(r'<(?:service|receiver)\b', manifest):
    raise SystemExit('Diagnostic APK must not declare background services or receivers')
print('Diagnostic-only source checks passed: no vendor commands or dynamic code loading')
