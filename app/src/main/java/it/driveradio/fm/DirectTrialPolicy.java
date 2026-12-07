package it.driveradio.fm;

import java.security.MessageDigest;

/** Exact driver revision and FM limits; no arbitrary native code may be loaded. */
final class DirectTrialPolicy {
    static final String DRIVER_SHA256 = "dbb8cef65fedc5d746646ab9b4ae2085ec775cc76c6e1c645719584197b1e6a7";
    static final int DRIVER_BYTES = 26172;
    static final int TRIAL_MS = 20000;
    static void validateFrequency(int khz) {
        if (khz < 87500 || khz > 108000 || khz % 100 != 0) throw new IllegalArgumentException("Frequenza FM non valida");
    }
    static void verify(byte[] bytes) throws Exception {
        if (bytes.length != DRIVER_BYTES) throw new SecurityException("Dimensione driver non riconosciuta");
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder hex = new StringBuilder();
        for (byte b : digest) hex.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
        if (!DRIVER_SHA256.equals(hex.toString())) throw new SecurityException("Driver diverso dalla revisione esaminata: prova bloccata");
    }
}
