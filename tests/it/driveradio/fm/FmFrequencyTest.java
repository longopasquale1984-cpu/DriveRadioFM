package it.driveradio.fm;

/** Regression checks for human MHz input versus OEM MHz x 100 units. */
public final class FmFrequencyTest {
    private static void equal(int expected, String input) {
        if (FmFrequency.parse(input) != expected) throw new AssertionError(input);
    }
    private static void reject(String input) {
        try { FmFrequency.parse(input); }
        catch (RuntimeException expected) { return; }
        throw new AssertionError("Accepted invalid FM frequency: " + input);
    }
    public static void main(String[] args) {
        equal(10530, "105.3"); equal(10530, "105,3"); equal(10530, " 105.30 ");
        equal(8750, "87.5"); equal(10800, "108"); equal(10000, "100.0");
        for (String value : new String[]{"1053", "10530", "87.4", "108.1", "105.35", "", "abc", "NaN", "-105.3", "999999999999999999999999"}) reject(value);
        if (!"105.3".equals(FmFrequency.format(10530))) throw new AssertionError("MHz display");
        java.util.Locale.setDefault(java.util.Locale.ITALY);
        if (!"105.3".equals(FmFrequency.format(10530))) throw new AssertionError("Locale-dependent frequency");
        System.out.println("FM frequency regression checks passed");
    }
}
