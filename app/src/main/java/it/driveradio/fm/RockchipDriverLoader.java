package it.driveradio.fm;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Build;
import com.jancar.radio.rk.RkFMJni;
import java.io.*;
import java.util.Arrays;
import java.util.zip.*;

/** Extracts a single pinned driver from the installed stock APK into this app's private cache. */
final class RockchipDriverLoader {
    static RkFMJni load(Context context) throws Exception {
        if (!Arrays.asList(Build.SUPPORTED_ABIS).contains("armeabi-v7a")) throw new IllegalStateException("ABI ARM 32 bit non disponibile");
        ApplicationInfo app = context.getPackageManager().getApplicationInfo("com.jancar.radio", 0);
        byte[] bytes = new byte[DirectTrialPolicy.DRIVER_BYTES];
        try (ZipFile apk = new ZipFile(app.sourceDir)) {
            ZipEntry entry = apk.getEntry("lib/armeabi-v7a/liba1000.so");
            if (entry == null || entry.getSize() != bytes.length) throw new SecurityException("Driver FM atteso non presente");
            try (InputStream input = apk.getInputStream(entry)) {
                int count = 0;
                while (count < bytes.length) { int n = input.read(bytes, count, bytes.length-count); if (n <= 0) throw new EOFException("Driver incompleto"); count += n; }
                if (input.read() != -1) throw new SecurityException("Driver oltre la dimensione prevista");
            }
        }
        DirectTrialPolicy.verify(bytes);
        File directory = new File(context.getCodeCacheDir(), "fm-driver-trial");
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Cache privata non disponibile");
        File verified = File.createTempFile("pinned-", ".so", directory);
        try {
            try (FileOutputStream out = new FileOutputStream(verified)) { out.write(bytes); }
            if (!verified.setReadOnly()) throw new IOException("Protezione driver privato non riuscita");
            System.load(verified.getAbsolutePath());
            return new RkFMJni();
        } finally { verified.delete(); }
    }
}
