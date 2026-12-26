package site.kpeclub.launcher.util;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;

/** Writes startup problems to a small log file so they can be found later (the launcher has no console). */
public final class StartupLog {

    private static final long MAX_BYTES = 256 * 1024;

    private StartupLog() {}

    public static Path file() {
        try {
            Path dir = LauncherConfig.ROOT_DIR;
            if (dir != null) return dir.resolve("kpe-launcher-startup.log");
        } catch (Throwable ignored) {
            // fall back below
        }
        return Path.of(System.getProperty("java.io.tmpdir", "."), "kpe-launcher-startup.log");
    }

    public static void write(String where, Throwable t) {
        try {
            Path f = file();
            Files.createDirectories(f.toAbsolutePath().getParent());
            if (Files.exists(f) && Files.size(f) > MAX_BYTES) Files.delete(f);
            StringWriter sw = new StringWriter();
            sw.append(LocalDateTime.now().toString()).append("  ").append(where).append('\n');
            if (t != null) t.printStackTrace(new PrintWriter(sw));
            sw.append('\n');
            Files.writeString(f, sw.toString(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Throwable ignored) {
            // logging must never crash the launcher
        }
    }
}
