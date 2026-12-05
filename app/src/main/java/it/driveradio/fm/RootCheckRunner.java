package it.driveradio.fm;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Collects one fixed identity check. Never accepts or launches a shell command. */
final class RootCheckRunner {
    enum Status { GRANTED, NOT_CONFIRMED, TIMEOUT, CANCELED, ERROR }
    static final class Result {
        final Status status;
        final String output, error;
        final Integer exit;
        Result(Status status, String output, String error, Integer exit) {
            this.status = status; this.output = output; this.error = error; this.exit = exit;
        }
    }
    private static final int OUTPUT_LIMIT = 2048;
    private static final Pattern UID = Pattern.compile("(?m)^uid=([0-9]+)(?:\\([^\\r\\n)]*\\))?(?=\\s|$)");
    static boolean confirmsRoot(int exit, String output) {
        Matcher match = UID.matcher(output);
        return exit == 0 && match.find() && match.group(1).equals("0");
    }
    static Result await(Process process, AtomicBoolean canceled, long timeoutMs) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(), err = new ByteArrayOutputStream();
        Integer exit = null;
        Status status = Status.ERROR;
        long start = System.nanoTime();
        try {
            process.getOutputStream().close(); // No interactive input is ever sent.
            while (true) {
                if (canceled.get()) { status = Status.CANCELED; break; }
                drain(process.getInputStream(), out); drain(process.getErrorStream(), err);
                try {
                    exit = process.exitValue();
                    drain(process.getInputStream(), out); drain(process.getErrorStream(), err);
                    status = confirmsRoot(exit, text(out)) ? Status.GRANTED : Status.NOT_CONFIRMED;
                    break;
                } catch (IllegalThreadStateException pending) { }
                if ((System.nanoTime() - start) / 1000000L >= timeoutMs) { status = Status.TIMEOUT; break; }
                Thread.sleep(25);
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt(); status = Status.CANCELED;
        } catch (IOException failure) {
            status = Status.ERROR;
        } finally {
            process.destroy();
            close(process.getInputStream()); close(process.getErrorStream());
            try { process.getOutputStream().close(); } catch (IOException ignored) { }
        }
        return new Result(status, text(out), text(err), exit);
    }
    private static void drain(InputStream input, ByteArrayOutputStream output) throws IOException {
        byte[] buffer = new byte[256];
        int remaining = OUTPUT_LIMIT - output.size();
        while (remaining > 0) {
            int available = input.available(); if (available <= 0) break;
            int count = input.read(buffer, 0, Math.min(buffer.length, Math.min(available, remaining)));
            if (count <= 0) break;
            output.write(buffer, 0, count); remaining -= count;
        }
    }
    private static String text(ByteArrayOutputStream output) { return new String(output.toByteArray(), StandardCharsets.UTF_8); }
    private static void close(InputStream stream) { try { stream.close(); } catch (IOException ignored) { } }
}
