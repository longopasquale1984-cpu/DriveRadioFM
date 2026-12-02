package it.driveradio.fm;

public final class OriginalFmRequestTest {
    static void check(int target, int expected) {
        if (OriginalFmRequest.frequencyUnits(target, 102800, 1) != expected) throw new AssertionError("Wrong OEM frequency scale: " + target);
    }
    public static void main(String[] args) {
        check(105300, 10530); check(102800, 10280); check(87500, 8750); check(108000, 10800);
        for (int[] invalid : new int[][]{{10530,102800,1},{8750,102800,1},{108100,102800,1},{105350,102800,1},{105300,10280,1},{105300,102800,0}}) {
            try {
                OriginalFmRequest.frequencyUnits(invalid[0], invalid[1], invalid[2]);
                throw new AssertionError("Invalid target/band/units accepted");
            } catch (IllegalArgumentException | IllegalStateException expected) { }
        }
        if (!"com.jancar.radio.FmService".equals(OriginalFmRequest.SERVICE) || !"fmradio.freq.valid".equals(OriginalFmRequest.EXTRA_FREQUENCY)) throw new AssertionError("OEM command changed");
        System.out.println("OEM FmService request tests passed: frequency conversion and band/unit rejection");
    }
}
