# DriveRadio FM 0.6

Diagnostic build for the installed Jancar radio. Tuning and audio controls remain disabled.

- File inspection still reads DEX bytes without loading vendor classes.
- The new button validates installed interface metadata, then binds explicitly to `com.jancar.services.radio.RadioService` with flags `0` (no auto-create).
- It checks the live Binder descriptor, then calls only `getFreq` (4) and `getBand` (6), without parameters. No open, close, callback registration, mute, unmute, source selection, or retuning.
- One user-triggered read, 12-second UI timeout, no polling or automatic retries. Connection unregisters after the read or when leaving the activity. A hung Binder call cannot be cancelled by Android; new reads are blocked until the worker returns.
- Frequency raw value and band code are shown. MHz conversions are labelled as needing verification against the original radio.
- Vendor onBind/onUnbind implementation may have side effects: hardware behavior is not verified by a successful build or JVM tests. This is not a verified audio fix.
- No boot receiver, background service, Home replacement, firmware, MCU, CANBus, or startup-setting changes. Existing preset data is retained.

Install over 0.5. Open the original radio, return to DriveRadio and press **Leggi frequenza attuale**. Compare the raw frequency with the original radio, then change station in the original app and read again. Report any audio change.
