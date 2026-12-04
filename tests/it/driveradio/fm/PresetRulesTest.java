package it.driveradio.fm;
public final class PresetRulesTest {
    public static void main(String[] args) {
        PresetRules.validate(0, "Radio 105", 105300, "radio105");
        PresetRules.validate(11, "Radio locale", 87500, "");
        if (PresetRules.step(105300, 1) != 105400 || PresetRules.step(87500, -1) != 108000 || PresetRules.step(108000, 1) != 87500)
            throw new AssertionError("FM step or band wrap");
        for (int bad : new int[]{87400,108100,105350}) {
            try { PresetRules.validate(0,"FM",bad,""); throw new AssertionError("Invalid frequency stored"); } catch (IllegalArgumentException expected) { }
        }
        for (int bad : new int[]{-1,12}) {
            try { PresetRules.validate(bad,"FM",105300,""); throw new AssertionError("Invalid slot"); } catch (IllegalArgumentException expected) { }
        }
        try { PresetRules.validate(0," ",105300,""); throw new AssertionError("Empty name"); } catch (IllegalArgumentException expected) { }
        try { PresetRules.validate(0,"FM",105300,"https://remote/logo"); throw new AssertionError("Remote image accepted"); } catch (IllegalArgumentException expected) { }
        System.out.println("Preset validation and 100 kHz steps verified, including FM boundaries and local-only logos");
    }
}
