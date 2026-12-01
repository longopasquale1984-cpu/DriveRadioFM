package it.driveradio.fm;

import java.nio.charset.StandardCharsets;
import java.util.*;

/** Reads DEX metadata as bytes. Never loads or executes vendor classes. */
final class DexInspector {
    final Map<String, String> transactions = new TreeMap<>();
    final Map<String, String> descriptors = new TreeMap<>();
    final Map<String, List<String>> methods = new TreeMap<>();
    private byte[] bytes;
    private int strings, types, protos, fields, methodIds;
    private int stringCount, typeCount, protoCount, fieldCount, methodCount;

    void read(byte[] data) {
        bytes = data;
        try {
            if (data.length < 112 || data[0] != 'd' || data[1] != 'e' || data[2] != 'x' || data[3] != '\n') throw new IllegalArgumentException("DEX non riconosciuto");
            if (u32(40) != 0x12345678) throw new IllegalArgumentException("Formato DEX non supportato");
            stringCount = count(56); strings = offset(60, stringCount, 4);
            typeCount = count(64); types = offset(68, typeCount, 4);
            protoCount = count(72); protos = offset(76, protoCount, 12);
            fieldCount = count(80); fields = offset(84, fieldCount, 8);
            methodCount = count(88); methodIds = offset(92, methodCount, 8);
            int classCount = count(96), classes = offset(100, classCount, 32);
            for (int i = 0; i < classCount; i++) {
                int p = classes + i * 32;
                String owner = type(u32(p));
                String lower = owner.toLowerCase(Locale.ROOT);
                if (!lower.contains("jancar") || !(lower.endsWith("/iradio;") || lower.endsWith("/iradio$stub;") || lower.endsWith("/iradiocallback;") || lower.endsWith("/iradiocallback$stub;") || lower.endsWith("/iviradio;"))) continue;
                List<String> signatures = methods.get(owner);
                if (signatures == null) { signatures = new ArrayList<>(); methods.put(owner, signatures); }
                int classData = u32(p + 24);
                if (classData == 0) continue;
                Cursor c = new Cursor(classData);
                int staticCount = c.uleb(), instanceCount = c.uleb(), directCount = c.uleb(), virtualCount = c.uleb();
                if ((long) staticCount + instanceCount + directCount + virtualCount > 200000) throw new IllegalArgumentException("Classe troppo grande");
                int[] statics = new int[staticCount];
                int index = 0;
                for (int j = 0; j < staticCount; j++) { index = add(index, c.uleb()); statics[j] = index; c.uleb(); }
                for (int j = 0; j < instanceCount; j++) { c.uleb(); c.uleb(); }
                readMethods(c, directCount, signatures);
                readMethods(c, virtualCount, signatures);
                int valuesOffset = u32(p + 28);
                if (valuesOffset != 0) {
                    Cursor values = new Cursor(valuesOffset);
                    int n = values.uleb();
                    if (n > staticCount) throw new IllegalArgumentException("Campi DEX non validi");
                    for (int j = 0; j < n; j++) {
                        int f = statics[j]; checkIndex(f, fieldCount);
                        String name = string(u32(fields + f * 8 + 4));
                        String value = value(values, 0);
                        if (name.startsWith("TRANSACTION_")) record(transactions, owner + "#" + name.substring(12), value);
                        if (name.equals("DESCRIPTOR")) record(descriptors, owner, value);
                    }
                }
                Collections.sort(signatures);
            }
        } finally { bytes = null; }
    }
    private void record(Map<String, String> target, String key, String value) {
        String prior = target.get(key);
        if (prior == null || prior.equals(value)) target.put(key, value);
        else if (!prior.contains("[" + value + "]")) target.put(key, "CONFLITTO [" + prior + "] / [" + value + "]");
    }
    private int add(int left, int right) {
        long n = (long) left + right;
        if (n > Integer.MAX_VALUE) throw new IllegalArgumentException("Indice DEX non valido");
        return (int) n;
    }
    private void readMethods(Cursor c, int n, List<String> output) {
        int index = 0;
        for (int i = 0; i < n; i++) {
            index = add(index, c.uleb()); c.uleb(); c.uleb();
            checkIndex(index, methodCount);
            int p = methodIds + index * 8;
            int proto = u16(p + 2); checkIndex(proto, protoCount);
            String name = string(u32(p + 4));
            if (name.startsWith("<")) continue;
            int q = protos + proto * 12;
            StringBuilder signature = new StringBuilder(name).append('(');
            int parameters = u32(q + 8);
            if (parameters != 0) {
                int count = u32(parameters);
                if (count > 1024) throw new IllegalArgumentException("Troppi parametri");
                for (int j = 0; j < count; j++) {
                    if (j > 0) signature.append(',');
                    signature.append(type(u16(parameters + 4 + j * 2)));
                }
            }
            signature.append(") → ").append(type(u32(q + 4)));
            if (!output.contains(signature.toString())) output.add(signature.toString());
        }
    }
    private String value(Cursor c, int depth) {
        if (depth > 8) throw new IllegalArgumentException("Valore DEX troppo complesso");
        int header = c.byteValue(), kind = header & 31, arg = header >>> 5;
        if (kind == 0x1e) return "null";
        if (kind == 0x1f) return arg == 0 ? "false" : "true";
        if (kind == 0x1c) {
            int n = c.uleb(); if (n > 10000) throw new IllegalArgumentException("Array DEX troppo grande");
            for (int i = 0; i < n; i++) value(c, depth + 1);
            return "[array]";
        }
        if (kind == 0x1d) {
            c.uleb(); int n = c.uleb(); if (n > 10000) throw new IllegalArgumentException("Annotazione DEX troppo grande");
            for (int i = 0; i < n; i++) { c.uleb(); value(c, depth + 1); }
            return "[annotation]";
        }
        long number = 0;
        for (int i = 0; i <= arg; i++) number |= (long)c.byteValue() << (8 * i);
        if (kind == 0x17) return string((int)number);
        if (kind == 0x04 || kind == 0x02 || kind == 0x00 || kind == 0x06) {
            int shift = 64 - (arg + 1) * 8;
            number = (number << shift) >> shift;
        }
        return Long.toString(number);
    }
    private void checkIndex(int i, int count) { if (i < 0 || i >= count) throw new IllegalArgumentException("Indice DEX fuori limite"); }
    private int count(int at) { int n = u32(at); if (n < 0 || n > 1000000) throw new IllegalArgumentException("Tabella DEX troppo grande"); return n; }
    private int offset(int at, int count, int width) {
        int off = u32(at);
        if (off < 0 || (long)off + (long)count * width > bytes.length) throw new IllegalArgumentException("Tabella DEX incompleta");
        return off;
    }
    private int u16(int at) { bounds(at, 2); return (bytes[at] & 255) | ((bytes[at + 1] & 255) << 8); }
    private int u32(int at) { bounds(at, 4); return (bytes[at] & 255) | ((bytes[at + 1] & 255) << 8) | ((bytes[at + 2] & 255) << 16) | ((bytes[at + 3] & 255) << 24); }
    private void bounds(int at, int size) { if (at < 0 || (long)at + size > bytes.length) throw new IllegalArgumentException("DEX incompleto"); }
    private String type(int i) { checkIndex(i, typeCount); return string(u32(types + i * 4)); }
    private String string(int i) {
        checkIndex(i, stringCount);
        Cursor c = new Cursor(u32(strings + i * 4)); c.uleb(); int start = c.at;
        while (c.byteValue() != 0) if (c.at - start > 10000) throw new IllegalArgumentException("Stringa DEX troppo lunga");
        return new String(bytes, start, c.at - start - 1, StandardCharsets.UTF_8);
    }
    private final class Cursor {
        int at;
        Cursor(int p) { at = p; }
        int byteValue() { bounds(at, 1); return bytes[at++] & 255; }
        int uleb() {
            long result = 0;
            for (int shift = 0; shift < 35; shift += 7) {
                int value = byteValue(); result |= (long)(value & 127) << shift;
                if ((value & 128) == 0) { if (result > Integer.MAX_VALUE) break; return (int)result; }
            }
            throw new IllegalArgumentException("ULEB DEX non valido");
        }
    }
}
