package it.driveradio.fm;

/** OEM FmService uses MHz x 100, unlike IRadio.getFreq which returns kHz. */
final class OriginalFmRequest {
    static final String PACKAGE = "com.jancar.radio";
    static final String SERVICE = "com.jancar.radio.FmService";
    static final String ACTION_SEEK_NEXT = "fmradio.seek.next";
    static final String ACTION_SEEK_PREVIOUS = "fmradio.seek.previous";
    static final String ACTION_STOP = "fmradio.turnoff";
    static final String EXTRA_FREQUENCY = "fmradio.freq.valid";
    static int frequencyUnits(int targetKhz, int observedKhz, int band) {
        if (targetKhz < 87500 || targetKhz > 108000 || targetKhz % 100 != 0)
            throw new IllegalArgumentException("Frequenza FM non valida");
        if (band != 1 || observedKhz < 87500 || observedKhz > 108000)
            throw new IllegalStateException("Banda o unità diverse da quelle verificate: comando non inviato");
        return targetKhz / 10;
    }
}
