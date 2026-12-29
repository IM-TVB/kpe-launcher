package site.kpeclub.client;

import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * Built-in gameplay video recorder for KPE Client.
 *
 * Uses ffmpeg's Windows GDI grabber to record the exact game window rectangle straight to H.264 MP4
 * with almost zero main-thread cost. When ffmpeg is unavailable, falls back to a pure-Java MJPEG AVI
 * recorder using AWT Robot, so recording always works offline with no external tools.
 *
 * This class deliberately has no Minecraft imports so it is shared verbatim between 1.16.5 and 1.21.11.
 */
public final class KpeRecorder {
    private static final String CONFIG_FILE = "kpeclient-record.properties";
    private static volatile boolean recording = false;
    private static volatile long startedAt = 0L;
    private static volatile String outputPath = "";
    private static volatile String mode = "";
    private static volatile String lastMessage = "";

    private static int fps = 24;
    private static int crf = 24;
    private static int maxWidth = 1280;
    private static int threads = 2;
    private static boolean adaptive = true;
    private static int maxMinutes = 30;
    private static boolean showIndicator = true;
    private static String customFfmpeg = "";
    private static Path videosDir = null;

    private static Process process = null;
    private static Thread captureThread = null;
    private static volatile boolean stopRequested = false;
    private static AviWriter aviWriter = null;
    private static RectProvider rectProvider = null;
    private static java.util.function.IntSupplier fpsProvider = null;
    private static String activeProfile = "";

    /** Supplies {x, y, width, height} of the game client area in screen pixels. */
    public interface RectProvider {
        int[] rect();
    }

    private KpeRecorder() {}

    public static void setRectProvider(RectProvider provider) { rectProvider = provider; }

    /** Supplies the current in-game FPS so recording can downgrade its profile under load. */
    public static void setFpsProvider(java.util.function.IntSupplier provider) { fpsProvider = provider; }

