package site.kpeclub.launcher.download;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import site.kpeclub.launcher.util.ContentScanner;
import site.kpeclub.launcher.util.LauncherConfig;
import site.kpeclub.launcher.util.Safe;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * One-click resource pack install from Modrinth or local .zip import into .minecraft/resourcepacks.
 * Tracks installed packs in .kpe-resourcepacks.json and .kpe-resourcepacks-meta.json so the UI
 * can show "Installed" and offer "Remove".
 */
public class ResourcePackInstaller {

    private static Path registryFile() {
        return LauncherConfig.GAME_DIR.resolve(".kpe-resourcepacks.json");
    }

    private static Path metaFile() {
        return LauncherConfig.GAME_DIR.resolve(".kpe-resourcepacks-meta.json");
    }

    private static Path resourcePacksDir() {
        return ContentScanner.resourcePacksDir();
    }

    private static final java.util.Map<Path, JsonObject> JSON_CACHE = new java.util.HashMap<>();
    private static final java.util.Map<Path, Long> JSON_MTIME = new java.util.HashMap<>();

    private static synchronized JsonObject loadJson(Path file) {
        try {
            if (Files.exists(file)) {
                long mtime = Files.getLastModifiedTime(file).toMillis();
                JsonObject cached = JSON_CACHE.get(file);
                Long cachedMtime = JSON_MTIME.get(file);
                if (cached != null && cachedMtime != null && cachedMtime == mtime) {
                    return cached;
                }
                JsonObject parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
                JSON_CACHE.put(file, parsed);
                JSON_MTIME.put(file, mtime);
                return parsed;
            }
        } catch (Exception ignored) {
            // broken file: start fresh
        }
        JsonObject empty = new JsonObject();
        JSON_CACHE.put(file, empty);
        JSON_MTIME.put(file, Long.MIN_VALUE);
        return empty;
    }

