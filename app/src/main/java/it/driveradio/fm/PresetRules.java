package it.driveradio.fm;

final class PresetRules {
    static final int COUNT = 12;
    static void validate(int slot, String name, int khz, String logo) {
        if (slot < 0 || slot >= COUNT || name == null || name.trim().isEmpty() || name.trim().length() > 60)
            throw new IllegalArgumentException("Inserisci un nome e una posizione validi");
        if (khz < 87500 || khz > 108000 || khz % 100 != 0)
            throw new IllegalArgumentException("Scegli una frequenza da 87.5 a 108.0 MHz, a passi di 0.1");
        if (logo == null || !java.util.Arrays.asList("", "radio105", "rds", "rtl", "radioitalia", "virgin", "deejay").contains(logo))
            throw new IllegalArgumentException("Logo non valido");
    }
    static int step(int khz, int direction) {
        if (khz < 87500 || khz > 108000 || khz % 100 != 0 || (direction != -1 && direction != 1))
            throw new IllegalArgumentException("Attendi una frequenza FM valida");
        int target = khz + direction * 100;
        return target > 108000 ? 87500 : target < 87500 ? 108000 : target;
    }
}
