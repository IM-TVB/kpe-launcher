package site.kpeclub.launcher.util;

import javafx.application.Platform;
import javafx.scene.Scene;
import site.kpeclub.launcher.model.LauncherSettings;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Applies the Dark or Light stylesheet to a Scene based on the person's theme preference.
 * Dark is the default so the launcher looks consistent on every PC; "System" follows
 * Windows AppsUseLightTheme only when explicitly selected.
 * Applies the theme stylesheet immediately (< 1ms) so the window shell renders first,
 * and resolves "System" registry checks asynchronously without blocking startup.
 */
public class ThemeManager {

    private static final String DARK_CSS = "/css/style-dark.css";
    private static final String LIGHT_CSS = "/css/style-light.css";
    private static final String BASE_CSS = "/css/style-base.css";
    private static final String MIGRATION_MARKER = ".theme-default-dark.done";

    /** Matches only the exact AppsUseLightTheme REG_DWORD value line, never other hex in the output. */
    private static final Pattern APPS_USE_LIGHT = Pattern.compile(
            "(?im)^\\s*AppsUseLightTheme\\s+REG_DWORD\\s+0x([0-9a-fA-F]+)\\s*$");

    /** Inline dark palette used only if the dark CSS resource is missing (avoids JavaFX light default). */
    private static final String DARK_FALLBACK_STYLE =
            "-kpe-bg: #0d0d10; -kpe-sidebar: #10121a; -kpe-surface: #151823; -kpe-surface-2: #1b2030; "
            + "-kpe-surface-hover: #212740; -kpe-border: #232a3d; -kpe-text: #e8ecf5; "
            + "-kpe-text-dim: #98a1b8; -kpe-text-faint: #5d667d; -kpe-accent: #3b82f6; "
            + "-kpe-accent-2: #14b8a6; -kpe-accent-soft: rgba(59, 130, 246, 0.16); "
            + "-kpe-accent-text: #7db4ff; -kpe-danger: #f87171; -kpe-console-bg: #0a0b0f; "
            + "-kpe-console-text: #5eead4; -kpe-hero-1: #12224a; -kpe-hero-2: #0b1a2e; "
            + "-kpe-hero-3: #08100f; -kpe-overlay: rgba(5, 8, 16, 0.35); "
            + "-kpe-installed-bg: rgba(16, 185, 129, 0.16); "
            + "-kpe-installed-hover: rgba(16, 185, 129, 0.26); "
            + "-kpe-installed-selected: rgba(16, 185, 129, 0.34); "
            + "-kpe-installed-border: #10b981; -kpe-installed-text: #a7f3d0; "
            + "-kpe-uninstalled-bg: #151823;";

    private static volatile Boolean cachedSystemDark = null;

    /** Applies the stylesheet immediately so the themed shell renders before background items load. */
    public static void apply(Scene scene) {
        LauncherSettings settings = LauncherConfig.loadSettings();
        migrateLegacySystemDefault(settings);
        String pref = normalizePreference(settings.getTheme());
        if ("Light".equals(pref)) {
            applyResolved(scene, false);
            return;
        }
        if ("Dark".equals(pref)) {
            applyResolved(scene, true);
            return;
        }
        // "System": apply cached or default Dark immediately (0ms block), then verify registry asynchronously
        boolean initialDark = cachedSystemDark != null ? cachedSystemDark : true;
        applyResolved(scene, initialDark);
        resolveSystemDarkAsync(scene, initialDark);
    }

    /** Re-applies after a theme change, replacing whichever stylesheet was there before. */
    public static void reapply(Scene scene, String newPreference) {
        String pref = normalizePreference(newPreference);
        LauncherSettings settings = LauncherConfig.loadSettings();
        settings.setTheme(pref);
        LauncherConfig.saveSettings(settings);
        if ("Light".equals(pref)) {
            applyResolved(scene, false);
        } else if ("Dark".equals(pref)) {
            applyResolved(scene, true);
        } else {
            boolean initialDark = cachedSystemDark != null ? cachedSystemDark : true;
            applyResolved(scene, initialDark);
            resolveSystemDarkAsync(scene, initialDark);
        }
    }

    private static String normalizePreference(String pref) {
        if ("Light".equalsIgnoreCase(pref)) return "Light";
        if ("System".equalsIgnoreCase(pref)) return "System";
        return "Dark";
    }

    /**
     * One-time migration: older versions defaulted to "System", which made the launcher
     * render in Light mode on PCs with Windows Light mode. Keep Dark as the consistent
     * default unless the user explicitly chooses Light or System afterwards.
     */
    private static void migrateLegacySystemDefault(LauncherSettings settings) {
        try {
            Path marker = LauncherConfig.ROOT_DIR.resolve(MIGRATION_MARKER);
            if (Files.exists(marker)) return;
            if ("System".equalsIgnoreCase(settings.getTheme())) {
                settings.setTheme("Dark");
                LauncherConfig.saveSettings(settings);
            }
            Files.writeString(marker, "1");
        } catch (Exception ignored) {}
    }

    private static void resolveSystemDarkAsync(Scene scene, boolean initialDark) {
        if (cachedSystemDark != null) return;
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

    private static void applyResolved(Scene scene, boolean dark) {
        scene.getStylesheets().removeIf(s -> s.contains("style-dark.css") || s.contains("style-light.css")
                || s.contains("style-base.css"));
        var palette = ThemeManager.class.getResource(dark ? DARK_CSS : LIGHT_CSS);
        var base = ThemeManager.class.getResource(BASE_CSS);
        if (palette != null) scene.getStylesheets().add(palette.toExternalForm());
        if (base != null) scene.getStylesheets().add(base.toExternalForm());
        if (dark && palette == null && scene.getRoot() != null) {
            scene.getRoot().setStyle(DARK_FALLBACK_STYLE);
        }
    }

    /**
     * Returns true only when the registry explicitly reports AppsUseLightTheme = 0.
     * Anything ambiguous (missing value, blocked reg.exe, localization, timeout) defaults to Dark.
     */
    private static boolean isWindowsSystemThemeDark() {
        try {
            Process process = new ProcessBuilder(
                    Safe.systemExe("reg.exe"), "query",
                    "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                    "/v", "AppsUseLightTheme"
            ).redirectErrorStream(true).start();

            String output;
            try (var reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                output = reader.lines().reduce("", (a, b) -> a + "\n" + b);
            }
            if (!process.waitFor(2, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return true;
            }
            Matcher m = APPS_USE_LIGHT.matcher(output);
            if (m.find()) {
                return Long.parseLong(m.group(1), 16) == 0L;
            }
        } catch (Exception ignored) {}
        return true;
    }
}