    private static synchronized void saveJson(Path target, JsonObject o) {
        try {
            Files.createDirectories(target.getParent());
            Path tmp = target.resolveSibling(target.getFileName().toString() + ".tmp");
            Files.writeString(tmp, o.toString(), StandardCharsets.UTF_8);
            try {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            JSON_CACHE.put(target, o);
            JSON_MTIME.put(target, Files.getLastModifiedTime(target).toMillis());
        } catch (IOException ignored) {
            // not critical
        }
    }

    public static synchronized void recordInstalled(String projectId, String slug, String fileName, String minecraftVersion) {
        JsonObject r = loadJson(registryFile());
        if (projectId != null && !projectId.isBlank()) {
            r.addProperty(projectId, fileName);
        }
        if (slug != null && !slug.isBlank() && !slug.equals(projectId)) {
            r.addProperty(slug, fileName);
        }
        saveJson(registryFile(), r);

        if (fileName == null || fileName.isBlank() || minecraftVersion == null) return;
        JsonObject meta = loadJson(metaFile());
        JsonObject entry = new JsonObject();
        entry.addProperty("mc", minecraftVersion);
        meta.add(fileName, entry);
        saveJson(metaFile(), meta);
    }

    public static boolean isInstalled(String projectIdOrSlug) {
        if (projectIdOrSlug == null || projectIdOrSlug.isBlank()) return false;
        JsonObject r = loadJson(registryFile());
        try {
            if (r.has(projectIdOrSlug)) {
                String fn = r.get(projectIdOrSlug).getAsString();
                if (Files.exists(Safe.resolveInside(resourcePacksDir(), fn))) {
                    return true;
                }
            }
        } catch (SecurityException e) {
            return false;
        }
        return false;
    }

    public static boolean isInstalledFor(String projectIdOrSlug, String minecraftVersion) {
        if (projectIdOrSlug == null || projectIdOrSlug.isBlank()) return false;
        try {
            JsonObject r = loadJson(registryFile());
            if (!r.has(projectIdOrSlug) || r.get(projectIdOrSlug).isJsonNull()) return false;
            String fn = r.get(projectIdOrSlug).getAsString();
            if (!Files.exists(Safe.resolveInside(resourcePacksDir(), fn))) return false;
            if (minecraftVersion == null) return true;
            JsonObject meta = loadJson(metaFile());
            if (!meta.has(fn)) return false;
            JsonObject e = meta.getAsJsonObject(fn);
            if (!e.has("mc") || e.get("mc").isJsonNull()) return false;
            return minecraftVersion.equals(e.get("mc").getAsString());
        } catch (Exception ex) {
            return false;
        }
    }

    public static synchronized void remove(String projectId) throws IOException {
        if (projectId == null || projectId.isBlank()) return;
        JsonObject r = loadJson(registryFile());
        if (!r.has(projectId)) return;
        String fileName = r.get(projectId).getAsString();
        Files.deleteIfExists(Safe.resolveInside(resourcePacksDir(), fileName));

        List<String> keysToRemove = new ArrayList<>();
        for (String key : r.keySet()) {
            if (fileName.equals(r.get(key).getAsString())) {
                keysToRemove.add(key);
            }
        }
        for (String key : keysToRemove) {
            r.remove(key);
        }
        saveJson(registryFile(), r);

        JsonObject meta = loadJson(metaFile());
        if (meta.has(fileName)) {
            meta.remove(fileName);
            saveJson(metaFile(), meta);
        }
    }

    /** Downloads and installs the newest Modrinth resource pack build for the given Minecraft version. */
    public String install(String projectId, String minecraftVersion) throws IOException, InterruptedException {
        ModrinthClient client = new ModrinthClient();
        var files = client.listVersions(projectId, minecraftVersion, null);
        if (files.isEmpty()) {
            throw new IOException("This resource pack has no build for Minecraft " + minecraftVersion + ".");
        }
        var file = files.get(0);
        String resolvedProjectId = file.projectId() != null ? file.projectId() : projectId;

        if (!isInstalledFor(resolvedProjectId, minecraftVersion)
                || !Files.exists(Safe.resolveInside(resourcePacksDir(), file.fileName()))) {
            client.downloadResourcePackFile(file);
            synchronized (ResourcePackInstaller.class) {
                JsonObject r = loadJson(registryFile());
                JsonObject meta = loadJson(metaFile());
                boolean metaDirty = false;
                for (String key : List.of(projectId, resolvedProjectId)) {
                    if (r.has(key)) {
                        String oldFile = r.get(key).getAsString();
                        if (!oldFile.equals(file.fileName())) {
                            try {
                                Files.deleteIfExists(Safe.resolveInside(resourcePacksDir(), oldFile));
                            } catch (Exception ignored) {}
                            if (meta.has(oldFile)) {
                                meta.remove(oldFile);
                                metaDirty = true;
                            }
                        }
                    }
                }
                if (metaDirty) saveJson(metaFile(), meta);
            }
            recordInstalled(resolvedProjectId, projectId, file.fileName(), minecraftVersion);
        }
        return file.fileName();
    }

    /** Imports a user-selected local .zip resource pack into .minecraft/resourcepacks. */
    public static Path importLocalZip(Path sourceZip) throws IOException {
        if (sourceZip == null || !Files.isRegularFile(sourceZip)) {
            throw new IOException("Please select a valid .zip resource pack file.");
        }
        String fn = sourceZip.getFileName().toString();
        if (!fn.toLowerCase(java.util.Locale.ROOT).endsWith(".zip")
                || fn.contains("/") || fn.contains("\\") || fn.contains("..")) {
            throw new IOException("Only safe .zip resource pack files can be imported.");
        }
        try (java.util.zip.ZipFile zf = new java.util.zip.ZipFile(sourceZip.toFile())) {
            if (zf.size() == 0) {
                throw new IOException("The selected .zip archive is empty.");
            }
        } catch (IOException ex) {
            throw new IOException("The selected file is not a valid .zip resource pack.", ex);
        }
        Path dir = resourcePacksDir();
        Files.createDirectories(dir);
        Path dest = Safe.resolveInside(dir, fn);
        if (Files.exists(dest) && Files.isSameFile(sourceZip, dest)) {
            return dest;
        }
        Files.copy(sourceZip, dest, StandardCopyOption.REPLACE_EXISTING);
        return dest;
    }
}
