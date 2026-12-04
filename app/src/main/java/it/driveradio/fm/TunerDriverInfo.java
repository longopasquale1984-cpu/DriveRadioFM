package it.driveradio.fm;

/** Header inspection only: this class never loads or executes vendor code. */
final class TunerDriverInfo {
    static String describe(byte[] header, int count) {
        if (count < 20 || count > header.length || header[0] != 0x7f || header[1] != 'E' || header[2] != 'L' || header[3] != 'F')
            return "Intestazione ELF non valida o incompleta";
        int bits = header[4] == 1 ? 32 : header[4] == 2 ? 64 : 0;
        int endian = header[5];
        if (bits == 0 || (endian != 1 && endian != 2)) return "Formato ELF non riconosciuto";
        int machine = endian == 1 ? (header[18] & 255) | ((header[19] & 255) << 8)
            : ((header[18] & 255) << 8) | (header[19] & 255);
        String architecture = machine == 40 ? "ARM" : machine == 183 ? "AArch64" : machine == 3 ? "x86" : machine == 62 ? "x86_64" : "e_machine=" + machine;
        return "ELF " + bits + " bit · " + architecture + " (solo intestazione, non caricata)";
    }
}
