package it.driveradio.fm;

import java.util.Locale;

/** Scope static inspection to FM lifecycle, its actual launcher and shared audio helpers. */
final class StartupProfile {
    static String owner(String className) { return className == null ? null : "L" + className.replace('.', '/') + ";"; }
    static boolean resource(String owner) { return owner.toLowerCase(Locale.ROOT).matches(".*/r(?:\\$[^;]*)?;"); }
    static boolean includes(String owner, String launchOwner) {
        if (resource(owner)) return false;
        String lower = owner.toLowerCase(Locale.ROOT);
        if (launchOwner != null && (owner.equals(launchOwner) || owner.startsWith(launchOwner.substring(0, launchOwner.length() - 1) + "$"))) return true;
        return lower.contains("/radio/fmservice") || lower.contains("/radio/internal/") || lower.contains("/radio/rk/")
            || lower.contains("/radio/page/page_radio") || lower.contains("/radio/service/")
            || (lower.contains("/radio/") && lower.endsWith("activity;"))
            || lower.contains("/sdk/") || lower.contains("/core/app/")
            || lower.contains("/services/audio/") || lower.contains("/services/media/")
            || lower.contains("/services/radio/radioservice");
    }
    static boolean keepEdge(String ref) {
        int hash = ref.indexOf('#'); if (hash < 0) return false;
        String type = ref.substring(0, hash).toLowerCase(Locale.ROOT);
        String method = ref.substring(hash + 1, ref.indexOf('(', hash)).toLowerCase(Locale.ROOT);
        if (resource(type)) return false;
        if (type.contains("/widget/") || type.contains("/view/") || type.startsWith("Landroid/view/".toLowerCase(Locale.ROOT)))
            return method.contains("audiofocus");
        if (type.contains("jancar")) return true;
        return type.startsWith("landroid/media/") || method.contains("audiofocus")
            || method.equals("startservice") || method.equals("bindservice") || method.equals("sendbroadcast");
    }
    static boolean meaningfulConstant(String owner, String field) {
        if (resource(owner)) return false;
        String type = owner.toLowerCase(Locale.ROOT), key = field.toLowerCase(Locale.ROOT);
        return (type.contains("/sdk/") || type.contains("/services/audio/") || type.endsWith("/fmservice;"))
            && key.matches(".*(source|audio|tuner|fm).*" ) && !key.contains("rds");
    }
}