    /** Loads persistent recording settings from config/kpeclient-record.properties. */
    public static void loadConfig(Path gameDir) {
        try {
            Path root = gameDir != null ? gameDir : Paths.get(".");
            videosDir = root.resolve("videos");
            Path cfg = root.resolve("config").resolve(CONFIG_FILE);
            Properties p = new Properties();
            if (Files.isRegularFile(cfg)) {
                InputStream in = Files.newInputStream(cfg);
                try { p.load(in); } finally { in.close(); }
            }
            fps = clampInt(parseInt(p.getProperty("fps"), 24), 5, 60);
            crf = clampInt(parseInt(p.getProperty("crf"), 24), 12, 35);
            maxWidth = clampInt(parseInt(p.getProperty("maxWidth"), 1280), 320, 3840);
            threads = clampInt(parseInt(p.getProperty("threads"), 2), 1, 8);
            adaptive = !"false".equalsIgnoreCase(p.getProperty("adaptive", "true").trim());
            maxMinutes = clampInt(parseInt(p.getProperty("maxMinutes"), 30), 1, 180);
            showIndicator = !"false".equalsIgnoreCase(p.getProperty("showIndicator", "true").trim());
            customFfmpeg = p.getProperty("ffmpegPath", "").trim();
            if (!Files.isRegularFile(cfg)) {
                Files.createDirectories(cfg.getParent());
                StringBuilder sb = new StringBuilder();
                sb.append("# KPE Client video recorder settings\n");
                sb.append("fps=").append(fps).append(" # capture framerate (lower = less CPU)\n");
                sb.append("crf=").append(crf).append(" # lower = better quality, larger file (ffmpeg MP4)\n");
                sb.append("maxWidth=").append(maxWidth).append(" # output width cap (16:9, downscaled by ffmpeg)\n");
                sb.append("threads=").append(threads).append(" # ffmpeg encoder threads (keep low so game keeps FPS)\n");
                sb.append("adaptive=").append(adaptive).append(" # downgrade fps/resolution automatically when game FPS drops\n");
                sb.append("maxMinutes=").append(maxMinutes).append("\n");
                sb.append("showIndicator=").append(showIndicator).append("\n");
                sb.append("ffmpegPath= # optional full path to ffmpeg.exe\n");
                Files.write(cfg, sb.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {
            if (videosDir == null) videosDir = Paths.get("videos");
        }
    }

    public static boolean isRecording() { return recording; }
    public static boolean showIndicator() { return showIndicator; }
    public static String getOutputPath() { return outputPath; }
    public static String getMode() { return mode; }
    public static String getLastMessage() { return lastMessage; }
    public static int getFps() { return fps; }
    public static String getActiveProfile() { return activeProfile; }
    public static Path getVideosDir() { return videosDir != null ? videosDir : Paths.get("videos"); }

    public static long getElapsedMillis() {
        return recording ? Math.max(0L, System.currentTimeMillis() - startedAt) : 0L;
    }

    public static String formatElapsed(long millis) {
        long sec = millis / 1000L;
        long h = sec / 3600L;
        long m = (sec % 3600L) / 60L;
        long s = sec % 60L;
        return h > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
                : String.format(Locale.ROOT, "%02d:%02d", m, s);
    }

    /** Start recording using the registered game window rect provider. */
    public static synchronized String start() {
        int[] r = rectProvider != null ? rectProvider.rect() : null;
        if (r == null || r.length < 4) return "Game window not available.";
        return start(r[0], r[1], r[2], r[3]);
    }

    /** Start recording a window rectangle. x/y/width/height are screen coordinates of the game client area. */
    public static synchronized String start(int x, int y, int width, int height) {
        if (recording) return "Already recording: " + outputPath;
        try {
            Path dir = getVideosDir();
            Files.createDirectories(dir);
            x = Math.max(0, x);
            y = Math.max(0, y);
            width = width - (width & 1);   // even dimensions required by yuv420p
            height = height - (height & 1);
            if (width < 160 || height < 120) {
                return "Game window too small to record (" + width + "x" + height + ").";
            }
            String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT).format(new Date());
            String ffmpeg = findFfmpeg();
            stopRequested = false;

            // Adaptive profile: if the game is already struggling, record fewer pixels/frames
            // and give Minecraft the CPU cores so recording does not make the game stutter.
            int gameFps = fpsProvider != null ? fpsProvider.getAsInt() : 60;
            int effFps = fps, effMaxWidth = maxWidth, effCrf = crf, effThreads = threads;
            if (adaptive && gameFps > 0) {
                if (gameFps < 25) {
                    effFps = Math.min(effFps, 15);
                    effMaxWidth = Math.min(effMaxWidth, 854);
                    effCrf = Math.max(effCrf, 28);
                    effThreads = 1;
                } else if (gameFps < 45) {
                    effFps = Math.min(effFps, 20);
                    effMaxWidth = Math.min(effMaxWidth, 1280);
                    effThreads = Math.min(effThreads, 2);
                }
            }
            int[] size = fitSize(width, height, effMaxWidth, 720);
            activeProfile = effFps + "fps " + size[0] + "x" + size[1];

            if (ffmpeg != null) {
                File out = dir.resolve("kpe-" + stamp + ".mp4").toFile();
                ProcessBuilder pb = buildFfmpegCommand(ffmpeg, x, y, width, height,
                        effFps, effCrf, effThreads, size[0], size[1], out);
                process = pb.start();
                final Process p = process;
                final OutputStream stdin = p.getOutputStream();
                Thread drainer = new Thread(new Runnable() {
                    public void run() {
                        try {
                            InputStream err = p.getErrorStream();
                            byte[] buf = new byte[4096];
                            int n;
                            while ((n = err.read(buf)) >= 0) { /* consume to avoid pipe deadlock */ }
                        } catch (Throwable ignored) {}
                    }
                }, "kpe-recorder-drain");
                drainer.setDaemon(true);
                drainer.start();
                outputPath = out.getAbsolutePath();
                mode = "MP4 (ffmpeg)";
                recording = true;
                startedAt = System.currentTimeMillis();
                lastMessage = "Recording MP4 (" + activeProfile + ") -> " + outputPath;
                return lastMessage;
            }

            // Pure-Java MJPEG AVI fallback (no ffmpeg required).
            File out = dir.resolve("kpe-" + stamp + ".avi").toFile();
            int aviFps = Math.min(effFps, 15);
            int[] scaled = fitSize(width, height, Math.min(effMaxWidth, 960), 540);
            activeProfile = aviFps + "fps " + scaled[0] + "x" + scaled[1];
            Rectangle rect = new Rectangle(x, y, scaled[0], scaled[1]);
            final Robot robot = new Robot();
            final AviWriter writer = new AviWriter(out, scaled[0], scaled[1], aviFps);
            aviWriter = writer;
            final Rectangle captureRect = rect;
            final int targetFps = aviFps;
            captureThread = new Thread(new Runnable() {
                public void run() {
                    long period = 1_000_000_000L / targetFps;
                    long next = System.nanoTime();
                    try {
                        while (!stopRequested) {
                            long now = System.nanoTime();
                            if (now < next) {
                                Thread.sleep(Math.max(1L, (next - now) / 1_000_000L));
                                continue;
                            }
                            BufferedImage frame = robot.createScreenCapture(captureRect);
                            writer.addFrame(frame);
                            next += period;
                            if (next < System.nanoTime() - period * 2L) next = System.nanoTime();
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        try { writer.finish(); } catch (Throwable ignored) {}
                    }
                }
            }, "kpe-recorder-avi");
            captureThread.setDaemon(true);
            captureThread.start();
            outputPath = out.getAbsolutePath();
            mode = "AVI (MJPEG, no ffmpeg)";
            recording = true;
            startedAt = System.currentTimeMillis();
            lastMessage = "Recording AVI (" + activeProfile + ") -> " + outputPath;
            return lastMessage;
        } catch (Throwable t) {
            recording = false;
            lastMessage = "Recording failed: " + t;
            cleanupQuietly();
            return lastMessage;
        }
    }

    /** Gracefully finalizes the video file so it is playable. */
    public static synchronized String stop() {
        if (!recording) return "Not recording.";
        String path = outputPath;
        stopRequested = true;
        try {
            if (process != null) {
                try {
                    OutputStream stdin = process.getOutputStream();
                    stdin.write('q');
                    stdin.flush();
                    stdin.close();
                } catch (Throwable ignored) {}
                try {
                    if (!process.waitFor(6, java.util.concurrent.TimeUnit.SECONDS)) {
                        process.destroy();
                        process.waitFor(2, java.util.concurrent.TimeUnit.SECONDS);
                    }
                } catch (Throwable ignored) {}
            }
            if (captureThread != null) {
                try { captureThread.join(6000L); } catch (Throwable ignored) {}
            }
            if (aviWriter != null) {
                try { aviWriter.finish(); } catch (Throwable ignored) {}
            }
        } finally {
            boolean ok = new File(path).isFile() && new File(path).length() > 1024L;
            long size = new File(path).isFile() ? new File(path).length() : 0L;
            recording = false;
            startedAt = 0L;
            mode = "";
            activeProfile = "";
            cleanupQuietly();
            lastMessage = ok ? ("Saved " + formatSize(size) + " -> " + path) : ("Recording ended but file is empty: " + path);
        }
        return lastMessage;
    }

    public static synchronized String toggle() {
        return recording ? stop() : start();
    }

    public static synchronized String toggle(int x, int y, int width, int height) {
        return recording ? stop() : start(x, y, width, height);
    }

    /** Called once per client tick: enforces the max-duration safety cap. */
    public static void tick() {
        if (recording && maxMinutes > 0 && getElapsedMillis() >= maxMinutes * 60_000L) {
            stop();
        }
    }

    /** Handles /kpe-record commands. Returns true when the message was consumed client-side. */
    public static boolean handleCommand(String message) {
        if (message == null) return false;
        String trimmed = message.trim();
        if (!trimmed.toLowerCase(Locale.ROOT).startsWith("/kpe-record")) return false;
        String[] parts = trimmed.split("\\s+");
        String cmd = parts.length > 1 ? parts[1].toLowerCase(Locale.ROOT) : "help";
        if ("start".equals(cmd)) {
            if (parts.length > 2) {
                try { fps = clampInt(Integer.parseInt(parts[2]), 5, 60); } catch (Throwable ignored) {}
            }
            lastMessage = start();
            return true;
        }
        if ("stop".equals(cmd)) {
            lastMessage = stop();
            return true;
        }
        if ("status".equals(cmd)) {
            lastMessage = recording
                    ? ("Recording " + formatElapsed(getElapsedMillis()) + " [" + mode + " " + activeProfile + "] -> " + outputPath)
                    : ("Not recording. F9 or /kpe-record start | fps=" + fps + " maxWidth=" + maxWidth
                        + " adaptive=" + adaptive + " | folder=" + getVideosDir());
            return true;
        }
        if ("help".equals(cmd) || "?".equals(cmd)) {
            lastMessage = "KPE Recorder: F9 toggle | /kpe-record start [fps] | stop | status | folder | help";
            return true;
        }
        if ("folder".equals(cmd)) {
            try {
                Path dir = getVideosDir();
                Files.createDirectories(dir);
                java.awt.Desktop.getDesktop().open(dir.toFile());
                lastMessage = "Opened " + dir;
            } catch (Throwable t) {
                lastMessage = "Videos folder: " + getVideosDir();
            }
            return true;
        }
        lastMessage = "Unknown /kpe-record option '" + cmd + "'. Use help.";
        return true;
    }

    public static void shutdownHook() {
        if (recording) stop();
    }

    // ---------------------------------------------------------------------------------------------
    // ffmpeg discovery and command construction (package-visible for tests)
    // ---------------------------------------------------------------------------------------------

    static String findFfmpeg() {
        if (customFfmpeg != null && !customFfmpeg.isEmpty()) {
            File f = new File(customFfmpeg);
            if (f.isFile()) return f.getAbsolutePath();
        }
        List<String> candidates = new ArrayList<String>();
        String appData = System.getenv("APPDATA");
        if (appData != null) candidates.add(appData + "\\.kpelauncher\\tools\\ffmpeg.exe");
        String localAppData = System.getenv("LOCALAPPDATA");
        if (localAppData != null) {
            candidates.add(localAppData + "\\Microsoft\\WinGet\\Links\\ffmpeg.exe");
            candidates.add(localAppData + "\\Programs\\FFmpeg\\bin\\ffmpeg.exe");
        }
        candidates.add("C:\\ffmpeg\\bin\\ffmpeg.exe");
        candidates.add("C:\\Program Files\\ffmpeg\\bin\\ffmpeg.exe");
        if (videosDir != null) {
            candidates.add(videosDir.toAbsolutePath().toString() + "\\..\\.kpelauncher\\tools\\ffmpeg.exe");
        }
        for (String c : candidates) {
            if (c != null && new File(c).isFile()) return c;
        }
        String path = System.getenv("PATH");
        if (path != null) {
            for (String dir : path.split(File.pathSeparator)) {
                File f = new File(dir, "ffmpeg.exe");
                if (f.isFile()) return f.getAbsolutePath();
                File f2 = new File(dir, "ffmpeg");
                if (f2.isFile()) return f2.getAbsolutePath();
            }
        }
        return null;
    }

    static ProcessBuilder buildFfmpegCommand(String ffmpeg, int x, int y, int width, int height,
                                             int fps, int crf, int threads, int outW, int outH, File out) {
        List<String> cmd = new ArrayList<String>();
        cmd.add(ffmpeg);
        cmd.add("-y");
        cmd.add("-hide_banner");
        cmd.add("-loglevel");
        cmd.add("error");
        cmd.add("-f");
        cmd.add("gdigrab");
        cmd.add("-framerate");
        cmd.add(String.valueOf(fps));
        cmd.add("-draw_mouse");
        cmd.add("0");
        cmd.add("-offset_x");
        cmd.add(String.valueOf(x));
        cmd.add("-offset_y");
        cmd.add(String.valueOf(y));
        cmd.add("-video_size");
        cmd.add(width + "x" + height);
        cmd.add("-i");
        cmd.add("desktop");
        if (outW != width || outH != height) {
            cmd.add("-vf");
            cmd.add("scale=" + outW + ":" + outH + ":flags=bilinear");
        }
        cmd.add("-c:v");
        cmd.add("libx264");
        cmd.add("-preset");
        cmd.add("ultrafast");
        cmd.add("-threads");
        cmd.add(String.valueOf(threads));
        cmd.add("-crf");
        cmd.add(String.valueOf(crf));
        cmd.add("-pix_fmt");
        cmd.add("yuv420p");
        cmd.add("-movflags");
        cmd.add("+faststart");
        cmd.add(out.getAbsolutePath());
        return new ProcessBuilder(cmd);
    }

    // ---------------------------------------------------------------------------------------------
    // Pure-Java MJPEG AVI writer (fallback when ffmpeg is not installed)
    // ---------------------------------------------------------------------------------------------

    private static final class AviWriter {
        private final RandomAccessFile raf;
        private final int width, height, fps;
        private int frames = 0;
        private long riffSizePos, avihFramesPos, strhLengthPos, moviSizePos, moviDataStart;
        private final ByteArrayOutputStream index = new ByteArrayOutputStream();
        private final ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
        private final ImageWriter jpegWriter;
        private final ImageWriteParam jpegParam;
        private boolean finished = false;

        AviWriter(File file, int width, int height, int fps) throws IOException {
            this.width = width;
            this.height = height;
            this.fps = fps;
            this.raf = new RandomAccessFile(file, "rw");
            jpegWriter = ImageIO.getImageWritersByFormatName("jpeg").next();
            jpegParam = jpegWriter.getDefaultWriteParam();
            jpegParam.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            jpegParam.setCompressionQuality(0.82f);
            writeHeader();
        }

        private void writeFourCC(String s) throws IOException { raf.write(s.getBytes(StandardCharsets.US_ASCII)); }
        private void writeU32(long v) throws IOException {
            raf.write((int) (v & 0xFF));
            raf.write((int) ((v >>> 8) & 0xFF));
            raf.write((int) ((v >>> 16) & 0xFF));
            raf.write((int) ((v >>> 24) & 0xFF));
        }

        private void writeHeader() throws IOException {
            raf.setLength(0);
            writeFourCC("RIFF");
            riffSizePos = raf.getFilePointer();
            writeU32(0);
            writeFourCC("AVI ");

            writeFourCC("LIST");
            writeU32(4 + 8 + 56 + 8 + 4 + 56 + 40); // 'hdrl' + avih + LIST strl + strh + strf
            writeFourCC("hdrl");

            writeFourCC("avih");
            writeU32(56);
            writeU32(1_000_000L / fps);              // dwMicroSecPerFrame
            writeU32((long) width * height * 3 * fps / 2);
            writeU32(0);                             // dwPaddingGranularity
            writeU32(0x10);                          // AVIF_HASINDEX
            avihFramesPos = raf.getFilePointer();
            writeU32(0);                             // dwTotalFrames (patched)
            writeU32(0);                             // dwInitialFrames
            writeU32(1);                             // dwStreams
            writeU32((long) width * height * 3);     // dwSuggestedBufferSize
            writeU32(width);
            writeU32(height);
            for (int i = 0; i < 4; i++) writeU32(0); // dwReserved

            writeFourCC("LIST");
            writeU32(4 + 4 + 56 + 8 + 40);           // 'strl' + strh + strf
            writeFourCC("strl");

            writeFourCC("strh");
            writeU32(56);
            writeFourCC("vids");
            writeFourCC("MJPG");
            writeU32(0);                             // dwFlags
            raf.writeShort(0);                       // wPriority
            raf.writeShort(0);                       // wLanguage
            writeU32(0);                             // dwInitialFrames
            writeU32(1);                             // dwScale
            writeU32(fps);                           // dwRate
            writeU32(0);                             // dwStart
            strhLengthPos = raf.getFilePointer();
            writeU32(0);                             // dwLength (patched)
            writeU32(0);                             // dwSuggestedBufferSize
            writeU32(0xFFFFFFFFL);                   // dwQuality
            writeU32(0);                             // dwSampleSize
            raf.writeShort(0); raf.writeShort(0); raf.writeShort(width); raf.writeShort(height);

            writeFourCC("strf");
            writeU32(40);
            writeU32(40);                            // biSize
            writeU32(width);
            writeU32(height);
            raf.writeShort(1);                       // biPlanes
            raf.writeShort(24);                      // biBitCount
            writeFourCC("MJPG");                     // biCompression
            writeU32((long) width * height * 3);     // biSizeImage
            writeU32(0); writeU32(0); writeU32(0); writeU32(0);

            writeFourCC("LIST");
            moviSizePos = raf.getFilePointer();
            writeU32(0);                             // movi LIST size (patched)
            writeFourCC("movi");
            moviDataStart = raf.getFilePointer();
        }

        synchronized void addFrame(BufferedImage img) throws IOException {
            if (finished) return;
            BufferedImage frame = img;
            if (img.getWidth() != width || img.getHeight() != height) {
                frame = new BufferedImage(width, height, BufferedImage.TYPE_3BYTE_BGR);
                Graphics2D g = frame.createGraphics();
                try { g.drawImage(img, 0, 0, width, height, null); } finally { g.dispose(); }
            }
            jpeg.reset();
            ImageOutputStream ios = ImageIO.createImageOutputStream(jpeg);
            try {
                jpegWriter.setOutput(ios);
                jpegWriter.write(null, new javax.imageio.IIOImage(frame, null, null), jpegParam);
            } finally {
                ios.close();
            }
            byte[] data = jpeg.toByteArray();
            int offset = (int) (raf.getFilePointer() - moviDataStart);
            writeFourCC("00dc");
            writeU32(data.length);
            raf.write(data);
            if ((data.length & 1) != 0) raf.write(0);
            index.write("00dc".getBytes(StandardCharsets.US_ASCII));
            writeIdxU32(index, 0x10);                // AVIIF_KEYFRAME
            writeIdxU32(index, offset);
            writeIdxU32(index, data.length);
            frames++;
        }

        private static void writeIdxU32(ByteArrayOutputStream out, long v) {
            out.write((int) (v & 0xFF));
            out.write((int) ((v >>> 8) & 0xFF));
            out.write((int) ((v >>> 16) & 0xFF));
            out.write((int) ((v >>> 24) & 0xFF));
        }

        synchronized void finish() throws IOException {
            if (finished) return;
            finished = true;
            long moviEnd = raf.getFilePointer();
            try { jpegWriter.dispose(); } catch (Throwable ignored) {}
            writeFourCC("idx1");
            writeU32(index.size());
            raf.write(index.toByteArray());
            long end = raf.getFilePointer();

            raf.seek(riffSizePos);
            writeU32(end - 8);
            raf.seek(avihFramesPos);
            writeU32(frames);
            raf.seek(strhLengthPos);
            writeU32(frames);
            raf.seek(moviSizePos);
            writeU32(moviEnd - (moviSizePos + 4));
            raf.close();
        }
    }

    private static void cleanupQuietly() {
        try { if (process != null) { process.destroy(); process = null; } } catch (Throwable ignored) {}
        try { if (aviWriter != null) { aviWriter.finish(); aviWriter = null; } } catch (Throwable ignored) {}
        captureThread = null;
    }

    private static int[] fitSize(int w, int h, int maxW, int maxH) {
        double s = Math.min(1.0, Math.min((double) maxW / w, (double) maxH / h));
        int nw = Math.max(2, ((int) Math.floor(w * s)) & ~1);
        int nh = Math.max(2, ((int) Math.floor(h * s)) & ~1);
        return new int[] { nw, nh };
    }

    private static int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Throwable t) { return def; }
    }

    private static int clampInt(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    private static String formatSize(long bytes) {
        if (bytes >= 1024L * 1024L) return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
        return String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0);
    }
}
