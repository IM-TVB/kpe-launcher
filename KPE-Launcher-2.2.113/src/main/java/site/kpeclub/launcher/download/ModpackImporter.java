package site.kpeclub.launcher.download;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import site.kpeclub.launcher.model.ModpackInfo;
import site.kpeclub.launcher.util.LauncherConfig;
import site.kpeclub.launcher.util.Safe;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Imports a Modrinth .mrpack modpack into an isolated instance folder (%APPDATA%/.kpelauncher/instances/<id>)
 * so modpacks never overwrite the user's shared .minecraft worlds, options, or mods.
 */
public class ModpackImporter {

    private static final long MAX_FILE_BYTES = 512L * 1024 * 1024;
    private static final long MAX_INDEX_BYTES = 2L * 1024 * 1024 * 1024;
    private static final int MAX_INDEX_FILES = 2_000;
    private static final long MAX_OVERRIDE_BYTES = 2L * 1024 * 1024 * 1024;
    private static final int MAX_OVERRIDE_FILES = 20_000;

    public record ImportResult(ModpackInfo info, String minecraftVersion, String loader, String loaderVersion) {}

    public static Path instanceDirFor(String instanceId) {
        if (instanceId == null || instanceId.isBlank()) {
            return LauncherConfig.GAME_DIR;
        }
        String safeId = Safe.requireSafeId(instanceId, "modpack instance id");
        return Safe.resolveInside(LauncherConfig.INSTANCES_DIR, safeId);
    }

