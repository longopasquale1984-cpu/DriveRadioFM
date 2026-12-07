package it.driveradio.fm;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.provider.Settings;

/** Observes Android package/boot metadata. Never starts or stops the OEM application. */
final class ColdTrialPreparation {
    private static SharedPreferences prefs(Context context) { return context.getSharedPreferences("driveradio_cold_trial_v1", Context.MODE_PRIVATE); }
    static boolean stopped(Context context) {
        try { return (context.getPackageManager().getApplicationInfo("com.jancar.radio",0).flags & ApplicationInfo.FLAG_STOPPED) != 0; }
        catch (Exception unknown) { return false; }
    }
    static int boot(Context context) {
        try { return Settings.Global.getInt(context.getContentResolver(), "boot_count", -1); }
        catch (Exception unknown) { return -1; }
    }
    static void observe(Context context) {
        SharedPreferences p = prefs(context);
        if (!stopped(context)) { p.edit().remove("stopped.boot").commit(); return; }
        int current = boot(context);
        if (current >= 0 && !p.contains("stopped.boot")) p.edit().putInt("stopped.boot", current).commit();
    }
    static ColdTrialGate.State state(Context context) {
        return ColdTrialGate.state(stopped(context), prefs(context).getInt("stopped.boot",-1), boot(context));
    }
    static boolean ready(Context context) { return state(context) != ColdTrialGate.State.NOT_STOPPED; }
    static String evidence(Context context) {
        return "FLAG_STOPPED Jancar=" + stopped(context) + "\nBoot osservato con Jancar arrestata=" + prefs(context).getInt("stopped.boot",-1)
            + "\nBoot attuale=" + boot(context) + "\nEsito preparazione=" + state(context) + "\n" + ColdTrialGate.qualification(state(context));
    }
}
