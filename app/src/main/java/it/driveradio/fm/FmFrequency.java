package it.driveradio.fm;

import java.math.BigDecimal;
import java.util.Locale;

/** FM frequencies use the OEM service's MHz x 100 representation. */
final class FmFrequency {
    static int parse(String value) {
        BigDecimal mhz = new BigDecimal(value.trim().replace(',', '.'));
        int units = mhz.multiply(new BigDecimal("100")).intValueExact();
        if (units < 8750 || units > 10800 || units % 10 != 0) {
            throw new IllegalArgumentException("Frequenza FM non valida");
        }
        return units;
    }

    static String format(int units) {
        return String.format(Locale.ROOT, "%.1f", units / 100.0);
    }
}
