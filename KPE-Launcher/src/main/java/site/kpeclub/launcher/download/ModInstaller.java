package site.kpeclub.launcher.download;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import site.kpeclub.launcher.util.LauncherConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One-click mod install: downloads the newest file for the chosen Minecraft version + Fabric,
 * AND the mods it needs (like Fabric API) — a missing dependency is the #1 reason a modded
 * game crashes for normal players. Remembers what it installed so the UI can show
 * "Installed" and offer "Remove".
 */
public class ModInstaller {

    /** Set while working on a custom mods folder, which then keeps its own registry inside it. */
    private static final ThreadLocal<Path> TARGET = new ThreadLocal<>();

    /** Runs a mod operation against {@code folder}; {@code null} means the default mods folder. */
    public static <T> T inFolder(Path folder, java.util.concurrent.Callable<T> work) throws Exception {
        Path previous = TARGET.get();
        TARGET.set(folder);
        try {
            if (folder != null) Files.createDirectories(folder);
            return work.call();
        } finally {
            TARGET.set(previous);
        }
    }

    private static Path stateDir() {
        return TARGET.get() != null ? TARGET.get() : LauncherConfig.GAME_DIR;
    }

    private static Path registryFile() {
        return stateDir().resolve(".kpe-mods.json");
    }

    private static Path modsDir() {
        return TARGET.get() != null ? TARGET.get() : LauncherConfig.GAME_DIR.resolve("mods");
    }

    /** fileName -> {"mc": "1.16.5", "loader": "fabric"}. Tells us which version each jar was installed for. */
    private static Path metaFile() {
        return stateDir().resolve(".kpe-mods-meta.json");
    }

    private static JsonObject cachedMeta;
    private static Path cachedMetaPath;
    private static long cachedMetaMtime = Long.MIN_VALUE;

    private static JsonObject cachedRegistry;
    private static Path cachedRegistryPath;
    private static long cachedRegistryMtime = Long.MIN_VALUE;

