package site.kpeclub.launcher.util;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Decodes WebP images for JavaFX 21, which has no built-in WebP reader.
 * Modrinth serves most mod and resource-pack icons as WebP, so without this the
 * installer cards only show placeholder letters.
 *
 * Uses the Apache-2.0 licensed {@code webp-imageio} library (bundled under
 * {@code /lib/webp-imageio-0.1.6.jar}, including native libwebp DLLs for Windows).
 * The jar is extracted once into the launcher cache and its ImageIO SPI is registered
 * through a temporary context class loader, so it works in both Maven and jlink images
 * without adding an automatic module to the module path.
 */
public final class WebpSupport {

    private static final String RESOURCE = "/lib/webp-imageio-0.1.6.jar";
    private static final String JAR_NAME = "webp-imageio-0.1.6.jar";

    private static URLClassLoader loader;
    private static boolean initialized;

    private WebpSupport() {}

    public static boolean isWebp(byte[] bytes) {
        return bytes != null && bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
    }

    public static boolean isGif(byte[] bytes) {
        return bytes != null && bytes.length >= 6
                && bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F'
                && bytes[3] == '8' && (bytes[4] == '7' || bytes[4] == '9') && bytes[5] == 'a';
    }

    /** True when the native WebP decoder jar is embedded in this build. */
    public static boolean isBundled() {
        try (InputStream in = WebpSupport.class.getResourceAsStream(RESOURCE)) {
            return in != null;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Converts a WebP or animated GIF byte array into static PNG bytes, or returns
     * {@code null} if decoding fails. JavaFX cannot read WebP and animated GIFs require
     * an initialized JavaFX toolkit; PNG is always safe on any thread.
     */
    public static byte[] convertToPng(byte[] bytes) {
        if (!isWebp(bytes) && !isGif(bytes)) return null;
        if (isWebp(bytes) && !ensureInitialized()) return null;
        try {
            BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(bytes));
            if (decoded == null) return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (!ImageIO.write(decoded, "png", out)) return null;
            return out.toByteArray();
        } catch (Throwable e) {
            if (!decodeWarned) {
                decodeWarned = true;
                System.err.println("[WebP] Icon decode failed: " + e);
            }
            return null;
        }
    }

    private static volatile boolean decodeWarned;

    private static synchronized boolean ensureInitialized() {
        if (initialized) return loader != null;
        initialized = true;
        try {
            Path jar = LauncherConfig.ROOT_DIR.resolve("cache").resolve(JAR_NAME);
            if (!Files.isRegularFile(jar) || Files.size(jar) < 100_000) {
                try (InputStream in = WebpSupport.class.getResourceAsStream(RESOURCE)) {
                    if (in == null) return false;
                    Files.createDirectories(jar.getParent());
                    Path tmp = jar.resolveSibling(JAR_NAME + ".tmp");
                    Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
                    Files.move(tmp, jar, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            URLClassLoader cl = new URLClassLoader(
                    new URL[]{jar.toUri().toURL()}, ClassLoader.getPlatformClassLoader());
            ClassLoader previous = Thread.currentThread().getContextClassLoader();
            try {
                Thread.currentThread().setContextClassLoader(cl);
                ImageIO.scanForPlugins();
            } finally {
                Thread.currentThread().setContextClassLoader(previous);
            }
            loader = cl;
            return true;
        } catch (Exception e) {
            System.err.println("[WebP] Could not initialize icon decoder: " + e.getMessage());
            return false;
        }
    }
}
