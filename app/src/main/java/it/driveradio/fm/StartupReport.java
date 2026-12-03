package it.driveradio.fm;

import java.util.*;

/** A bounded static call-reference report; never claims runtime execution order. */
final class StartupReport {
    private static String shortRef(String ref) {
        String value = ref.substring(0, ref.indexOf('(') >= 0 ? ref.indexOf('(') : ref.length());
        value = value.replace("Lcom/jancar/", "").replace("Landroid/", "android/").replace(";", "").trim().replace('/', '.').replace('#', '.');
        return value.length() > 100 ? value.substring(0, 97) + "…" : value;
    }
    private static boolean audio(String ref) {
        String value = ref.toLowerCase(Locale.ROOT);
        return value.contains("/audio/") || value.contains("/media/") || value.contains("/jni/")
            || value.matches(".*#.*(audio|focus|source|mute|power|native).*" )
            || ((value.contains("/sdk/") || value.contains("/radio/")) && value.matches(".*#.*(open|start|play|resume).*"));
    }
    static List<String> summarize(DexInspector info) {
        List<String> out = new ArrayList<>();
        out.add("DIAGNOSI AVVIO: SOLO FILE");
        out.add("Nessun servizio avviato o comando audio inviato.");
        out.add("Riferimenti statici: non provano ordine/esecuzione.");
        List<String> roots = new ArrayList<>();
        for (String key : info.calls.keySet()) if ((key.contains("/FmService;") || key.contains("/RadioMainActivity;"))
                && (key.contains("#onCreate(") || key.contains("#onStartCommand(") || key.contains("#onResume("))) roots.add(key);
        out.add("Punti avvio trovati: " + roots.size());
        LinkedHashSet<String> found = new LinkedHashSet<>();
        int scanned = 0;
        for (String root : roots) {
            ArrayDeque<String> queue = new ArrayDeque<>(); Map<String,Integer> depth = new HashMap<>();
            queue.add(root); depth.put(root, 0);
            while (!queue.isEmpty() && scanned++ < 700) {
                String caller = queue.removeFirst(); int level = depth.get(caller);
                List<String> constants = info.literals.get(caller);
                if (constants == null) constants = Collections.emptyList();
                for (String value : constants) {
                    String lower = value.toLowerCase(Locale.ROOT);
                    if (lower.matches(".*(audio|radio|source|focus|mute|fmradio).*"))
                        found.add("TXT " + shortRef(caller) + ": " + value.replace('\n',' ').replace('\r',' '));
                }
                List<String> targets = info.calls.get(caller);
                if (targets == null) continue;
                for (String target : targets) {
                    if (audio(target)) found.add("CALL " + shortRef(caller) + " -> " + shortRef(target));
                    if (level < 5 && info.calls.containsKey(target) && !depth.containsKey(target)) {
                        depth.put(target, level + 1); queue.addLast(target);
                    }
                }
            }
        }
        if (found.isEmpty()) {
            out.add("Nessun percorso audio diretto trovato.");
            for (String root : roots) {
                int shown = 0;
                for (String target : info.calls.get(root)) { if (++shown > 5) break; found.add("CALL " + shortRef(root) + " -> " + shortRef(target)); }
            }
        }
        int count = 0;
        for (String line : found) { if (++count > 32) break; out.add(line); }
        if (found.size() > 32) out.add("Altri riferimenti: " + (found.size() - 32));
        count = 0;
        for (Map.Entry<String,String> field : info.startupConstants.entrySet()) {
            String key = field.getKey().toLowerCase(Locale.ROOT);
            if (!(key.contains("/audio/") || key.contains("#source") || key.contains("#radio"))) continue;
            if (++count > 8) break;
            out.add("CONST " + shortRef(field.getKey()) + " = " + field.getValue());
        }
        if (!info.traceErrors.isEmpty()) {
            out.add("Analisi parziale: " + info.traceErrors.size() + " errori");
            out.add(info.traceErrors.get(0));
        }
        if (info.calls.size() >= 7000) out.add("Limite metodi raggiunto: analisi parziale");
        out.add("Metodi analizzati: " + info.calls.size());
        out.add("Il report non identifica da solo una correzione audio.");
        return out;
    }
}