    public static String deriveInstanceId(String name, String mcVersion) {
        String rawName = name == null ? "modpack" : name;
        String rawMc = mcVersion == null ? "mc" : mcVersion;
        String base = rawName + "-" + rawMc;
        String sanitized = base.replaceAll("[^A-Za-z0-9._-]+", "-")
                .replaceAll("\\.{2,}", ".")
                .replaceAll("^[._-]+|[._-]+$", "");
        if (sanitized.isBlank()) sanitized = "modpack";
        if (sanitized.length() > 52) sanitized = sanitized.substring(0, 52).replaceAll("[._-]+$", "");
        String shortHash = "pack";
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((rawName + "|" + rawMc).getBytes(StandardCharsets.UTF_8));
            shortHash = java.util.HexFormat.of().formatHex(digest).substring(0, 6);
        } catch (Exception ignored) {}
        return sanitized + "-" + shortHash;
    }

    public ImportResult importPack(Path mrpackFile, Consumer<DownloadProgress> progressCallback) throws Exception {
        try (ZipFile zip = new ZipFile(mrpackFile.toFile())) {
            ZipEntry indexEntry = zip.getEntry("modrinth.index.json");
            if (indexEntry == null) {
                throw new IllegalArgumentException(
                        "This doesn't look like a valid .mrpack file — missing modrinth.index.json.");
            }

            JsonObject index;
            try (InputStream in = zip.getInputStream(indexEntry)) {
                JsonElement parsed = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
                if (!parsed.isJsonObject()) {
                    throw new IllegalArgumentException("Invalid modrinth.index.json: root must be a JSON object.");
                }
                index = parsed.getAsJsonObject();
            } catch (IllegalArgumentException e) {
                throw e;
            } catch (Exception e) {
                throw new IllegalArgumentException("Could not parse modrinth.index.json: " + e.getMessage(), e);
            }

            String name = index.has("name") && index.get("name").isJsonPrimitive()
                    ? index.get("name").getAsString() : mrpackFile.getFileName().toString();
            JsonObject dependencies = index.has("dependencies") && index.get("dependencies").isJsonObject()
                    ? index.getAsJsonObject("dependencies") : new JsonObject();
            String minecraftVersion = dependencies.has("minecraft") && dependencies.get("minecraft").isJsonPrimitive()
                    ? dependencies.get("minecraft").getAsString() : null;

            String loader = "unknown";
            String loaderVersion = null;
            for (String key : new String[]{"fabric-loader", "forge", "quilt-loader", "neoforge"}) {
                if (dependencies.has(key) && dependencies.get(key).isJsonPrimitive()) {
                    loader = key;
                    loaderVersion = dependencies.get(key).getAsString();
                    break;
                }
            }

            if (minecraftVersion == null || minecraftVersion.isBlank()) {
                throw new IllegalArgumentException("This modpack doesn't specify a Minecraft version — can't import.");
            }
            if (!"fabric-loader".equals(loader) && !"unknown".equals(loader)) {
                throw new IllegalStateException(
                        "This modpack requires " + loaderDisplayName(loader) +
                        ", which this launcher doesn't support yet (only Fabric is currently supported).");
            }

            String instanceId = deriveInstanceId(name, minecraftVersion);
            Path instanceDir = instanceDirFor(instanceId);
            Files.createDirectories(instanceDir);

            JsonArray files = index.has("files") && index.get("files").isJsonArray()
                    ? index.getAsJsonArray("files") : new JsonArray();
            if (files.size() > MAX_INDEX_FILES) {
                throw new SecurityException("Modpack exceeds maximum allowed index file count (" + MAX_INDEX_FILES + ").");
            }

            List<JsonObject> clientFiles = new ArrayList<>();
            long totalDeclaredBytes = 0L;
            for (int i = 0; i < files.size(); i++) {
                JsonElement el = files.get(i);
                if (!el.isJsonObject()) {
                    throw new IllegalArgumentException("Invalid file entry at index " + i + " in modrinth.index.json.");
                }
                JsonObject f = el.getAsJsonObject();
                if (!f.has("path") || !f.get("path").isJsonPrimitive()) {
                    throw new IllegalArgumentException("Missing 'path' for file entry at index " + i + ".");
                }
                if (isClientSupported(f)) {
                    long sz = f.has("fileSize") && f.get("fileSize").isJsonPrimitive() ? f.get("fileSize").getAsLong() : 0L;
                    if (sz < 0 || sz > MAX_FILE_BYTES) {
                        throw new SecurityException("Invalid or oversized fileSize in modpack index.");
                    }
                    totalDeclaredBytes += sz;
                    if (totalDeclaredBytes > MAX_INDEX_BYTES) {
                        throw new SecurityException("Modpack total download size exceeds 2 GB limit.");
                    }
                    clientFiles.add(f);
                }
            }

            checkOverrides(zip); // fail before downloading, not after
            downloadIndexFiles(instanceDir, clientFiles, progressCallback);

            long[] sharedState = new long[]{0L, 0L};
            applyOverridesFromZip(zip, instanceDir, "overrides/", sharedState);
            applyOverridesFromZip(zip, instanceDir, "client-overrides/", sharedState);

            List<String> packMods = new ArrayList<>();
            for (JsonObject f : clientFiles) {
                String p = f.get("path").getAsString().replace('\\', '/');
                if (p.toLowerCase(Locale.ROOT).startsWith("mods/")) {
                    packMods.add(p.substring(p.lastIndexOf('/') + 1));
                }
            }
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry ze = entries.nextElement();
                if (ze.isDirectory()) continue;
                String zn = ze.getName().replace('\\', '/');
                String zl = zn.toLowerCase(Locale.ROOT);
                if ((zl.startsWith("overrides/mods/") || zl.startsWith("client-overrides/mods/")) && zl.endsWith(".jar")) {
                    packMods.add(zn.substring(zn.lastIndexOf('/') + 1));
                }
            }
            retireOldPackMods(instanceDir, packMods);

            ModpackInfo info = new ModpackInfo(name, minecraftVersion, loader, loaderVersion, clientFiles.size(), instanceId);
            return new ImportResult(info, minecraftVersion, loader, loaderVersion);
        }
    }

    /**
     * After a modpack update, moves mods installed by the previous version of the pack (and absent
     * from the new pack index/overrides) into mods-replaced/. Player-added mods are left alone.
     */
    static void retireOldPackMods(Path instanceDir, List<String> newMods) throws IOException {
        Path record = instanceDir.resolve(".kpe-pack-mods.json");
        Path mods = instanceDir.resolve("mods");
        java.util.Set<String> keep = new java.util.HashSet<>();
        for (String n : newMods) keep.add(n.toLowerCase(Locale.ROOT));
        java.util.Set<String> previous = null;
        if (Files.isRegularFile(record)) {
            try {
                JsonElement parsed = JsonParser.parseString(Files.readString(record));
                if (parsed != null && parsed.isJsonArray()) {
                    previous = new java.util.HashSet<>();
                    for (JsonElement el : parsed.getAsJsonArray()) {
                        if (el != null && !el.isJsonNull()) {
                            previous.add(el.getAsString().toLowerCase(Locale.ROOT));
                        }
                    }
                }
            } catch (Exception ignored) {
                // Corrupt record: treat as first tracked upgrade rather than failing import
                previous = null;
            }
        }
        if (Files.isDirectory(mods)) {
            List<Path> jars;
            try (var stream = Files.list(mods)) {
                jars = stream.filter(Files::isRegularFile).toList();
            }
            for (Path jar : jars) {
                String name = jar.getFileName().toString();
                String lower = name.toLowerCase(Locale.ROOT);
                if (!lower.endsWith(".jar") || keep.contains(lower)) continue;
                if (previous != null && !previous.contains(lower)) continue;
                Path dest = Safe.resolveInside(instanceDir.resolve("mods-replaced"), name);
                Files.createDirectories(dest.getParent());
                Files.move(jar, dest, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        }
        JsonArray out = new JsonArray();
        newMods.forEach(out::add);
        Files.writeString(record, out.toString());
    }

    private static boolean isClientSupported(JsonObject fileEntry) {
        if (!fileEntry.has("env") || !fileEntry.get("env").isJsonObject()) return true;
        JsonObject env = fileEntry.getAsJsonObject("env");
        if (!env.has("client") || env.get("client").isJsonNull()) return true;
        return !"unsupported".equalsIgnoreCase(env.get("client").getAsString());
    }

    private String loaderDisplayName(String loaderKey) {
        return switch (loaderKey) {
            case "forge" -> "Forge";
            case "quilt-loader" -> "Quilt";
            case "neoforge" -> "NeoForge";
            default -> loaderKey;
        };
    }

    /**
     * S1: Strict allow-list for modrinth.index.json files[].path:
     * Only mods/ (.jar only), resourcepacks/, shaderpacks/, and config/ are permitted,
     * with trailing dots/spaces and dangerous extensions blocked on every segment.
     */
    private static boolean isAllowedIndexFilePath(String relativePath) {
        String norm = normalizeAndCheckSegments(relativePath);
        if (norm == null) return false;
        String lower = norm.toLowerCase(Locale.ROOT);
        if (lower.startsWith("mods/")) {
            return lower.endsWith(".jar");
        }
        if (lower.startsWith("resourcepacks/") || lower.startsWith("shaderpacks/") || lower.startsWith("config/")) {
            return !hasBlockedExtension(lower);
        }
        return false;
    }

    /**
     * S1: Strict allow-list for overrides/ and client-overrides/ entries,
     * rejecting trailing dots/spaces (Windows filename normalization bypass) and blocking .jar/.exe/.dll/scripts.
     */
    /** Rejects a pack with unsafe overrides before anything is downloaded. */
    private static void checkOverrides(java.util.zip.ZipFile zip) throws IOException {
        var entries = zip.entries();
        while (entries.hasMoreElements()) {
            var entry = entries.nextElement();
            if (entry.isDirectory()) continue;
            for (String prefix : new String[]{"overrides/", "client-overrides/"}) {
                String name = entry.getName();
                if (!name.startsWith(prefix)) continue;
                String rel = name.substring(prefix.length());
                if (!isIgnorableOverride(rel) && !isAllowedOverridePath(rel)) {
                    throw new IOException("This modpack ships a file KPE Launcher will not install: " + name
                            + ". Mods in a mods/ folder are supported, but executables, scripts and "
                            + "files outside the allowed folders are not.");
                }
            }
        }
    }

    /** Pictures and notes at the pack root are not needed to play; skip them instead of failing. */
    static boolean isIgnorableOverride(String relativePath) {
        String lower = relativePath.toLowerCase(Locale.ROOT);
        return lower.indexOf('/') < 0 && lower.indexOf('\\') < 0 && lower.matches(".+\\.(png|jpg|jpeg|md|txt)")
                && !lower.startsWith("options");
    }

    private static boolean isAllowedOverridePath(String relativePath) {
        String norm = normalizeAndCheckSegments(relativePath);
        if (norm == null) return false;
        String lower = norm.toLowerCase(Locale.ROOT);
        if (lower.startsWith("versions/") || lower.startsWith("libraries/")
                || lower.startsWith("natives/") || lower.startsWith("runtime/")
                || lower.startsWith("assets/") || lower.equals(".kpe-mods.json")) {
            return false;
        }
        if (lower.startsWith("kubejs/") && lower.endsWith(".js")) {
            return true;
        }
        // Many Modrinth packs ship custom/hand-picked mod jars that are NOT listed in
        // modrinth.index.json (so they can't be hash-verified). Allow them, but only
        // inside a mods/ folder — never anywhere else — and only the .jar extension.
        // Every other executable/script extension stays blocked below.
        if (isModJarOverride(lower)) {
            return true;
        }
        if (hasBlockedExtension(lower)) {
            return false;
        }
        return lower.startsWith("config/") || lower.startsWith("defaultconfigs/")
                || lower.startsWith("resourcepacks/") || lower.startsWith("shaderpacks/")
                || lower.startsWith("datapacks/") || lower.startsWith("saves/")
                || lower.startsWith("schematics/") || lower.startsWith("kubejs/")
                || lower.equals("options.txt") || lower.equals("optionsof.txt")
                || lower.equals("servers.dat");
    }

    private static String normalizeAndCheckSegments(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) return null;
        String norm = relativePath.replace('\\', '/');
        while (norm.startsWith("/")) norm = norm.substring(1);
        if (norm.isBlank()) return null;
        for (String seg : norm.split("/")) {
            if (seg.isEmpty() || ".".equals(seg) || "..".equals(seg)) return null;
            if (seg.endsWith(".") || seg.endsWith(" ")) return null;
        }
        return norm;
    }

    /**
     * True for a mod jar shipped inside a mods/ folder of an override tree
     * (e.g. "mods/sodium.jar" or "mods/1.20.1/extra.jar").
     */
    private static boolean isModJarOverride(String lowerNorm) {
        if (!lowerNorm.endsWith(".jar")) return false;
        int slash = lowerNorm.indexOf('/');
        if (slash < 0) return false;
        return lowerNorm.substring(0, slash).equals("mods");
    }

    private static boolean hasBlockedExtension(String lowerPath) {
        return lowerPath.endsWith(".dll") || lowerPath.endsWith(".exe") || lowerPath.endsWith(".bat")
                || lowerPath.endsWith(".cmd") || lowerPath.endsWith(".ps1") || lowerPath.endsWith(".vbs")
                || lowerPath.endsWith(".msi") || lowerPath.endsWith(".scr") || lowerPath.endsWith(".com")
                || lowerPath.endsWith(".jar") || lowerPath.endsWith(".lnk") || lowerPath.endsWith(".js")
                || lowerPath.endsWith(".py") || lowerPath.endsWith(".hta") || lowerPath.endsWith(".jse");
    }

    private void downloadIndexFiles(Path instanceDir, List<JsonObject> files, Consumer<DownloadProgress> progressCallback) throws Exception {
        long totalBytes = 0;
        for (JsonObject file : files) {
            totalBytes += file.has("fileSize") && file.get("fileSize").isJsonPrimitive() ? file.get("fileSize").getAsLong() : 0;
        }

        long downloaded = 0;
        for (JsonObject file : files) {
            String relativePath = file.get("path").getAsString();
            if (!isAllowedIndexFilePath(relativePath)) {
                throw new SecurityException("Refusing disallowed modpack file path: " + relativePath);
            }
            Path dest = resolveSafely(instanceDir, relativePath);

            long size = file.has("fileSize") && file.get("fileSize").isJsonPrimitive() ? file.get("fileSize").getAsLong() : 0;
            String expectedSha1 = null;
            if (file.has("hashes") && file.get("hashes").isJsonObject() && file.getAsJsonObject("hashes").has("sha1")) {
                expectedSha1 = file.getAsJsonObject("hashes").get("sha1").getAsString();
            }

            if (Files.exists(dest) && expectedSha1 != null && sha1Matches(dest, expectedSha1)) {
                downloaded += size;
                progressCallback.accept(new DownloadProgress(downloaded, totalBytes, relativePath + " (already present)"));
                continue;
            }

            if (!file.has("downloads") || !file.get("downloads").isJsonArray()) {
                throw new IOException("No download URL array provided for " + relativePath);
            }
            JsonArray downloadUrls = file.getAsJsonArray("downloads");
            if (downloadUrls.isEmpty()) {
                throw new IOException("No download URL provided for " + relativePath);
            }
            if (expectedSha1 == null || !Safe.isValidSha1Hex(expectedSha1)) {
                throw new SecurityException("This modpack has a file without a valid SHA-1 checksum (" + relativePath + ").");
            }
            if (size > MAX_FILE_BYTES) {
                throw new SecurityException("A file in this modpack is too large: " + relativePath);
            }

            Files.createDirectories(dest.getParent());

            IOException lastDownloadError = null;
            boolean fetched = false;
            for (int u = 0; u < downloadUrls.size(); u++) {
                String url = downloadUrls.get(u).getAsString();
                if (!Safe.isTrustedFileHost(url)) {
                    lastDownloadError = new IOException("Untrusted download host: " + url);
                    continue;
                }
                try {
                    site.kpeclub.launcher.util.FileDownloader.fetch(url, dest, expectedSha1, size, redirectUrl -> {
                        if (!Safe.isTrustedFileHost(redirectUrl)) {
                            throw new SecurityException("Redirected to untrusted mod host: " + redirectUrl);
                        }
                    });
                    fetched = true;
                    break;
                } catch (IOException ex) {
                    lastDownloadError = ex;
                }
            }
            if (!fetched) {
                if (lastDownloadError != null) throw lastDownloadError;
                throw new SecurityException("No trusted download URL succeeded for " + relativePath);
            }

            String expectedSha512 = file.has("hashes") && file.get("hashes").isJsonObject()
                    && file.getAsJsonObject("hashes").has("sha512")
                    ? file.getAsJsonObject("hashes").get("sha512").getAsString() : null;
            if (expectedSha512 != null && !digestMatches(dest, "SHA-512", expectedSha512)) {
                Files.deleteIfExists(dest);
                throw new IOException("Downloaded file failed SHA-512 check: " + relativePath);
            }

            downloaded += size;
            progressCallback.accept(new DownloadProgress(downloaded, totalBytes, relativePath));
        }
    }

    private void applyOverridesFromZip(ZipFile zip, Path instanceDir, String prefix, long[] sharedState) throws IOException {
        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (entry.isDirectory() || !entry.getName().startsWith(prefix)) continue;
            if (++sharedState[1] > MAX_OVERRIDE_FILES) {
                throw new SecurityException("This modpack contains too many files. Refusing to import it.");
            }

            String relativePath = entry.getName().substring(prefix.length());
            if (relativePath.isBlank()) continue;
            if (isIgnorableOverride(relativePath)) continue;
            if (!isAllowedOverridePath(relativePath)) {
                throw new SecurityException("Refusing unsafe modpack override path: " + relativePath);
            }

            Path dest = resolveSafely(instanceDir, relativePath);
            // B7: Never overwrite an existing world save inside saves/<world>/
            String lowerRel = relativePath.replace('\\', '/').toLowerCase(Locale.ROOT);
            if (lowerRel.startsWith("saves/") && Files.exists(dest)) {
                continue;
            }
            Files.createDirectories(dest.getParent());
            if (Files.isSymbolicLink(dest)) {
                throw new SecurityException("Refusing to write through a link: " + relativePath);
            }
            try (InputStream in = zip.getInputStream(entry);
                 var out = Files.newOutputStream(dest)) {
                byte[] buf = new byte[32 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    sharedState[0] += n;
                    if (sharedState[0] > MAX_OVERRIDE_BYTES) {
                        throw new SecurityException("This modpack unpacks to too much data. Refusing to import it.");
                    }
                    out.write(buf, 0, n);
                }
            }
        }
    }

    private Path resolveSafely(Path instanceDir, String relativePath) {
        return Safe.resolveInside(instanceDir, relativePath.replace('\\', '/'));
    }

    private boolean digestMatches(Path file, String algorithm, String expectedHex) {
        try {
            MessageDigest digest = MessageDigest.getInstance(algorithm);
            try (InputStream in = Files.newInputStream(file)) {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) digest.update(buf, 0, n);
            }
            return java.util.HexFormat.of().formatHex(digest.digest()).equalsIgnoreCase(expectedHex);
        } catch (Exception e) {
            return false;
        }
    }

    private boolean sha1Matches(Path file, String expectedHex) {
        return digestMatches(file, "SHA-1", expectedHex);
    }
}
