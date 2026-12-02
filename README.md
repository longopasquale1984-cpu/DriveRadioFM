# DriveRadio FM 0.9 — assisted FM activation

The user confirmed 0.8 changes the audible station and keeps audio playing, but no sound is produced when only DriveRadio is started.

0.9 adds **Attiva FM**, pinned at the top. An explicit tap launches the installed original `com.jancar.radio` app using its normal launcher intent. When audio starts, press Back to return to DriveRadio. There is no timer, forced foreground return, automatic launch on boot, or direct audio/session command. Returning does not falsely mark audio as active: the app cannot verify audible output.

**Aggiornamenti** is pinned beside Attiva FM, outside the scrolling content. Frequency/tuning and file diagnostics remain in the scrollable area. The tested 0.8 OEM FmService tuning request and frequency reader are retained without changes.

This is assisted activation, not standalone FM startup. The original Jancar app and services are still required. MCU, CANBus, firmware, boot settings and app permissions are unchanged. Existing preset data is retained.

0.8 removes the direct Binder setter. Explicit tuning uses com.jancar.radio.FmService and the fmradio.freq.valid extra in MHz x 100 units (105.3 -> 10530), the path previously used in 0.3. No radio-session or mute commands are sent. No automatic radio startup or commands on app launch.

A manually initiated probe validates the installed getter interface, reads band/frequency first, rejects unexpected band/units, sends exactly one explicit service request, then reads the returned value once after 600 ms. There is no retry or polling. Timeout/exit prevents requests that have not yet been dispatched. In-flight synchronous Binder calls cannot be cancelled. Binding to IRadio remains flags 0 without auto-create. Starting FmService occurs only after the user presses Sintonizza while DriveRadio is foreground.

Screen values are labelled as service-reported values. Hardware tuning and audio continuity require listening. This is not a verified audio fix. CANBus, MCU, firmware, boot settings and app permissions remain unchanged. Existing favorite data is retained. Open the original radio first, then compare a different known station using Cambia frequenza (prova).
