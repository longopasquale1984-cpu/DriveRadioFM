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
        String value = ref.substring(0, ref.indexOf('(') >= 0 ? ref.indexOf('(') : ref.length()).toLowerCase(Locale.ROOT);
        if (value.endsWith("#getresources") || value.endsWith("#getresourceasstream")) return false;
        return value.contains("/audio/") || value.contains("/media/") || value.contains("/jni/")
            || value.matches(".*#.*(audio|focus|source|mute|power|native|render|record|startservice|bindservice).*" )
            || ((value.contains("/sdk/") || value.contains("/radio/")) && value.matches(".*#.*(open|start|play|resume).*"));
    }
    private static int priority(String line) {
        String s = line.toLowerCase(Locale.ROOT);
        if (s.contains("requestaudiofocus") || s.contains("setforceuse") || s.contains("startrecording") || s.contains("audiotrack.play")) return 4;
        if (s.contains("startservice") || s.contains("bindservice") || s.contains("createaudiopatch") || s.contains("startrender")) return 3;
        if (s.contains("powerup") || s.contains("setsource") || s.contains("requestsource")) return 2;
        return 1;
    }
    static List<String> summarize(DexInspector info) {
        List<String> out = new ArrayList<>();
        out.add("DIAGNOSI AVVIO: SOLO FILE");
        out.add("Nessun servizio avviato o comando audio inviato.");
        out.add("Riferimenti statici: non provano ordine/esecuzione.");
        out.add("Attivita originale: " + (info.launchOwner == null ? "non individuata" : shortRef(info.launchOwner)));
        List<String> roots = new ArrayList<>();
        for (String key : info.calls.keySet()) if ((key.contains("/FmService;") || key.contains("/RadioMainActivity;") || (info.launchOwner != null && key.startsWith(info.launchOwner + "#")))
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
        // Include asynchronous audio methods as static references, without claiming reachability.
        for (Map.Entry<String,List<String>> method : info.calls.entrySet()) {
            for (String target : method.getValue()) {
                if (audio(target)) {
                    String edge = shortRef(method.getKey()) + " -> " + shortRef(target);
                    if (!found.contains("CALL " + edge)) found.add("REF " + edge);
                }
            }
        }
        List<String> ordered = new ArrayList<>(found);
        Collections.sort(ordered, (a, b) -> Integer.compare(priority(b), priority(a)));
        int count = 0;
        for (String line : ordered) { if (++count > 48) break; out.add(line); }
        if (found.size() > 48) out.add("Altri riferimenti: " + (found.size() - 48));
        count = 0;
        for (Map.Entry<String,String> field : info.startupConstants.entrySet()) {
            if (++count > 8) break;
            out.add("CONST " + shortRef(field.getKey()) + " = " + field.getValue());
        }
        if (!info.traceErrors.isEmpty()) {
            out.add("Analisi parziale: " + info.traceErrors.size() + " errori");
            out.add(info.traceErrors.get(0));
        }
        if (info.calls.size() >= 7000) out.add("Limite metodi raggiunto: analisi parziale");
        out.add("Metodi analizzati: " + info.calls.size());
        out.add("CALL: percorsi statici; REF: altri metodi, esecuzione non provata.");
        out.add("Il report non identifica da solo una correzione audio.");
        return out;
    }
}
