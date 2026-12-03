package it.driveradio.fm;
import java.util.*;

/** Static instruction windows only. No value propagation or vendor execution. */
final class AudioRouteReport {
    static boolean routeCall(String caller, String target) {
        String c = caller.toLowerCase(Locale.ROOT), t = target.toLowerCase(Locale.ROOT);
        int paren = t.indexOf('('); if (paren >= 0) t = t.substring(0, paren);
        boolean original = c.startsWith("lcom/jancar/radio/");
        return (original && (t.contains("/sdk/audio/") || t.contains("/services/audio/")))
            || (t.contains("#requestradio") && !t.contains("#requestradiota"))
            || t.endsWith("#switchaudioto")
            || (original && t.endsWith("#setforceuse"));
    }
    private static String compact(String ref) {
        return ref.replace("Lcom/jancar/", "").replace("Ljava/lang/String;", "String").replace("Landroid/", "android/");
    }
    static List<String> summarize(DexInspector info) {
        List<String> out = new ArrayList<>();
        out.add("SORGENTE FM: SOLO LETTURA FILE");
        out.add("Nessun comando audio eseguito.");
        out.add("Tipi dichiarati; valori runtime ancora sconosciuti.");
        List<String> refs = new ArrayList<>();
        for (Map.Entry<String,List<String>> method : info.calls.entrySet()) {
            for (String target : method.getValue()) if (routeCall(method.getKey(), target)) {
                String line = compact(method.getKey()) + " -> " + compact(target);
                if (!refs.contains(line)) refs.add(line);
            }
        }
        Collections.sort(refs, (a,b) -> Boolean.compare(!a.startsWith("radio/"), !b.startsWith("radio/")));
        out.add("Collegamenti trovati: " + refs.size());
        for (int i = 0; i < Math.min(refs.size(), 12); i++) out.add(refs.get(i));
        if (refs.size() > 12) out.add("Altri collegamenti nel report completo: " + (refs.size() - 12));
        int signatures = 0;
        for (Map.Entry<String,List<String>> entry : info.methods.entrySet()) {
            String owner = entry.getKey().toLowerCase(Locale.ROOT);
            if (!owner.contains("/sdk/audio/")) continue;
            for (String signature : entry.getValue()) {
                String method = signature.substring(0, signature.indexOf('(')).toLowerCase(Locale.ROOT);
                if ((method.contains("radio") || method.contains("request") || method.contains("focus")) && signatures++ < 10)
                    out.add("API " + compact(entry.getKey()) + " " + compact(signature));
            }
        }
        out.add("Istruzioni vicine: ordine nel file, non prova del flusso.");
        int windows = 0;
        List<String> callers = new ArrayList<>(info.routeDetails.keySet());
        Collections.sort(callers, (a,b) -> Boolean.compare(!a.startsWith("Lcom/jancar/radio/"), !b.startsWith("Lcom/jancar/radio/")));
        for (String caller : callers) {
            if (windows++ >= 3) break;
            out.add("METODO " + compact(caller));
            List<String> details = info.routeDetails.get(caller);
            for (int i = 0; i < Math.min(details.size(), 12); i++) out.add(compact(details.get(i)));
            if (details.size() > 12) out.add("Ulteriori istruzioni nel report completo.");
        }
        out.add("Metodi analizzati: " + info.calls.size() + "; segnalazioni: " + info.traceErrors.size());
        if (!info.traceErrors.isEmpty()) out.add(info.traceErrors.get(0));
        if (info.calls.size() >= 7000) out.add("Limite metodi raggiunto: analisi parziale.");
        out.add("Questa versione non corregge ancora l'avvio autonomo.");
        return out;
    }
    static List<String> full(DexInspector info) {
        List<String> out = new ArrayList<>(summarize(info));
        for (Map.Entry<String,List<String>> entry : info.routeDetails.entrySet()) {
            out.add("METODO " + entry.getKey()); out.addAll(entry.getValue());
        }
        for (Map.Entry<String,List<String>> entry : info.calls.entrySet())
            for (String target : entry.getValue()) if (routeCall(entry.getKey(), target)) out.add(entry.getKey() + " -> " + target);
        return out;
    }
}
