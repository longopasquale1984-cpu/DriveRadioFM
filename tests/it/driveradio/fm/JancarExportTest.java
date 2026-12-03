package it.driveradio.fm;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
public final class JancarExportTest {
    public static void main(String[] args) throws Exception {
        Path source = Files.createTempFile("jancar-original-", ".apk");
        byte[] original = {0, 1, 2, 3, -1, 99}; Files.write(source, original);
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            JancarExport.write(bytes, Arrays.asList(new JancarExport.Source("com.jancar.radio/base.apk", source.toFile())), "version=168");
            try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
                if (!zip.getNextEntry().getName().equals("com.jancar.radio/base.apk")) throw new AssertionError("APK entry missing");
                ByteArrayOutputStream read = new ByteArrayOutputStream(); byte[] buffer = new byte[128]; int n;
                while ((n = zip.read(buffer)) != -1) read.write(buffer, 0, n);
                if (!Arrays.equals(original, read.toByteArray())) throw new AssertionError("APK bytes altered");
                if (!zip.getNextEntry().getName().equals("export-info.txt")) throw new AssertionError("Manifest missing");
                read.reset(); while ((n = zip.read(buffer)) != -1) read.write(buffer, 0, n);
                if (!read.toString("UTF-8").contains("6 bytes") || !read.toString("UTF-8").contains("version=168")) throw new AssertionError("Export metadata missing");
            }
            if (!Arrays.equals(original, Files.readAllBytes(source))) throw new AssertionError("Installed original altered");
            try {
                JancarExport.write(new ByteArrayOutputStream(), Arrays.asList(new JancarExport.Source("../invalid.apk", source.toFile())), "");
                throw new AssertionError("Unsafe ZIP path accepted");
            } catch (IOException expected) { }
        } finally { Files.deleteIfExists(source); }
        System.out.println("APK export verified: byte-identical copies, metadata, originals unchanged and ZIP path checks");
    }
}
