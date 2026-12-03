package it.driveradio.fm;

import java.io.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;

/** Copies package files only; never alters or loads the installed originals. */
final class JancarExport {
    static final long MAX_BYTES = 768L * 1024 * 1024;
    static final class Source {
        final String name;
        final File file;
        Source(String name, File file) { this.name = name; this.file = file; }
    }
    static void write(OutputStream destination, List<Source> files, String description) throws IOException {
        if (files.isEmpty()) throw new IOException("Nessun APK trovato");
        long total = 0;
        Set<String> names = new HashSet<>();
        StringBuilder report = new StringBuilder(description).append("\nSHA-256 e dimensioni delle copie:\n");
        try (ZipOutputStream zip = new ZipOutputStream(destination)) {
            for (Source source : files) {
                if (!source.name.matches("[a-zA-Z0-9_./-]+") || source.name.contains("..") || source.name.startsWith("/") || !names.add(source.name))
                    throw new IOException("Nome file esportazione non valido");
                MessageDigest digest;
                try { digest = MessageDigest.getInstance("SHA-256"); }
                catch (NoSuchAlgorithmException e) { throw new IOException(e); }
                zip.putNextEntry(new ZipEntry(source.name));
                long size = 0;
                try (InputStream input = new FileInputStream(source.file)) {
                    byte[] buffer = new byte[32768]; int count;
                    while ((count = input.read(buffer)) != -1) {
                        total += count; size += count;
                        if (total > MAX_BYTES) throw new IOException("File Jancar oltre il limite di 768 MB");
                        zip.write(buffer, 0, count); digest.update(buffer, 0, count);
                    }
                }
                zip.closeEntry();
                if (size == 0) throw new IOException("File vuoto: " + source.name);
                StringBuilder hash = new StringBuilder();
                for (byte b : digest.digest()) hash.append(String.format(Locale.ROOT, "%02x", b & 255));
                report.append(source.name).append(" | ").append(size).append(" bytes | ").append(hash).append('\n');
            }
            zip.putNextEntry(new ZipEntry("export-info.txt"));
            zip.write(report.toString().getBytes("UTF-8")); zip.closeEntry();
        }
    }
}
