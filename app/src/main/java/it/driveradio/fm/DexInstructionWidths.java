package it.driveradio.fm;

/** Standard DEX code-unit widths. Unknown/quickened opcodes fail closed. */
final class DexInstructionWidths {
    static int width(int opcode) {
        if (opcode == 0x18) return 5;
        if (opcode == 0xfa || opcode == 0xfb) return 4;
        if (opcode == 0x03 || opcode == 0x06 || opcode == 0x09 || opcode == 0x14 || opcode == 0x17
                || opcode == 0x1b || (opcode >= 0x24 && opcode <= 0x26) || (opcode >= 0x2a && opcode <= 0x2c)
                || (opcode >= 0x6e && opcode <= 0x72) || (opcode >= 0x74 && opcode <= 0x78) || opcode == 0xfc || opcode == 0xfd) return 3;
        if (opcode == 0x02 || opcode == 0x05 || opcode == 0x08 || opcode == 0x13 || opcode == 0x15 || opcode == 0x16
                || opcode == 0x19 || opcode == 0x1a || opcode == 0x1c || opcode == 0x1f || opcode == 0x20
                || opcode == 0x22 || opcode == 0x23 || opcode == 0x29 || (opcode >= 0x2d && opcode <= 0x3d)
                || (opcode >= 0x44 && opcode <= 0x6d) || (opcode >= 0x90 && opcode <= 0xaf)
                || (opcode >= 0xd0 && opcode <= 0xe2) || opcode == 0xfe || opcode == 0xff) return 2;
        if ((opcode >= 0 && opcode <= 0x12) || opcode == 0x1d || opcode == 0x1e || opcode == 0x21 || opcode == 0x27 || opcode == 0x28
                || (opcode >= 0x7b && opcode <= 0x8f) || (opcode >= 0xb0 && opcode <= 0xcf)) return 1;
        throw new IllegalArgumentException("Opcode DEX non supportato: " + opcode);
    }
}
