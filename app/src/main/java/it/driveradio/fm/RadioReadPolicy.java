package it.driveradio.fm;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Reject firmware whose file metadata does not match the two confirmed getters. */
final class RadioReadPolicy {
    static final String DESCRIPTOR = "com.jancar.services.radio.IRadio";
    static final int GET_FREQUENCY = 4;
    static final int GET_BAND = 6;
    static void validate(Map<String, String> descriptors, Map<String, String> transactions,
                         Map<String, List<String>> methods) {
        String stub = "Lcom/jancar/services/radio/IRadio$Stub;";
        List<String> signatures = methods.get("Lcom/jancar/services/radio/IRadio;");
        if (!DESCRIPTOR.equals(descriptors.get(stub))
                || !"4".equals(transactions.get(stub + "#getFreq"))
                || !"6".equals(transactions.get(stub + "#getBand"))
                || signatures == null || !signatures.contains("getFreq() → I")
                || !signatures.contains("getBand() → I")) {
            throw new IllegalArgumentException("Interfaccia diversa o incompleta: lettura live non eseguita");
        }
    }
    static void validateTuning(DexInspector info) {
        validate(info.descriptors, info.transactions, info.methods);
        String stub = "Lcom/jancar/services/radio/IRadio$Stub;";
        List<String> signatures = info.methods.get("Lcom/jancar/services/radio/IRadio;");
        if (!"3".equals(info.transactions.get(stub + "#setFreq")) || !signatures.contains("setFreq(I) → V"))
            throw new IllegalArgumentException("Comando setFreq non verificato nei file: sintonia non eseguita");
    }
    static String formatFrequency(int raw) {
        double mhz;
        if (raw >= 8750 && raw <= 10800) mhz = raw / 100.0;
        else if (raw >= 87500 && raw <= 108000) return String.format(Locale.ROOT, "%.2f MHz", raw / 1000.0);
        else if (raw >= 87500000 && raw <= 108000000) mhz = raw / 1000000.0;
        else return "Formato non riconosciuto (nessuna conversione)";
        return String.format(Locale.ROOT, "%.2f MHz (conversione da verificare)", mhz);
    }
}