    private static synchronized JsonObject loadMeta() {
        Path file = metaFile();
        try {
            if (Files.exists(file)) {
                long mtime = Files.getLastModifiedTime(file).toMillis();
                if (cachedMeta != null && file.equals(cachedMetaPath) && mtime == cachedMetaMtime) {
                    return cachedMeta;
                }
                JsonObject parsed = JsonParser.parseString(Files.readString(file, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                cachedMeta = parsed;
                cachedMetaPath = file;
                cachedMetaMtime = mtime;
                return parsed;
            }
        } catch (Exception ignored) {
            // broken file: start fresh
        }
        cachedMeta = new JsonObject();
        cachedMetaPath = file;
        cachedMetaMtime = Long.MIN_VALUE;
        return cachedMeta;
    }

    private static synchronized void saveMeta(JsonObject o) {
        Path target = metaFile();
        try {
            Files.createDirectories(target.getParent());
            Path tmp = target.resolveSibling(target.getFileName().toString() + ".tmp");
            Files.writeString(tmp, o.toString(), java.nio.charset.StandardCharsets.UTF_8);
            try {
                Files.move(tmp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(tmp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            cachedMeta = o;
            cachedMetaPath = target;
            cachedMetaMtime = Files.getLastModifiedTime(target).toMillis();
        } catch (IOException ignored) {
            // not critical
        }
    }

    // ----- registry: projectId -> fileName (also supports slug lookup) -----

    private static synchronized JsonObject loadRegistry() {
        Path file = registryFile();
        try {
            if (Files.exists(file)) {
                long mtime = Files.getLastModifiedTime(file).toMillis();
                if (cachedRegistry != null && file.equals(cachedRegistryPath) && mtime == cachedRegistryMtime) {
                    return cachedRegistry;
                }
                JsonObject parsed = JsonParser.parseString(Files.readString(file, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                cachedRegistry = parsed;
                cachedRegistryPath = file;
                cachedRegistryMtime = mtime;
                return parsed;
            }
        } catch (Exception ignored) {
            // broken file: start fresh
        }
        cachedRegistry = new JsonObject();
        cachedRegistryPath = file;
        cachedRegistryMtime = Long.MIN_VALUE;
        return cachedRegistry;
    }

    private static synchronized void saveRegistry(JsonObject o) {
        Path target = registryFile();
        try {
            Files.createDirectories(target.getParent());
            Path tmp = target.resolveSibling(target.getFileName().toString() + ".tmp");
            Files.writeString(tmp, o.toString(), java.nio.charset.StandardCharsets.UTF_8);
            try {
                Files.move(tmp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(tmp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            cachedRegistry = o;
            cachedRegistryPath = target;
            cachedRegistryMtime = Files.getLastModifiedTime(target).toMillis();
        } catch (IOException ignored) {
            // not critical
        }
    }

    /** Records a downloaded mod file in the registry under its projectId (and optional slug). */
    public static synchronized void recordInstalled(String projectId, String slug, String fileName) {
        JsonObject r = loadRegistry();
        if (projectId != null && !projectId.isBlank()) {
            r.addProperty(projectId, fileName);
        }
        if (slug != null && !slug.isBlank() && !slug.equals(projectId)) {
            r.addProperty(slug, fileName);
        }
        saveRegistry(r);
    }

    /** Like recordInstalled, and also remembers which Minecraft version + loader the jar is for. */
    public static synchronized void recordInstalled(String projectId, String slug, String fileName,
                                                    String minecraftVersion, String loader) {
        recordInstalled(projectId, slug, fileName);
        if (fileName == null || fileName.isBlank() || minecraftVersion == null) return;
        JsonObject meta = loadMeta();
        JsonObject entry = new JsonObject();
        entry.addProperty("mc", minecraftVersion);
        entry.addProperty("loader", loader == null ? "fabric" : loader.toLowerCase(java.util.Locale.ROOT));
        if (projectId != null && !projectId.isBlank()) entry.addProperty("project", projectId);
        if (slug != null && !slug.isBlank()) entry.addProperty("slug", slug);
        meta.add(fileName, entry);
        saveMeta(meta);
    }

    /**
     * True only if this project is installed FOR the given Minecraft version + loader.
     * A mod installed for another version (or by an older launcher that did not record the
     * version) counts as not installed, so the player can install the right build.
     */
    private static String jsonStr(JsonObject o, String key) {
        if (o == null || !o.has(key) || o.get(key).isJsonNull()) return null;
        try { return o.get(key).getAsString(); } catch (Exception e) { return null; }
    }

    public static synchronized boolean isInstalledFor(String projectIdOrSlug, String minecraftVersion, String loader) {
        if (projectIdOrSlug == null || projectIdOrSlug.isBlank()) return false;
        try {
            if (minecraftVersion != null && !minecraftVersion.isBlank()) {
                JsonObject all = loadMeta();
                String want = (loader == null || loader.isBlank()) ? "fabric" : loader.toLowerCase(java.util.Locale.ROOT);
                for (String f : all.keySet()) {
                    if (!all.get(f).isJsonObject()) continue;
                    JsonObject m = all.getAsJsonObject(f);
                    boolean sameProject = projectIdOrSlug.equals(jsonStr(m, "project"))
                            || projectIdOrSlug.equals(jsonStr(m, "slug"));
                    if (sameProject
                            && minecraftVersion.equals(jsonStr(m, "mc"))
                            && want.equalsIgnoreCase(jsonStr(m, "loader"))
                            && Files.exists(site.kpeclub.launcher.util.Safe.resolveInside(modsDir(), f))) {
                        return true;
                    }
                }
            }
            JsonObject r = loadRegistry();
            if (!r.has(projectIdOrSlug) || r.get(projectIdOrSlug).isJsonNull()) return false;
            String fn = r.get(projectIdOrSlug).getAsString();
            if (!Files.exists(site.kpeclub.launcher.util.Safe.resolveInside(modsDir(), fn))) return false;
            if (minecraftVersion == null) return true;
            JsonObject meta = loadMeta();
            if (!meta.has(fn)) return false;
            JsonObject e = meta.getAsJsonObject(fn);
            String wantLoader = loader == null ? "fabric" : loader.toLowerCase(java.util.Locale.ROOT);
            if (!e.has("mc") || e.get("mc").isJsonNull() || !e.has("loader") || e.get("loader").isJsonNull()) {
                return false;
            }
            return minecraftVersion.equals(e.get("mc").getAsString())
                    && wantLoader.equals(e.get("loader").getAsString());
        } catch (Exception ex) {
            return false;
        }
    }

    /** True if we installed this project (or slug) and its file is still in the mods folder. */
    public static boolean isInstalled(String projectIdOrSlug) {
        if (projectIdOrSlug == null || projectIdOrSlug.isBlank()) return false;
        JsonObject r = loadRegistry();
        try {
            if (r.has(projectIdOrSlug)) {
                String fn = r.get(projectIdOrSlug).getAsString();
                if (Files.exists(site.kpeclub.launcher.util.Safe.resolveInside(modsDir(), fn))) {
                    return true;
                }
            }
        } catch (SecurityException e) {
            return false;
        }
        return false;
    }

    /** Deletes the mod's file and forgets it (along with any alias keys pointing to the same file). */
    /** Removes this project's file(s) for one Minecraft version and loader (including any stashed copy); other versions are kept. */
    public static synchronized void remove(String projectId, String mc, String loader) throws IOException {
        if (projectId == null || projectId.isBlank()) return;
        String normLoader = (loader == null || loader.isBlank()) ? "fabric" : loader.toLowerCase(java.util.Locale.ROOT);
        JsonObject r = loadRegistry();
        JsonObject meta = loadMeta();
        String regFn = jsonStr(r, projectId);
        Set<String> files = new HashSet<>();
        for (String fn : meta.keySet()) {
            if (!meta.get(fn).isJsonObject()) continue;
            JsonObject e = meta.getAsJsonObject(fn);
            boolean sameProject = projectId.equals(jsonStr(e, "project"))
                    || projectId.equals(jsonStr(e, "slug"))
                    || (regFn != null && fn.equals(regFn));
            if (sameProject && mc != null && mc.equals(jsonStr(e, "mc"))
                    && normLoader.equalsIgnoreCase(jsonStr(e, "loader"))) {
                files.add(fn);
            }
        }
        if (regFn != null && !meta.has(regFn)) files.add(regFn);
        Path bucketDir = (mc != null && !mc.isBlank())
                ? stashRootDir().resolve(sanitizeBucket(mc + "-" + normLoader))
                : null;
        for (String fn : files) {
            Files.deleteIfExists(site.kpeclub.launcher.util.Safe.resolveInside(modsDir(), fn));
            if (bucketDir != null) {
                Files.deleteIfExists(site.kpeclub.launcher.util.Safe.resolveInside(bucketDir, fn));
            }
            // Also remove stashed copies kept by the compatibility / replaced-mods cleanup so a removed
            // mod cannot reappear on a later version switch.
            Files.deleteIfExists(site.kpeclub.launcher.util.Safe.resolveInside(stashRootDir().resolve("auto"), fn));
            Files.deleteIfExists(site.kpeclub.launcher.util.Safe.resolveInside(stashRootDir().resolve("replaced"), fn));
            r.entrySet().removeIf(en -> en.getValue() != null && !en.getValue().isJsonNull() && fn.equals(en.getValue().getAsString()));
            meta.remove(fn);
        }
        if (!files.isEmpty()) {
            saveRegistry(r);
            saveMeta(meta);
        }
    }

    public static synchronized void remove(String projectId) throws IOException {
        JsonObject r = loadRegistry();
        if (!r.has(projectId)) return;
        String fileName = r.get(projectId).getAsString();
        Files.deleteIfExists(site.kpeclub.launcher.util.Safe.resolveInside(modsDir(), fileName));
        List<String> keysToRemove = new ArrayList<>();
        for (String key : r.keySet()) {
            if (fileName.equals(r.get(key).getAsString())) {
                keysToRemove.add(key);
            }
        }
        for (String key : keysToRemove) {
            r.remove(key);
        }
        saveRegistry(r);
        JsonObject meta = loadMeta();
        if (meta.has(fileName)) {
            meta.remove(fileName);
            saveMeta(meta);
        }
    }

    // ----- install -----

    /** @return file names installed (the mod first, then any dependencies) */
    public List<String> install(String projectId, String minecraftVersion) throws IOException, InterruptedException {
        return install(projectId, minecraftVersion, "fabric");
    }

    public List<String> install(String projectId, String minecraftVersion, String loader) throws IOException, InterruptedException {
        String normalizedLoader = (loader == null || loader.isBlank()) ? "fabric" : loader.trim().toLowerCase(java.util.Locale.ROOT);
        List<String> installed = new ArrayList<>();
        installRecursive(projectId, minecraftVersion, normalizedLoader, new HashSet<>(), installed, 0);
        if (installed.isEmpty() && !isInstalledFor(projectId, minecraftVersion, normalizedLoader)) {
            throw new IOException("This mod has no " + normalizedLoader + " build for Minecraft " + minecraftVersion + ".");
        }
        return installed;
    }

    private void installRecursive(String projectId, String mc, String loader, Set<String> seen, List<String> out, int depth)
            throws IOException, InterruptedException {
        if (depth > 3 || !seen.add(projectId)) return;
        ModrinthClient client = new ModrinthClient();
        var files = client.listVersions(projectId, mc, loader);
        if (files.isEmpty()) {
            if (depth == 0) return; // main mod unavailable -> caller reports it
            return;                 // a dependency we cannot find: the game will tell the player
        }
        var file = files.get(0);
        String resolvedProjectId = file.projectId() != null ? file.projectId() : projectId;
        seen.add(resolvedProjectId);
        // B4: Download the new mod file FIRST, and only delete the older version jar after download succeeds
        if (!isInstalledFor(resolvedProjectId, mc, loader) || !Files.exists(site.kpeclub.launcher.util.Safe.resolveInside(modsDir(), file.fileName()))) {
            client.downloadModFile(file, modsDir());
            synchronized (ModInstaller.class) {
                retireReplacedFiles(projectId, resolvedProjectId, file.fileName(), mc, loader);
            }
            recordInstalled(resolvedProjectId, projectId, file.fileName(), mc, loader);
            out.add(file.fileName());
        }
        for (String dep : file.requiredDeps()) {
            // Fabric API may already be there from another install
            installRecursive(dep, mc, loader, seen, out, depth + 1);
        }
    }

    /**
     * Clears the way for a newly downloaded mod file. An older build for the SAME Minecraft version and
     * loader is deleted. A build for a different one is moved to that version's stash, never deleted.
     */
    static synchronized void retireReplacedFiles(String projectId, String resolvedId, String newFile,
                                                 String mc, String loader) {
        JsonObject r = loadRegistry();
        JsonObject meta = loadMeta();
        Set<String> ids = new HashSet<>();
        if (projectId != null && !projectId.isBlank()) ids.add(projectId);
        if (resolvedId != null && !resolvedId.isBlank()) ids.add(resolvedId);
        Set<String> candidates = new HashSet<>();
        for (String id : ids) {
            String fn = jsonStr(r, id);
            if (fn != null) candidates.add(fn);
        }
        for (String fn : meta.keySet()) {
            if (!meta.get(fn).isJsonObject()) continue;
            JsonObject e = meta.getAsJsonObject(fn);
            String proj = jsonStr(e, "project");
            String sl = jsonStr(e, "slug");
            if ((proj != null && ids.contains(proj)) || (sl != null && ids.contains(sl))) {
                candidates.add(fn);
            }
        }
        candidates.remove(newFile);

        boolean metaDirty = false;
        for (String old : candidates) {
            try {
                Path inMods = site.kpeclub.launcher.util.Safe.resolveInside(modsDir(), old);
                JsonObject e = (meta.has(old) && meta.get(old).isJsonObject()) ? meta.getAsJsonObject(old) : null;
                String oldMc = jsonStr(e, "mc");
                String oldLoader = jsonStr(e, "loader");
                if (oldMc == null || oldLoader == null) {
                    if (TARGET.get() == null && Files.isRegularFile(inMods)) moveFileSafe(inMods, stashRootDir().resolve("replaced").resolve(old));
                    continue;
                }
                Path stashed = stashRootDir().resolve(sanitizeBucket(oldMc + "-" + oldLoader)).resolve(old);
                if (oldMc.equals(mc) && oldLoader.equalsIgnoreCase(loader)) {
                    Files.deleteIfExists(inMods);
                    Files.deleteIfExists(stashed);
                    meta.remove(old);
                    metaDirty = true;
                } else if (TARGET.get() == null && Files.isRegularFile(inMods)) {
                    moveFileSafe(inMods, stashed);
                }
            } catch (IOException | SecurityException ex) {
                System.err.println("[Mods] Could not set aside " + old + ": " + ex.getMessage());
            }
        }
        if (metaDirty) saveMeta(meta);
    }

    // ----- per-version mod stashing (prevents 1.21.11 vs 1.16.5 mod incompatibility crashes) -----

    private static Path stashRootDir() {
        if (TARGET.get() != null) return TARGET.get().resolve(".kpe-stash");
        return LauncherConfig.ROOT_DIR.resolve("mods-stash");
    }

    private static void moveFileSafe(Path src, Path dst) throws IOException {
        Files.createDirectories(dst.getParent());
        try {
            Files.move(src, dst, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicEx) {
            try {
                Files.move(src, dst, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException moveEx) {
                Files.copy(src, dst, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                Files.deleteIfExists(src);
            }
        }
    }

    /**
     * Stashes any mod JARs in {@code .minecraft/mods/} that belong to a different Minecraft
     * version or loader (using both {@code .kpe-mods-meta.json} and {@code fabric.mod.json}
     * {@code depends.minecraft} constraints), then restores any previously stashed JARs that
     * match {@code targetMc} + {@code targetLoader}.
     */
    public static synchronized void syncModsForVersion(String targetMc, String targetLoader) throws IOException {
        if (targetMc == null || targetMc.isBlank()) return;
        String normLoader = (targetLoader == null || targetLoader.isBlank())
                ? "fabric" : targetLoader.trim().toLowerCase(java.util.Locale.ROOT);
        Path mods = modsDir();
        JsonObject meta = loadMeta();
        Path stashRoot = stashRootDir();
        String targetBucket = sanitizeBucket(targetMc + "-" + normLoader);

        // 1. Stash incompatible JARs currently in .minecraft/mods/
        List<Path> activeJars = List.of();
        if (Files.isDirectory(mods)) {
            try (var stream = Files.list(mods)) {
                activeJars = stream.filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar"))
                        .toList();
            }
        }
        for (Path jar : activeJars) {
            String fn = jar.getFileName().toString();
            String lowerFn = fn.toLowerCase(java.util.Locale.ROOT);
            if (lowerFn.startsWith("kpeclient-")) continue; // managed directly by FpsBoost

            String recordedMc = null;
            String recordedLoader = null;
            if (meta.has(fn) && meta.get(fn).isJsonObject()) {
                JsonObject e = meta.getAsJsonObject(fn);
                if (e.has("mc") && !e.get("mc").isJsonNull()) recordedMc = e.get("mc").getAsString();
                if (e.has("loader") && !e.get("loader").isJsonNull()) recordedLoader = e.get("loader").getAsString().toLowerCase(java.util.Locale.ROOT);
            }

            if (recordedMc != null && !recordedMc.isBlank()) {
                boolean sameMc = targetMc.equals(recordedMc);
                boolean sameLoader = recordedLoader == null || normLoader.equals(recordedLoader);
                if (!sameMc || !sameLoader) {
                    String bucket = sanitizeBucket(recordedMc + "-" + (recordedLoader != null ? recordedLoader : "fabric"));
                    moveFileSafe(jar, stashRoot.resolve(bucket).resolve(fn));
                }
                continue;
            }

            // Fallback for unrecorded/manual Fabric JARs: inspect fabric.mod.json depends.minecraft
            if ("fabric".equals(normLoader) || "quilt".equals(normLoader)) {
                Boolean compat = checkFabricJarMcCompatibility(jar, targetMc);
                if (Boolean.FALSE.equals(compat)) {
                    moveFileSafe(jar, stashRoot.resolve("auto").resolve(fn));
                }
            }
        }

        // 2. Restore stashed JARs for targetMc + targetLoader
        Path targetStash = stashRoot.resolve(targetBucket);
        if (Files.isDirectory(targetStash)) {
            List<Path> stashed;
            try (var stream = Files.list(targetStash)) {
                stashed = stream.filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar"))
                        .toList();
            }
            for (Path jar : stashed) {
                Path dst = mods.resolve(jar.getFileName().toString());
                if (!Files.exists(dst)) {
                    moveFileSafe(jar, dst);
                }
            }
        }

        // 3. Restore any auto-stashed Fabric JARs that are compatible with targetMc
        Path autoStash = stashRoot.resolve("auto");
        if (Files.isDirectory(autoStash) && ("fabric".equals(normLoader) || "quilt".equals(normLoader))) {
            List<Path> autoJars;
            try (var stream = Files.list(autoStash)) {
                autoJars = stream.filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar"))
                        .toList();
            }
            for (Path jar : autoJars) {
                Boolean compat = checkFabricJarMcCompatibility(jar, targetMc);
                if (!Boolean.FALSE.equals(compat)) {
                    Path dst = mods.resolve(jar.getFileName().toString());
                    if (!Files.exists(dst)) {
                        moveFileSafe(jar, dst);
                    }
                }
            }
        }
    }

    private static String sanitizeBucket(String raw) {
        return raw.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    /**
     * Reads {@code fabric.mod.json} inside {@code jar} and checks {@code depends.minecraft}
     * against {@code targetMc}. Returns {@code Boolean.TRUE} if compatible, {@code Boolean.FALSE}
     * if definitely incompatible, or {@code null} if unknown/unparseable.
     */
    private static Boolean checkFabricJarMcCompatibility(Path jar, String targetMc) {
        try (java.util.zip.ZipFile zf = new java.util.zip.ZipFile(jar.toFile())) {
            java.util.zip.ZipEntry entry = zf.getEntry("fabric.mod.json");
            if (entry == null) return null;
            String content;
            try (java.io.InputStream in = zf.getInputStream(entry)) {
                content = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            }
            JsonObject obj = JsonParser.parseString(content).getAsJsonObject();
            if (!obj.has("depends") || !obj.get("depends").isJsonObject()) return null;
            JsonObject depends = obj.getAsJsonObject("depends");
            if (!depends.has("minecraft")) return null;

            var mcElem = depends.get("minecraft");
            if (mcElem.isJsonPrimitive()) {
                return matchesFabricRange(targetMc, mcElem.getAsString());
            } else if (mcElem.isJsonArray()) {
                // Array in fabric.mod.json depends is OR across elements
                boolean anyMatch = false;
                for (var el : mcElem.getAsJsonArray()) {
                    if (el.isJsonPrimitive() && matchesFabricRange(targetMc, el.getAsString())) {
                        anyMatch = true;
                        break;
                    }
                }
                return anyMatch;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static boolean matchesFabricRange(String targetMc, String rangeExpr) {
        if (rangeExpr == null || rangeExpr.isBlank() || "*".equals(rangeExpr.trim())) return true;
        // Space-separated predicates in Fabric semver are ANDed together (e.g. ">=1.21 <1.22")
        String[] parts = rangeExpr.trim().split("\\s+");
        int[] target = parseMcVersion(targetMc);
        if (target == null) return true;
        for (String rawPart : parts) {
            if (rawPart.isEmpty()) continue;
            if (!matchesSinglePredicate(target, rawPart)) return false;
        }
        return true;
    }

    private static boolean matchesSinglePredicate(int[] target, String pred) {
        if ("*".equals(pred)) return true;
        if (pred.startsWith(">=")) {
            int[] v = parseMcVersion(pred.substring(2));
            return v == null || compareMc(target, v) >= 0;
        }
        if (pred.startsWith("<=")) {
            int[] v = parseMcVersion(pred.substring(2));
            return v == null || compareMc(target, v) <= 0;
        }
        if (pred.startsWith(">")) {
            int[] v = parseMcVersion(pred.substring(1));
            return v == null || compareMc(target, v) > 0;
        }
        if (pred.startsWith("<")) {
            int[] v = parseMcVersion(pred.substring(1));
            return v == null || compareMc(target, v) < 0;
        }
        if (pred.startsWith("~") || pred.startsWith("^")) {
            String base = pred.substring(1);
            int[] v = parseMcVersion(base);
            if (v == null) return true;
            if (pred.startsWith("~")) {
                return target[0] == v[0] && target[1] == v[1] && target[2] >= v[2];
            }
            return target[0] == v[0] && compareMc(target, v) >= 0;
        }
        String clean = pred.startsWith("=") ? pred.substring(1) : pred;
        if (clean.endsWith(".x") || clean.endsWith(".*")) {
            String prefix = clean.substring(0, clean.length() - 2);
            int[] v = parseMcVersion(prefix);
            if (v == null) return true;
            int dots = prefix.length() - prefix.replace(".", "").length();
            if (dots == 1) return target[0] == v[0] && target[1] == v[1];
            return target[0] == v[0];
        }
        int[] v = parseMcVersion(clean);
        return v == null || compareMc(target, v) == 0;
    }

    private static int[] parseMcVersion(String s) {
        if (s == null) return null;
        String clean = s.trim();
        int dash = clean.indexOf('-');
        if (dash >= 0) clean = clean.substring(0, dash);
        int plus = clean.indexOf('+');
        if (plus >= 0) clean = clean.substring(0, plus);
        String[] toks = clean.split("\\.");
        if (toks.length < 2) return null;
        try {
            int maj = Integer.parseInt(toks[0]);
            int min = Integer.parseInt(toks[1]);
            int pat = toks.length >= 3 && !toks[2].equalsIgnoreCase("x") && !toks[2].equals("*")
                    ? Integer.parseInt(toks[2]) : 0;
            return new int[]{maj, min, pat};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int compareMc(int[] a, int[] b) {
        if (a[0] != b[0]) return Integer.compare(a[0], b[0]);
        if (a[1] != b[1]) return Integer.compare(a[1], b[1]);
        return Integer.compare(a[2], b[2]);
    }
}
