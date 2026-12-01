package it.driveradio.fm;

import java.nio.file.*;
import java.util.*;

public final class DexInspectorTest {
    private static void equal(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
    public static void main(String[] args) throws Exception {
        byte[] dex = Files.readAllBytes(Paths.get(args[0]));
        DexInspector info = new DexInspector(); info.read(dex);
        String owner = "Lcom/jancar/services/radio/IRadio$Stub;";
        equal("com.jancar.services.radio.IRadio", info.descriptors.get(owner));
        equal("1", info.transactions.get(owner + "#open"));
        equal("2", info.transactions.get(owner + "#close"));
        equal("4", info.transactions.get(owner + "#getFreq"));
        equal("29", info.transactions.get(owner + "#unMute"));
        List<String> methods = info.methods.get("Lcom/jancar/services/radio/IRadio;");
        if (methods == null || !methods.contains("getFreq() → I") || !methods.contains("open(Ljava/lang/String;) → V")) throw new AssertionError("Method prototypes not decoded: " + methods);
        for (byte[] invalid : new byte[][]{new byte[0], new byte[112], Arrays.copyOf(dex, 112)}) {
            boolean rejected = false;
            try { new DexInspector().read(invalid); } catch (IllegalArgumentException expected) { rejected = true; }
            if (!rejected) throw new AssertionError("Malformed DEX accepted");
        }
        // A failed parse must not prevent a later valid read.
        try { info.read(new byte[0]); } catch (IllegalArgumentException expected) { }
        info.read(dex); equal("29", info.transactions.get(owner + "#unMute"));
        System.out.println("Read-only DEX inspection checks passed");
    }
}
