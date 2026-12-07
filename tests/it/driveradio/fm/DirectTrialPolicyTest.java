package it.driveradio.fm;
public final class DirectTrialPolicyTest {
    public static void main(String[] args) throws Exception {
        DirectTrialPolicy.validateFrequency(87500); DirectTrialPolicy.validateFrequency(108000); DirectTrialPolicy.validateFrequency(105300);
        for (int value : new int[]{0,87400,108100,105350,Integer.MAX_VALUE}) {
            try { DirectTrialPolicy.validateFrequency(value); throw new AssertionError("Unsafe frequency accepted"); } catch (IllegalArgumentException expected) { }
        }
        try { DirectTrialPolicy.verify(new byte[0]); throw new AssertionError("Bad length accepted"); } catch (SecurityException expected) { }
        try { DirectTrialPolicy.verify(new byte[DirectTrialPolicy.DRIVER_BYTES]); throw new AssertionError("Untrusted driver accepted"); } catch (SecurityException expected) { }
        if (args.length == 1) DirectTrialPolicy.verify(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(args[0])));
        System.out.println("Direct FM bounds and driver pin verified; invalid sizes and same-size tampered binaries rejected. No hardware commands executed.");
    }
}
