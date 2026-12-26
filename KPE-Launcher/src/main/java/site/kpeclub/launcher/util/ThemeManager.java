package site.kpeclub.launcher.util;

import javafx.application.Platform;
import javafx.scene.Scene;
import site.kpeclub.launcher.model.LauncherSettings;

import java.util.concurrent.TimeUnit;

/**
 * Applies the Dark or Light stylesheet to a Scene based on the person's theme preference.
 * Applies the theme stylesheet immediately (< 1ms) so the window shell renders first,
 * and resolves "System" registry checks asynchronously in the background without blocking startup.
 */
public class ThemeManager {

    private static final String DARK_CSS = "/css/style-dark.css";
    private static final String LIGHT_CSS = "/css/style-light.css";
    private static final String BASE_CSS = "/css/style-base.css";
    private static volatile Boolean cachedSystemDark = null;

    /** Applies the stylesheet immediately so the themed shell renders before background items load. */
    public static void apply(Scene scene) {
        LauncherSettings settings = LauncherConfig.loadSettings();
        String pref = settings.getTheme();
        if ("Light".equalsIgnoreCase(pref)) {
            applyResolved(scene, false);
            return;
        }
        if ("Dark".equalsIgnoreCase(pref)) {
            applyResolved(scene, true);
            return;
        }
        // "System": apply cached or default Dark immediately (0ms block), then verify registry asynchronously
        boolean initialDark = cachedSystemDark != null ? cachedSystemDark : true;
        applyResolved(scene, initialDark);
        if (cachedSystemDark == null) {
            Thread t = new Thread(() -> {
                boolean detectedDark = isWindowsSystemThemeDark();
                cachedSystemDark = detectedDark;
                if (detectedDark != initialDark) {
                    Platform.runLater(() -> {
                        if ("System".equalsIgnoreCase(LauncherConfig.loadSettings().getTheme())) {
                            applyResolved(scene, detectedDark);
                        }
                    });
                }
            }, "kpe-theme-detect");
            t.setDaemon(true);
            t.start();
        }
    }

    /** Re-applies after a theme change, replacing whichever stylesheet was there before. */
    public static void reapply(Scene scene, String newPreference) {
        LauncherSettings settings = LauncherConfig.loadSettings();
        settings.setTheme(newPreference);
        LauncherConfig.saveSettings(settings);
        if ("Light".equalsIgnoreCase(newPreference)) {
            applyResolved(scene, false);
        } else if ("Dark".equalsIgnoreCase(newPreference)) {
            applyResolved(scene, true);
        } else {
            if (cachedSystemDark != null) {
                applyResolved(scene, cachedSystemDark);
            } else {
                Thread t = new Thread(() -> {
                    boolean detectedDark = isWindowsSystemThemeDark();
                    cachedSystemDark = detectedDark;
                    Platform.runLater(() -> applyResolved(scene, detectedDark));
                }, "kpe-theme-reapply");
                t.setDaemon(true);
                t.start();
            }
        }
    }

    private static void applyResolved(Scene scene, boolean dark) {
        scene.getStylesheets().removeIf(s -> s.contains("style-dark.css") || s.contains("style-light.css")
                || s.contains("style-base.css"));
        var palette = ThemeManager.class.getResource(dark ? DARK_CSS : LIGHT_CSS);
        var base = ThemeManager.class.getResource(BASE_CSS);
        if (palette != null) scene.getStylesheets().add(palette.toExternalForm());
        if (base != null) scene.getStylesheets().add(base.toExternalForm());
    }

    private static boolean isWindowsSystemThemeDark() {
        try {
            Process process = new ProcessBuilder(
                    Safe.systemExe("reg.exe"), "query",
                    "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                    "/v", "AppsUseLightTheme"
            ).redirectErrorStream(true).start();

            String output;
            try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(process.getInputStream()))) {
                output = reader.lines().reduce("", (a, b) -> a + "\n" + b);
            }
            if (!process.waitFor(2, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return true;
            }
            if (output.contains("0x0")) return true;
            if (output.contains("0x1")) return false;
        } catch (Exception ignored) {}
        return true;
    }
}
