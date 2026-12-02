# DriveRadio FM 0.7 — direct tuning probe

The user verified 0.6 reads 105300 and 102800 as 105.30 and 102.80 MHz, band 1, with uninterrupted audio in the first test.

0.7 adds one explicit manual tuning request through the installed IRadio service. This is an experimental hardware test, not a verified audio fix.

- Installed DEX metadata must match getFreq 4, getBand 6, setFreq 3 and their exact signatures. Vendor code is never loaded.
- Binding uses flags 0, without auto-creating the service. Start the original radio first.
- Read current frequency/band first. Refuse tuning unless band is 1 and the current frequency uses the confirmed kHz scale.
- Accept only 87.5–108.0 MHz, 0.1 MHz steps. Send exactly one setFreq, only after the user presses Sintonizza.
- Read back frequency/band once. Display that result, not the requested value. A matching value does not verify audible reception.
- No open, close, mute, unmute, source selection, band changes, scanning, callbacks, boot receiver, polling, automatic retry or hardware-configuration writes.
- Cancel pending work on leaving or timeout. In-flight synchronous Binder calls cannot be revoked. Cancellation is checked again after the initial read and immediately before tuning.
- Firmware onBind/onUnbind or setter behavior still needs hardware verification. MCU, CANBus, firmware and boot settings are not modified by the app.
- Existing favorites remain in app storage. Diagnostic file inspection remains available.

Install over 0.6. Open original radio and leave it playing, return to DriveRadio, read frequency, then choose a different known frequency using Cambia frequenza (prova). Compare readback and audio. No need to resend all diagnostic pages.
