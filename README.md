# DriveRadio FM 0.8 — OEM FmService tuning probe

The user verified 0.6 reads current frequency in kHz. In 0.7, IRadio.setFreq changed the returned value but audible reception remained on 105.3 MHz. A matching getFreq result does not verify physical tuning.

0.8 removes the direct Binder setter. Explicit tuning uses com.jancar.radio.FmService and the fmradio.freq.valid extra in MHz x 100 units (105.3 -> 10530), the path previously used in 0.3. No radio-session or mute commands are sent. No automatic radio startup or commands on app launch.

A manually initiated probe validates the installed getter interface, reads band/frequency first, rejects unexpected band/units, sends exactly one explicit service request, then reads the returned value once after 600 ms. There is no retry or polling. Timeout/exit prevents requests that have not yet been dispatched. In-flight synchronous Binder calls cannot be cancelled. Binding to IRadio remains flags 0 without auto-create. Starting FmService occurs only after the user presses Sintonizza while DriveRadio is foreground.

Screen values are labelled as service-reported values. Hardware tuning and audio continuity require listening. This is not a verified audio fix. CANBus, MCU, firmware, boot settings and app permissions remain unchanged. Existing favorite data is retained. Open the original radio first, then compare a different known station using Cambia frequenza (prova).
