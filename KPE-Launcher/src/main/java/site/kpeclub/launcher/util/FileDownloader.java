package site.kpeclub.launcher.util;

import java.io.IOException;
import java.io.InputStream;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;

/**
 * Safe file downloads for the whole launcher.
 *
 * Fixes the old behaviour where a download that was cut off (internet drop, app closed)
 * left a half-written file that was later treated as "already downloaded" and crashed the game:
 *  - writes to "<file>.part" first, then moves it into place only when complete
 *  - checks the SHA-1 hash when Mojang gives one
 *  - follows redirects, uses system proxy settings, falls back to HTTP/1.1 on retry, and retries 3 times
 */
public final class FileDownloader {

    static {
        // Prefer IPv4 stack by default so broken/partial IPv6 ISP routes do not blackhole HTTPS requests
        if (System.getProperty("java.net.preferIPv4Stack") == null) {
            System.setProperty("java.net.preferIPv4Stack", "true");
        }
    }

    private static final java.util.concurrent.atomic.AtomicLong PART_SEQ = new java.util.concurrent.atomic.AtomicLong();

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(20))
            .proxy(ProxySelector.getDefault())
            .build();

    /** HTTP error response. 4xx errors are permanent, so they are not retried. */
    static final class HttpStatusError extends IOException {
        private final int status;
        HttpStatusError(int status, String url) {
            super("HTTP " + status + " for " + url);
            this.status = status;
        }
        /** Permanent errors (404, 403 ...). 408 (timeout) and 429 (rate limit) are temporary, so they ARE retried. */
        boolean isClientError() { return status >= 400 && status < 500 && status != 408 && status != 429; }
    }

    private static final java.util.concurrent.ScheduledExecutorService STALL_WATCHDOG =
            java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "kpe-dl-watchdog");
                t.setDaemon(true);
                return t;
            });

    /**
     * Wraps an InputStream with a per-read idle timeout so a half-open TCP socket
     * (e.g. Wi-Fi or mobile data drop mid-download) cannot block in.read() forever.
     */
    public static InputStream withIdleTimeout(InputStream delegate, long idleTimeoutMillis) {
        final java.util.concurrent.atomic.AtomicLong lastActivity = new java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis());
        final java.util.concurrent.atomic.AtomicBoolean timedOut = new java.util.concurrent.atomic.AtomicBoolean(false);
        final java.util.concurrent.ScheduledFuture<?> task = STALL_WATCHDOG.scheduleAtFixedRate(() -> {
            if (System.currentTimeMillis() - lastActivity.get() >= idleTimeoutMillis) {
                timedOut.set(true);
                try { delegate.close(); } catch (IOException ignored) {}
            }
        }, Math.max(1000L, idleTimeoutMillis / 3), Math.max(1000L, idleTimeoutMillis / 3), java.util.concurrent.TimeUnit.MILLISECONDS);
        return new InputStream() {
            @Override public int read() throws IOException {
                try {
                    int b = delegate.read();
                    lastActivity.set(System.currentTimeMillis());
                    return b;
                } catch (IOException e) {
                    if (timedOut.get()) throw new IOException("Download stalled (no data for " + (idleTimeoutMillis / 1000L) + "s)", e);
                    throw e;
                }
            }
            @Override public int read(byte[] b, int off, int len) throws IOException {
                try {
                    int n = delegate.read(b, off, len);
                    lastActivity.set(System.currentTimeMillis());
                    return n;
                } catch (IOException e) {
                    if (timedOut.get()) throw new IOException("Download stalled (no data for " + (idleTimeoutMillis / 1000L) + "s)", e);
                    throw e;
                }
            }
            @Override public void close() throws IOException {
                task.cancel(false);
                delegate.close();
            }
        };
    }

    private FileDownloader() {}

    public static HttpClient http() { return HTTP; }

    /** Downloads a text/JSON URL fully into a String. */
    public static String getString(String url) throws IOException, InterruptedException {
        Safe.requireHttps(url);
        IOException last = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                HttpRequest.Builder rb = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(60))
                        .header("User-Agent", "KPEClubLauncher/" + site.kpeclub.launcher.download.LauncherUpdater.CURRENT_VERSION)
                        .GET();
                if (attempt > 1) {
                    rb.version(HttpClient.Version.HTTP_1_1);
                }
                HttpResponse<InputStream> resp = HTTP.send(rb.build(), HttpResponse.BodyHandlers.ofInputStream());
                Safe.requireHttps(resp.uri().toString());
                if (resp.statusCode() >= 400) {
                    resp.body().close();
                    throw new HttpStatusError(resp.statusCode(), url);
                }
                try (InputStream in = withIdleTimeout(resp.body(), 30_000L)) {
                    byte[] bytes = in.readNBytes(16 * 1024 * 1024 + 1);
                    if (bytes.length > 16 * 1024 * 1024) {
                        throw new IOException("Response too large (>16 MB) for " + url);
                    }
                    return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
                }
            } catch (IOException e) {
                if (e instanceof HttpStatusError h && h.isClientError()) throw e;
                last = e;
                Thread.sleep(400L * attempt);
            }
        }
        throw last;
    }

    /** True if the file exists and (when known) has the expected size. Cheap check, no hashing. */
    public static boolean looksComplete(Path file, long expectedSize) {
        try {
            if (!Files.isRegularFile(file)) return false;
            long size = Files.size(file);
            if (size == 0 && expectedSize != 0) return false;
            return expectedSize <= 0 || size == expectedSize;
        } catch (IOException e) {
            return false;
        }
    }

    /** True if the file exists, matches expectedSize (when > 0), and matches expectedSha1 (when provided). */
    public static boolean isVerifiedComplete(Path file, String expectedSha1, long expectedSize) {
        if (!looksComplete(file, expectedSize)) return false;
        if (expectedSha1 == null || expectedSha1.isBlank()) return true;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            try (InputStream in = Files.newInputStream(file)) {
                byte[] buf = new byte[32 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    md.update(buf, 0, n);
                }
            }
            return HexFormat.of().formatHex(md.digest()).equalsIgnoreCase(expectedSha1);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Downloads url to dest unless a complete copy is already there.
     * @param sha1 expected SHA-1 (hex) or null if unknown
     * @param size expected size in bytes or 0 if unknown
     */
    public static void fetch(String url, Path dest, String sha1, long size) throws IOException, InterruptedException {
        fetch(url, dest, sha1, size, null);
    }

    public static void fetch(String url, Path dest, String sha1, long size, java.util.function.Consumer<String> hostValidator)
            throws IOException, InterruptedException {
        Safe.requireHttps(url);
        if (hostValidator != null) hostValidator.accept(url);
        if (sha1 != null && !sha1.isBlank() && !Safe.isValidSha1Hex(sha1)) {
            throw new SecurityException("Invalid SHA-1 checksum format for " + url);
        }
        if (Files.isSymbolicLink(dest)) {
            throw new SecurityException("Refusing to download into symbolic link: " + dest);
        }
        if (isVerifiedComplete(dest, sha1, size)) return;
        Files.createDirectories(dest.getParent());
        Path part = dest.resolveSibling(dest.getFileName() + ".part." + PART_SEQ.incrementAndGet());

        IOException last = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                HttpRequest.Builder rb = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofMinutes(5))
                        .header("User-Agent", "KPEClubLauncher/" + site.kpeclub.launcher.download.LauncherUpdater.CURRENT_VERSION)
                        .GET();
                if (attempt > 1) {
                    rb.version(HttpClient.Version.HTTP_1_1);
                }
                HttpResponse<InputStream> resp = HTTP.send(rb.build(), HttpResponse.BodyHandlers.ofInputStream());
                String finalUri = resp.uri().toString();
                Safe.requireHttps(finalUri);
                if (hostValidator != null) hostValidator.accept(finalUri);
                if (resp.statusCode() >= 400) {
                    resp.body().close();
                    throw new HttpStatusError(resp.statusCode(), url);
                }
                MessageDigest md = MessageDigest.getInstance("SHA-1");
                long written = 0;
                try (InputStream in = withIdleTimeout(resp.body(), 45_000L);
                     var out = Files.newOutputStream(part, StandardOpenOption.CREATE,
                             StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
                    byte[] buf = new byte[32 * 1024];
                    int n;
                    long maxAllowed = size > 0 ? size : 512L * 1024L * 1024L;
                    while ((n = in.read(buf)) > 0) {
                        if (Thread.currentThread().isInterrupted()) {
                            throw new InterruptedException("Download interrupted.");
                        }
                        written += n;
                        if (written > maxAllowed) {
                            throw new IOException("Download exceeded maximum expected size (" + maxAllowed + " bytes) for " + url);
                        }
                        out.write(buf, 0, n);
                        md.update(buf, 0, n);
                    }
                }
                if (size > 0 && written != size) {
                    throw new IOException("Incomplete download (expected " + size + " bytes, got " + written + ") for " + url);
                }
                if (sha1 != null && !sha1.isBlank()
                        && !HexFormat.of().formatHex(md.digest()).equalsIgnoreCase(sha1)) {
                    throw new IOException("Corrupted download (hash mismatch) for " + url);
                }
                try {
                    Files.move(part, dest, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(part, dest, StandardCopyOption.REPLACE_EXISTING);
                }
                return;
            } catch (IOException e) {
                if (e instanceof HttpStatusError h && h.isClientError()) {
                    Files.deleteIfExists(part);
                    throw e;
                }
                last = e;
                Files.deleteIfExists(part);
                Thread.sleep(500L * attempt);
            } catch (InterruptedException e) {
                try { Files.deleteIfExists(part); } catch (IOException ignored) {}
                throw e;
            } catch (java.security.NoSuchAlgorithmException e) {
                Files.deleteIfExists(part);
                throw new IOException(e);
            }
        }
        throw new IOException("Failed to download " + url + ": " + (last != null ? last.getMessage() : "unknown"), last);
    }
}
