package it.driveradio.fm;

import java.nio.charset.StandardCharsets;
import java.util.*;

/** Reads DEX metadata as bytes. Never loads or executes vendor classes. */
final class DexInspector {
    final Map<String, String> transactions = new TreeMap<>();
    final Map<String, String> descriptors = new TreeMap<>();
    final Map<String, List<String>> methods = new TreeMap<>();
    final Map<String, List<String>> calls = new TreeMap<>();
    final Map<String, List<String>> literals = new TreeMap<>();
    final Map<String, String> startupConstants = new TreeMap<>();
    final Map<String, List<String>> routeDetails = new TreeMap<>();
    final List<String> traceErrors = new ArrayList<>();
    private final boolean startupMode;
    final String launchOwner;
    private boolean traceClass;
    DexInspector() { this(false, null); }
    DexInspector(boolean startupMode) { this(startupMode, null); }
    DexInspector(boolean startupMode, String launcherClass) { this.startupMode = startupMode; launchOwner = StartupProfile.owner(launcherClass); }
    private int traceEdges;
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
                boolean radioInterface = lower.endsWith("/iradio;") || lower.endsWith("/iradio$stub;") || lower.endsWith("/iradiocallback;") || lower.endsWith("/iradiocallback$stub;") || lower.endsWith("/iviradio;");
                traceClass = startupMode && StartupProfile.includes(owner, launchOwner) && !owner.contains("$Stub");
                if (!radioInterface && !traceClass) continue;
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
                        if (startupMode && startupConstants.size() < 150 && StartupProfile.meaningfulConstant(owner, name))
                            record(startupConstants, owner + "#" + name, value);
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
            index = add(index, c.uleb()); c.uleb(); int code = c.uleb();
            checkIndex(index, methodCount);
            int p = methodIds + index * 8;
            int proto = u16(p + 2); checkIndex(proto, protoCount);
            String name = string(u32(p + 4));
            if (traceClass && code != 0 && calls.size() < 7000) {
                String caller = reference(index);
                try { scanCode(caller, code); }
                catch (IllegalArgumentException e) { if (traceErrors.size() < 12) traceErrors.add(caller + ": " + e.getMessage()); }
            }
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
    private String reference(int index) {
        checkIndex(index, methodCount);
        int p = methodIds + index * 8, proto = u16(p + 2); checkIndex(proto, protoCount);
        int q = protos + proto * 12;
        StringBuilder ref = new StringBuilder(type(u16(p))).append('#').append(string(u32(p + 4))).append('(');
        int parameters = u32(q + 8);
        if (parameters != 0) {
            int n = u32(parameters); if (n < 0 || n > 1024) throw new IllegalArgumentException("Parametri DEX oltre limite");
            for (int j = 0; j < n; j++) { if (j > 0) ref.append(','); ref.append(type(u16(parameters + 4 + j * 2))); }
        }
        return ref.append(") → ").append(type(u32(q + 4))).toString();
    }
    private void scanCode(String caller, int code) {
        int count = u32(code + 12), start = code + 16;
        if (count < 0 || count > 1000000) throw new IllegalArgumentException("Metodo DEX oltre limite");
        bounds(start, count * 2);
        List<String> edges = new ArrayList<>(), stringsFound = new ArrayList<>();
        List<String> context = new ArrayList<>(), windows = new ArrayList<>();
        int lastWindow = -100;
        for (int pc = 0; pc < count;) {
            int at = start + pc * 2, word = u16(at), opcode = word & 255;
            int width;
            String detail = null;
            if (opcode == 0 && word != 0) {
                // Payload is data, never instructions. Size arithmetic is bounded before skipping.
                long payload;
                if (word == 0x0100) { bounds(at, 8); payload = 4L + u16(at + 2) * 2L; }
                else if (word == 0x0200) { bounds(at, 4); payload = 2L + u16(at + 2) * 4L; }
                else if (word == 0x0300) {
                    bounds(at, 8); long elements = u32(at + 4) & 0xffffffffL;
                    payload = 4L + (u16(at + 2) * elements + 1) / 2;
                } else throw new IllegalArgumentException("Payload DEX sconosciuto");
                if (payload > count - pc) throw new IllegalArgumentException("Payload DEX incompleto");
                width = (int)payload;
            } else {
                width = DexInstructionWidths.width(opcode);
                if (width > count - pc) throw new IllegalArgumentException("Istruzione DEX incompleta");
                if ((opcode >= 0x6e && opcode <= 0x72) || (opcode >= 0x74 && opcode <= 0x78) || opcode == 0xfa || opcode == 0xfb) {
                    String target = reference(u16(at + 2));
                    detail = "INVOKE " + invokeRegisters(word, at, opcode) + " " + target;
                    if (AudioRouteReport.routeCall(caller, target) && pc - lastWindow > 2 && windows.size() < 64) {
                        windows.addAll(context);
                        windows.add("@" + pc + " " + detail);
                        lastWindow = pc;
                    }
                    if (StartupProfile.keepEdge(target) && edges.size() < 180 && traceEdges < 20000 && !edges.contains(target)) { edges.add(target); traceEdges++; }
                }
                if (opcode == 0x1a || opcode == 0x1b) {
                    String value = string(opcode == 0x1a ? u16(at + 2) : u32(at + 2));
                    detail = "STRING v" + (word >>> 8) + " = " + value.replace('\n', ' ').replace('\r', ' ');
                    if (stringsFound.size() < 12 && value.length() < 180 && !stringsFound.contains(value)) stringsFound.add(value);
                }
            }
            if (detail == null) {
                if (opcode == 0x12) detail = "CONST v" + ((word >>> 8) & 15) + " = " + ((short)word >> 12);
                else if (opcode == 0x13) detail = "CONST v" + (word >>> 8) + " = " + (short)u16(at + 2);
                else if (opcode == 0x14) detail = "CONST v" + (word >>> 8) + " = " + u32(at + 2);
                else if (opcode == 0x15) detail = "CONST v" + (word >>> 8) + " = " + (u16(at + 2) << 16);
                else if (opcode >= 0x52 && opcode <= 0x6d) {
                    int f = u16(at + 2); checkIndex(f, fieldCount);
                    detail = "FIELD op=" + Integer.toHexString(opcode) + " regs=" + Integer.toHexString(word >>> 8)
                        + " " + type(u16(fields + f * 8)) + "#" + string(u32(fields + f * 8 + 4));
                } else {
                    StringBuilder raw = new StringBuilder("OP");
                    for (int j = 0; j < Math.min(width, 5); j++) raw.append(' ').append(Integer.toHexString(u16(at + j * 2)));
                    detail = raw.toString();
                }
            }
            context.add("  @" + pc + " " + detail);
            if (context.size() > 5) context.remove(0);
            pc += width;
        }
        if (calls.containsKey(caller) && (!calls.get(caller).equals(edges) || !literals.get(caller).equals(stringsFound))) {
            if (traceErrors.size() < 12) traceErrors.add("Definizioni diverse: " + caller);
            return;
        }
        if ((edges.size() >= 180 || traceEdges >= 20000) && traceErrors.size() < 12) traceErrors.add("Limite chiamate: " + caller);
        calls.put(caller, edges); literals.put(caller, stringsFound);
        if (!windows.isEmpty() && routeDetails.size() < 80) routeDetails.put(caller, windows);
    }
    private String invokeRegisters(int word, int at, int opcode) {
        if ((opcode >= 0x74 && opcode <= 0x78) || opcode == 0xfb) {
            int n = word >>> 8, first = u16(at + 4);
            return n == 0 ? "{}" : "{v" + first + "..v" + (first + n - 1) + "}";
        }
        int n = word >>> 12, packed = u16(at + 4);
        if (n > 5) throw new IllegalArgumentException("Registri invoke non validi");
        StringBuilder out = new StringBuilder("{");
        for (int j = 0; j < n; j++) { if (j > 0) out.append(','); out.append('v').append(j == 4 ? (word >>> 8) & 15 : (packed >>> (j * 4)) & 15); }
        return out.append('}').toString();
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
