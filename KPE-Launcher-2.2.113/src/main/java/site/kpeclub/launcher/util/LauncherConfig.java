package site.kpeclub.launcher.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import site.kpeclub.launcher.model.LauncherSettings;
import site.kpeclub.launcher.model.ModpackInfo;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Handles the launcher's on-disk folder, settings, and imported modpacks list.
 * Uses atomic temp-file writes (.tmp -> target) so interrupted writes never corrupt settings.json.
 */
public class LauncherConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path resolveAppDataRoot() {
        String appData = System.getenv("APPDATA");
        if (appData != null && !appData.isBlank()) {
            return Paths.get(appData);
        }
        return Paths.get(System.getProperty("user.home", "."));
    }

    // %APPDATA%/.kpelauncher for launcher-specific settings (resolution, wallpaper, etc.)
    public static final Path ROOT_DIR = resolveAppDataRoot().resolve(".kpelauncher");
    public static final Path WALLPAPER_DIR = ROOT_DIR.resolve("wallpaper");
    public static final Path INSTANCES_DIR = ROOT_DIR.resolve("instances");

    // %APPDATA%/.minecraft — the SAME folder the official Minecraft Launcher uses.
    public static final Path GAME_DIR = resolveAppDataRoot().resolve(".minecraft");
    public static final Path VERSIONS_DIR = GAME_DIR.resolve("versions");
    public static final Path LIBRARIES_DIR = GAME_DIR.resolve("libraries");
    public static final Path ASSETS_DIR = GAME_DIR.resolve("assets");
    public static final Path NATIVES_DIR = GAME_DIR.resolve("natives");

    private static final Path SETTINGS_FILE = ROOT_DIR.resolve("settings.json");
    private static final Path MODPACKS_FILE = ROOT_DIR.resolve("modpacks.json");
    private static final Path KPE_CLIENT_INSTALLS_FILE = ROOT_DIR.resolve("kpeclient-installations.json");
    private static volatile boolean dirsEnsured = false;
    private static LauncherSettings cachedSettings = null;
    private static long cachedSettingsMtime = -1L;

    public static synchronized List<ModpackInfo> loadModpacks() {
        try {
            ensureDirs();
            if (!Files.exists(MODPACKS_FILE)) return new ArrayList<>();
            String json = Files.readString(MODPACKS_FILE, StandardCharsets.UTF_8);
            Type listType = new TypeToken<ArrayList<ModpackInfo>>() {}.getType();
            List<ModpackInfo> result = GSON.fromJson(json, listType);
            return result != null ? result : new ArrayList<>();
        } catch (Exception e) {
            // Keep the unreadable file: the next save would otherwise overwrite it.
            try {
                if (Files.exists(MODPACKS_FILE)) {
                    Files.move(MODPACKS_FILE, MODPACKS_FILE.resolveSibling(
                            MODPACKS_FILE.getFileName() + ".bad-" + System.currentTimeMillis()));
                }
            } catch (IOException ignored) {
            }
            return new ArrayList<>();
        }
    }

    public static synchronized void saveModpacks(List<ModpackInfo> modpacks) {
        try {
            ensureDirs();
            writeAtomically(MODPACKS_FILE, GSON.toJson(modpacks));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static synchronized Set<String> loadKpeClientInstalledVersions() {
        try {
            ensureDirs();
            if (!Files.exists(KPE_CLIENT_INSTALLS_FILE)) return new LinkedHashSet<>();
            String json = Files.readString(KPE_CLIENT_INSTALLS_FILE, StandardCharsets.UTF_8);
            Type listType = new TypeToken<ArrayList<String>>() {}.getType();
            List<String> list = GSON.fromJson(json, listType);
            return list != null ? new LinkedHashSet<>(list) : new LinkedHashSet<>();
        } catch (Exception e) {
            return new LinkedHashSet<>();
        }
    }

    public static synchronized void markKpeClientInstalled(String mcVersion) {
        if (mcVersion == null || mcVersion.isBlank()) return;
        try {
            ensureDirs();
            Set<String> versions = loadKpeClientInstalledVersions();
            if (versions.add(mcVersion.trim())) {
                writeAtomically(KPE_CLIENT_INSTALLS_FILE, GSON.toJson(new ArrayList<>(versions)));
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static synchronized void unmarkKpeClientInstalled(String mcVersion) {
        if (mcVersion == null || mcVersion.isBlank()) return;
        try {
            ensureDirs();
            Set<String> versions = loadKpeClientInstalledVersions();
            if (versions.remove(mcVersion.trim())) {
                writeAtomically(KPE_CLIENT_INSTALLS_FILE, GSON.toJson(new ArrayList<>(versions)));
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static LauncherSettings copyOf(LauncherSettings src) {
        if (src == null) return new LauncherSettings();
        LauncherSettings copy = GSON.fromJson(GSON.toJson(src), LauncherSettings.class);
        return copy != null ? copy : new LauncherSettings();
    }

    public static synchronized LauncherSettings loadSettings() {
        try {
            ensureDirs();
            if (Files.exists(SETTINGS_FILE)) {
                long mtime = Files.getLastModifiedTime(SETTINGS_FILE).toMillis();
                if (cachedSettings != null && mtime == cachedSettingsMtime) {
                    return copyOf(cachedSettings);
                }
                try {
                    String json = Files.readString(SETTINGS_FILE, StandardCharsets.UTF_8);
                    LauncherSettings settings = GSON.fromJson(json, LauncherSettings.class);
                    if (settings != null) {
                        cachedSettings = copyOf(settings);
                        cachedSettingsMtime = mtime;
                        return copyOf(settings);
                    }
                } catch (Exception parseErr) {
                    // B5: Back up broken settings.json as .bad before falling back to .tmp
                    try {
                        Path bad = SETTINGS_FILE.resolveSibling("settings.json.bad");
                        Files.copy(SETTINGS_FILE, bad, StandardCopyOption.REPLACE_EXISTING);
                    } catch (IOException ignored) {}
                }
            }
            Path tmp = SETTINGS_FILE.resolveSibling(SETTINGS_FILE.getFileName().toString() + ".tmp");
            if (Files.exists(tmp)) {
                try {
                    String json = Files.readString(tmp, StandardCharsets.UTF_8);
                    LauncherSettings settings = GSON.fromJson(json, LauncherSettings.class);
                    if (settings != null) {
                        cachedSettings = settings;
                        cachedSettingsMtime = -1L;
                        return copyOf(settings);
                    }
                } catch (Exception ignored) {}
            }
            cachedSettings = new LauncherSettings();
            cachedSettingsMtime = -1L;
            return copyOf(cachedSettings);
        } catch (Exception e) {
            return new LauncherSettings();
        }
    }

    public static synchronized void saveSettings(LauncherSettings settings) {
        try {
            ensureDirs();
            writeAtomically(SETTINGS_FILE, GSON.toJson(settings));
            cachedSettings = copyOf(settings);
            cachedSettingsMtime = Files.exists(SETTINGS_FILE)
                    ? Files.getLastModifiedTime(SETTINGS_FILE).toMillis() : -1L;
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static void writeAtomically(Path target, String content) throws IOException {
        Path tmp = target.resolveSibling(target.getFileName().toString() + ".tmp");
        Files.writeString(tmp, content, StandardCharsets.UTF_8);
        try {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public static void ensureDirs() throws IOException {
        if (dirsEnsured) return;
        Files.createDirectories(ROOT_DIR);
        Files.createDirectories(GAME_DIR);
        Files.createDirectories(VERSIONS_DIR);
        Files.createDirectories(LIBRARIES_DIR);
        Files.createDirectories(ASSETS_DIR);
        Files.createDirectories(NATIVES_DIR);
        dirsEnsured = true;
    }
}
