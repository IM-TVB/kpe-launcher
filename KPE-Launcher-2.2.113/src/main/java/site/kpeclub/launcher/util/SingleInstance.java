package site.kpeclub.launcher.util;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Makes sure only ONE launcher window runs at a time.
 *
 * How it works:
 *  - The first launcher takes an operating-system file lock (instance.lock). The OS releases the lock
 *    by itself when the process ends, even after a crash, so it can never get "stuck".
 *  - The first launcher also listens on a local port (127.0.0.1 only) and writes the port to instance.port.
 *  - A second launcher cannot get the lock. It connects to that port, sends "SHOW", and exits.
 *    The first launcher then brings its window to the front.
 * If anything about this fails (no permission, ...) the launcher starts normally: this must never
 * stop a player from playing.
 */
public final class SingleInstance {

    private static final String SHOW_COMMAND = "SHOW";

    // kept in static fields on purpose: if these were garbage collected, the lock would be released
    private static FileChannel lockChannel;
    private static FileLock lock;
    private static ServerSocket server;
    private static volatile Runnable onShowRequest;

    private SingleInstance() {}

    private static Path lockFile() { return LauncherConfig.ROOT_DIR.resolve("instance.lock"); }
    private static Path portFile() { return LauncherConfig.ROOT_DIR.resolve("instance.port"); }

    /**
     * @return true if this process is the only launcher and may continue,
     *         false if another launcher is already running (it has been asked to show its window).
     */
    public static boolean acquire() {
        try {
            Files.createDirectories(LauncherConfig.ROOT_DIR);
            // A launcher that is just closing (for example during an update) may still hold the lock for a
            // moment. Try for about 3 seconds before deciding that another launcher is really running.
            for (int attempt = 0; attempt < 12; attempt++) {
                if (tryLock()) {
                    startListener();
                    return true;
                }
                if (askRunningInstanceToShow()) return false;   // it answered: it is alive
                sleep(250);
            }
            return false; // locked by a launcher that is still starting up, or hung: do not open a second one
        } catch (Throwable t) {
            StartupLog.write("single-instance check failed (continuing normally)", t);
            return true;
        }
    }

    /** Called by the main window: runs on the JavaFX thread when another launcher asks us to show. */
    public static void setOnShowRequest(Runnable r) {
        onShowRequest = r;
    }

    private static boolean tryLock() throws IOException {
        FileChannel ch = FileChannel.open(lockFile(), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            FileLock l = ch.tryLock();
            if (l == null) {
                ch.close();
                return false;
            }
            lockChannel = ch;
            lock = l;
            return true;
        } catch (OverlappingFileLockException e) {   // already held inside this same JVM
            ch.close();
            return false;
        } catch (IOException e) {
            ch.close();
            throw e;
        }
    }

    private static void startListener() {
        try {
            ServerSocket s = new ServerSocket(0, 8, InetAddress.getLoopbackAddress());
            server = s;
            Files.writeString(portFile(), Integer.toString(s.getLocalPort()), StandardCharsets.UTF_8);
            Thread t = new Thread(() -> acceptLoop(s), "kpe-single-instance");
            t.setDaemon(true);
            t.start();
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try { Files.deleteIfExists(portFile()); } catch (IOException ignored) { /* harmless */ }
            }));
        } catch (IOException e) {
            // no listener: the lock still prevents a second window, we just cannot raise this one
            StartupLog.write("single-instance listener could not start", e);
        }
    }

    private static void acceptLoop(ServerSocket s) {
        while (!s.isClosed()) {
            try (Socket c = s.accept()) {
                c.setSoTimeout(1000);
                BufferedReader in = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.US_ASCII), 16);
                String line = in.readLine();               // at most 16 characters are buffered
                if (SHOW_COMMAND.equals(line)) {
                    Runnable r = onShowRequest;
                    if (r != null) javafx.application.Platform.runLater(r);
                }
            } catch (IOException | RuntimeException e) {
                // a broken or silent client, or JavaFX not ready yet: ignore and keep listening
            }
        }
    }

    private static boolean askRunningInstanceToShow() {
        try {
            int port = Integer.parseInt(Files.readString(portFile(), StandardCharsets.UTF_8).trim());
            if (port < 1024 || port > 65535) return false;
            try (Socket c = new Socket()) {
                c.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 500);
                c.setSoTimeout(500);
                Writer w = new OutputStreamWriter(c.getOutputStream(), StandardCharsets.US_ASCII);
                w.write(SHOW_COMMAND + "\n");
                w.flush();
                return true;
            }
        } catch (Exception e) {
            return false;   // no port file, stale port, or not answering yet
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
