package it.driveradio.fm;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructStat;
import java.io.InputStream;
import java.util.Arrays;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Passive evidence only. No device open, ioctl, JNI, Binder command or permission request. */
final class TunerAccessReport {
    static final class Result {
        final String summary, details;
        Result(String summary, String details) { this.summary = summary; this.details = details; }
    }
    private static String accessLabel(int result) { return result == 1 ? "consentito" : result == 0 ? "negato" : "non verificato"; }
    private static int accessResult(int mode, String label, StringBuilder report) {
        try { return Os.access("/dev/fm", mode) ? 1 : 0; }
        catch (ErrnoException e) {
            report.append("\naccess(").append(label).append(") errno: ").append(e.errno);
            return e.errno == OsConstants.EACCES || e.errno == OsConstants.EPERM ? 0 : -1;
        }
    }
    static Result inspect(Context context) {
        StringBuilder report = new StringBuilder("DriveRadio FM 0.21 · Verifica preliminare sintonizzatore\n");
        report.append("Android SDK: ").append(Build.VERSION.SDK_INT).append("\nABI supportate: ").append(Arrays.toString(Build.SUPPORTED_ABIS));
        report.append("\nUID DriveRadio: ").append(android.os.Process.myUid()).append('\n');
        String driver;
        try {
            // stat/access examine metadata and access bits; they do not open the tuner.
            StructStat stat = Os.stat("/dev/fm");
            boolean characterDevice = OsConstants.S_ISCHR(stat.st_mode);
            int readable = accessResult(OsConstants.R_OK, "R_OK", report);
            int writable = accessResult(OsConstants.W_OK, "W_OK", report);
            driver = !characterDevice ? "nodo presente, tipo inatteso" : readable < 0 || writable < 0 ? "verifica dei permessi non completata" : readable == 1 && writable == 1
                ? "permessi di lettura e scrittura presenti" : "accesso diretto non consentito dai permessi";
            report.append("\n/dev/fm: presente\nTipo: ").append(characterDevice ? "dispositivo a caratteri" : "altro");
            report.append("\nModo: ").append(Integer.toOctalString(stat.st_mode & 07777));
            report.append("\nUID/GID nodo: ").append(stat.st_uid).append('/').append(stat.st_gid);
            report.append("\naccess(R_OK): ").append(accessLabel(readable)).append("\naccess(W_OK): ").append(accessLabel(writable)).append('\n');
        } catch (ErrnoException e) {
            driver = e.errno == OsConstants.ENOENT ? "nodo /dev/fm non presente" : "metadati non accessibili";
            report.append("\n/dev/fm stat/access errno: ").append(e.errno).append('\n');
        } catch (SecurityException e) {
            driver = "metadati non accessibili"; report.append("\n/dev/fm: SecurityException\n");
        }
        String[] permissions = {"android.permission.MODIFY_AUDIO_ROUTING", "android.permission.CAPTURE_AUDIO_OUTPUT",
            "android.permission.MODIFY_AUDIO_SETTINGS", "android.permission.RECORD_AUDIO"};
        for (String permission : permissions) report.append('\n').append(permission.substring("android.permission.".length())).append(": ")
            .append(context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED ? "concesso" : "non concesso");
        boolean routing = context.checkSelfPermission(permissions[0]) == PackageManager.PERMISSION_GRANTED;
        report.append("\n\n");
        String libraryStatus = "non individuata nell'APK installato";
        try {
            PackageManager pm = context.getPackageManager();
            PackageInfo info = pm.getPackageInfo("com.jancar.radio", 0);
            ApplicationInfo app = info.applicationInfo;
            report.append("Radio Jancar: ").append(info.versionName).append("\nUID Jancar: ").append(app.uid);
            report.append("\nStessa firma di DriveRadio: ").append(pm.checkSignatures(context.getPackageName(), "com.jancar.radio") == PackageManager.SIGNATURE_MATCH);
            try (ZipFile apk = new ZipFile(app.sourceDir)) {
                for (String abi : Build.SUPPORTED_ABIS) {
                    String path = "lib/" + abi + "/liba1000.so";
                    ZipEntry entry = apk.getEntry(path); if (entry == null) continue;
                    byte[] header = new byte[20]; int count = 0;
                    try (InputStream input = apk.getInputStream(entry)) {
                        while (count < header.length) { int n = input.read(header, count, header.length - count); if (n <= 0) break; count += n; }
                    }
                    libraryStatus = TunerDriverInfo.describe(header, count);
                    report.append("\nLibreria nell'APK: ").append(path).append("\nIntestazione: ").append(libraryStatus);
                    break;
                }
            }
        } catch (Exception e) { report.append("\nIspezione APK Jancar non disponibile: ").append(e.getClass().getSimpleName()); }
        report.append("\n\nLimiti: stat/access non provano che apertura, ioctl o SELinux consentano l'uso del driver. Nessuna libreria e' stata caricata. Non sono stati verificati instradamento audio o comandi al volante.");
        report.append("\nNessun dispositivo aperto; nessun comando FM, MCU, CANBus, root o modifica di sistema eseguito dalla verifica.\nDriveRadio continua a usare il funzionamento assistito esistente.");
        String summary = "Driver FM: " + driver + ".\n\nGestione audio privilegiata: " + (routing ? "permesso presente" : "permesso non concesso")
            + ".\n\nLibreria: " + libraryStatus + ".\n\nQuesta e' una verifica dei permessi, non una prova di ascolto. DriveRadio non e' ancora indipendente.";
        return new Result(summary, report.toString());
    }
}
