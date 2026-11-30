package io.github.bubbagum88.questshell.core;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Root commands through Magisk's {@code su} (spec 06). Blocking: call off the
 * main thread. Commands must be built from fixed options only, never from
 * typed text. The first use shows Magisk's prompt; "Forever" keeps the grant
 * across reboots.
 */
public final class Root {
    /** Exit code, and stdout and stderr together. Code -1: no root or it timed out. */
    public static final class Result {
        public final int code;
        public final String output;

        Result(int code, String output) {
            this.code = code;
            this.output = output;
        }

        public boolean ok() { return code == 0; }
    }

    private Root() {}

    public static Result run(String command, long timeoutSeconds) {
        try {
            Process process = new ProcessBuilder("su", "-c", command)
                    .redirectErrorStream(true)
                    .start();
            process.getOutputStream().close();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Thread reader = new Thread(() -> copy(process.getInputStream(), out), "su-output");
            reader.start();
            if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                process.destroy();
                return new Result(-1, "Timed out after " + timeoutSeconds + " s");
            }
            reader.join(1000);
            return new Result(process.exitValue(), out.toString("UTF-8").trim());
        } catch (Exception e) {
            return new Result(-1, "No root: " + e.getMessage());
        }
    }

    /** True when {@code su} runs commands as root (uid 0). */
    public static boolean available() {
        Result r = run("id -u", 30);
        return r.ok() && r.output.trim().equals("0");
    }

    /** True when the command exists on the device's PATH (as root). */
    public static boolean hasTool(String tool) {
        return run("command -v " + tool, 10).ok();
    }

    /** Parses {@code key=value} lines (as questled and qebacklight print them). */
    public static Map<String, String> keyValues(String output) {
        Map<String, String> map = new LinkedHashMap<>();
        if (output == null) return map;
        for (String line : output.split("\n")) {
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            map.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
        }
        return map;
    }

    private static void copy(InputStream in, ByteArrayOutputStream out) {
        byte[] buffer = new byte[4096];
        try {
            int n;
            while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
        } catch (Exception ignored) {
            // The process ended; what was read is kept.
        }
    }
}
