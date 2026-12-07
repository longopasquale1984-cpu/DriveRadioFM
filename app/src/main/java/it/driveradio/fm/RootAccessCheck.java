package it.driveradio.fm;

import android.content.Context;
import android.content.pm.PackageManager;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

/** Manual root availability test: su may run /system/bin/id only; no system writes. */
final class RootAccessCheck {
    private static final String[] SU_PATHS = {"/system/xbin/su", "/system/bin/su", "/sbin/su", "/su/bin/su", "/debug_ramdisk/su", "/data/local/bin/su", "/data/local/xbin/su"};
    static final class Result {
        final String summary, details;
        Result(String summary, String details) { this.summary = summary; this.details = details; }
    }
    static Result inspect(Context context, AtomicBoolean canceled) {
        StringBuilder details = new StringBuilder("DriveRadio FM 0.22 · Verifica root\n");
        details.append("UID DriveRadio: ").append(android.os.Process.myUid()).append('\n');
        String[] packages = {"com.topjohnwu.magisk", "eu.chainfire.supersu", "com.noshufou.android.su", "com.koushikdutta.superuser"};
        String[] names = {"Magisk", "SuperSU", "Superuser", "Superuser Koush"};
        for (int i = 0; i < packages.length; i++) {
            try { context.getPackageManager().getPackageInfo(packages[i], 0); details.append("App individuata: ").append(names[i]).append('\n'); }
            catch (PackageManager.NameNotFoundException ignored) { }
        }
        details.append("La presenza o assenza delle app di gestione non dimostra lo stato root.\n");
        String command = "su";
        for (String path : SU_PATHS) {
            File file = new File(path);
            details.append(path).append(": eseguibile=").append(file.canExecute()).append('\n');
            if (command.equals("su") && file.canExecute()) command = path;
        }
        if (canceled.get()) return new Result("Verifica annullata. Root non verificato.", details.toString());
        if (android.os.Process.myUid() == 0) return new Result("Root confermato: il processo DriveRadio ha UID 0.", details.toString());
        String summary;
        try {
            // Exactly one reviewed identity command. No interpolation, script or user-supplied argument.
            Process process = new ProcessBuilder(command, "-c", "/system/bin/id").start();
            RootCheckRunner.Result result = RootCheckRunner.await(process, canceled, 20000L);
            details.append("Comando: ").append(command).append(" -c /system/bin/id\n");
            details.append("Stato: ").append(result.status).append("\nExit: ").append(result.exit);
            details.append("\nstdout:\n").append(result.output).append("\nstderr:\n").append(result.error);
            switch (result.status) {
                case GRANTED: summary = "Root confermato: DriveRadio ha ottenuto UID 0 per il controllo."; break;
                case TIMEOUT: summary = "Nessuna risposta entro 20 secondi. Root non verificato: la richiesta potrebbe essere ancora in attesa di autorizzazione."; break;
                case CANCELED: summary = "Verifica annullata. Root non verificato."; break;
                case NOT_CONFIRMED: summary = "Root non confermato: il comando e' stato rifiutato, non e' compatibile o non ha restituito UID 0."; break;
                default: summary = "Verifica non completata. Root non verificato."; break;
            }
        } catch (IOException | SecurityException e) {
            details.append("Avvio su non disponibile: ").append(e.getClass().getSimpleName()).append('\n');
            summary = "Root non verificato: DriveRadio non riesce ad avviare il comando su.";
        }
        summary += "\n\nIl controllo esegue soltanto id: non installa il root e non modifica il sistema o la radio. L'indipendenza FM non e' ancora provata.";
        return new Result(summary, details.toString());
    }
}
