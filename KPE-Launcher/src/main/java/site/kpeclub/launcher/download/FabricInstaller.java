package site.kpeclub.launcher.download;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import site.kpeclub.launcher.util.FileDownloader;
import site.kpeclub.launcher.util.LauncherConfig;
import site.kpeclub.launcher.util.Safe;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Multi-loader metadata and installer helper supporting:
 *  - Fabric   (https://meta.fabricmc.net/v2)
 *  - Quilt    (https://meta.quiltmc.org/v3)
 *  - NeoForge (https://maven.neoforged.net)
 *  - Forge    (https://files.minecraftforge.net & https://maven.minecraftforge.net)
 *  - OptiFine (local .minecraft/versions profiles & OptiFine installer JARs)
 */
public class FabricInstaller {

    private static final String FABRIC_META_BASE = "https://meta.fabricmc.net/v2";
    private static final String QUILT_META_BASE = "https://meta.quiltmc.org/v3";
    private static final String FORGE_PROMOS_URL = "https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json";
    private static final String NEOFORGE_VERSIONS_URL = "https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge";
    private static final java.util.Map<String, String> PINNED_OPTIFINE_SHA256 = java.util.Map.of(
            "1.12.2_HD_U_G5", "d4147e134b08e3170b1a91f17fb5f0226780c17597180d5e6cf0c2d5e8c26d1c"
    );

    private final HttpClient http = FileDownloader.http();

    public record FabricLoaderVersion(String version, boolean stable) {}

    /** Lists available Fabric loader versions compatible with the given Minecraft version. */
    public List<FabricLoaderVersion> fetchLoaderVersions(String minecraftVersion) throws IOException, InterruptedException {
        Safe.requireSafeId(minecraftVersion, "Minecraft version");
        String encodedMc = URLEncoder.encode(minecraftVersion, StandardCharsets.UTF_8).replace("+", "%20");
        String url = FABRIC_META_BASE + "/versions/loader/" + encodedMc;
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("User-Agent", "KPEClubLauncher/" + site.kpeclub.launcher.download.LauncherUpdater.CURRENT_VERSION)
                .GET().build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() >= 400) {
            throw new IOException("Fabric has no loader builds for Minecraft " + minecraftVersion);
        }
        JsonArray arr = JsonParser.parseString(resp.body()).getAsJsonArray();
        List<FabricLoaderVersion> result = new ArrayList<>();
        for (int i = 0; i < arr.size(); i++) {
            JsonObject entry = arr.get(i).getAsJsonObject();
            JsonObject loader = entry.getAsJsonObject("loader");
            result.add(new FabricLoaderVersion(
                    loader.get("version").getAsString(),
                    !loader.has("stable") || loader.get("stable").getAsBoolean()
            ));
        }
        return result;
    }

    /** Lists available Quilt loader versions compatible with the given Minecraft version. */
    public List<FabricLoaderVersion> fetchQuiltLoaderVersions(String minecraftVersion) throws IOException, InterruptedException {
        Safe.requireSafeId(minecraftVersion, "Minecraft version");
        String encodedMc = URLEncoder.encode(minecraftVersion, StandardCharsets.UTF_8).replace("+", "%20");
        String url = QUILT_META_BASE + "/versions/loader/" + encodedMc;
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("User-Agent", "KPEClubLauncher/" + site.kpeclub.launcher.download.LauncherUpdater.CURRENT_VERSION)
                .GET().build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() >= 400) {
            throw new IOException("Quilt has no loader builds for Minecraft " + minecraftVersion);
        }
        JsonArray arr = JsonParser.parseString(resp.body()).getAsJsonArray();
        List<FabricLoaderVersion> result = new ArrayList<>();
        for (int i = 0; i < arr.size(); i++) {
            JsonObject entry = arr.get(i).getAsJsonObject();
            JsonObject loader = entry.getAsJsonObject("loader");
            String ver = loader.get("version").getAsString();
            boolean stable = !ver.contains("-");
            result.add(new FabricLoaderVersion(ver, stable));
        }
        return result;
    }

    /** Lists available Forge build versions for a given Minecraft version from promotions_slim.json. */
    public List<FabricLoaderVersion> fetchForgeLoaderVersions(String minecraftVersion) throws IOException, InterruptedException {
        Safe.requireSafeId(minecraftVersion, "Minecraft version");
        String body = FileDownloader.getString(FORGE_PROMOS_URL);
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        JsonObject promos = root.getAsJsonObject("promos");
        Set<String> seen = new LinkedHashSet<>();
        List<FabricLoaderVersion> result = new ArrayList<>();
        String recKey = minecraftVersion + "-recommended";
        String latKey = minecraftVersion + "-latest";
        if (promos != null) {
            if (promos.has(recKey) && !promos.get(recKey).isJsonNull()) {
                String v = promos.get(recKey).getAsString().trim();
                if (!v.isEmpty() && seen.add(v)) {
                    result.add(new FabricLoaderVersion(v, true));
                }
            }
            if (promos.has(latKey) && !promos.get(latKey).isJsonNull()) {
                String v = promos.get(latKey).getAsString().trim();
                if (!v.isEmpty() && seen.add(v)) {
                    result.add(new FabricLoaderVersion(v, result.isEmpty()));
                }
            }
        }
        return result;
    }

    /**
     * Lists available NeoForge versions for a given Minecraft version (1.20.2+).
     * NeoForge version numbering: MC 1.20.4 -> "20.4.*", MC 1.21 -> "21.0.*", MC 1.21.1 -> "21.1.*".
     */
    public List<FabricLoaderVersion> fetchNeoForgeLoaderVersions(String minecraftVersion) throws IOException, InterruptedException {
        Safe.requireSafeId(minecraftVersion, "Minecraft version");
        if (!minecraftVersion.startsWith("1.")) return List.of();
        String rest = minecraftVersion.substring(2);
        String prefix = rest.contains(".") ? rest + "." : rest + ".0.";

        String body = FileDownloader.getString(NEOFORGE_VERSIONS_URL);
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        if (!root.has("versions") || !root.get("versions").isJsonArray()) return List.of();

        List<String> matched = new ArrayList<>();
        for (JsonElement el : root.getAsJsonArray("versions")) {
            String v = el.getAsString();
            if (v.startsWith(prefix)) {
                matched.add(v);
            }
        }
        List<FabricLoaderVersion> result = new ArrayList<>();
        for (int i = matched.size() - 1; i >= 0 && result.size() < 25; i--) {
            String v = matched.get(i);
            result.add(new FabricLoaderVersion(v, !v.contains("-beta") && !v.contains("-alpha")));
        }
        return result;
    }

    /**
     * Lists available OptiFine versions for a given Minecraft version by scraping optifine.net/downloads
     * (with BMCLAPI JSON fallback). Returns versions like "HD_U_I6", "HD_U_G8", "HD_U_M5".
     */
    public List<FabricLoaderVersion> fetchOptiFineLoaderVersions(String minecraftVersion) throws IOException, InterruptedException {
        Safe.requireSafeId(minecraftVersion, "Minecraft version");
        Set<String> seen = new LinkedHashSet<>();
        List<FabricLoaderVersion> result = new ArrayList<>();

        // 1. Primary: scrape official https://optifine.net/downloads for OptiFine_<mc>_HD_U_<ver>.jar
        try {
            String html = FileDownloader.getString("https://optifine.net/downloads");
            String escapedMc = java.util.regex.Pattern.quote(minecraftVersion);
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("(?:preview_)?OptiFine_" + escapedMc + "_(HD_U_[A-Za-z0-9_]+)\\.jar")
                    .matcher(html);
            while (m.find()) {
                String ver = m.group(1);
                String fullMatch = m.group(0);
                boolean stable = !fullMatch.startsWith("preview_");
                if (seen.add(ver)) {
                    result.add(new FabricLoaderVersion(ver, stable));
                }
            }
        } catch (Exception ignored) {}

        // 2. Fallback: query BMCLAPI OptiFine index if optifine.net was unreachable
        if (result.isEmpty()) {
            try {
                String jsonStr = FileDownloader.getString("https://bmclapi2.bangbang93.com/optifine/" + URLEncoder.encode(minecraftVersion, StandardCharsets.UTF_8));
                JsonElement parsed = JsonParser.parseString(jsonStr);
                if (parsed.isJsonArray()) {
                    JsonArray arr = parsed.getAsJsonArray();
                    for (int i = arr.size() - 1; i >= 0; i--) {
                        JsonObject o = arr.get(i).getAsJsonObject();
                        String type = o.has("type") ? o.get("type").getAsString() : "HD_U";
                        String patch = o.has("patch") ? o.get("patch").getAsString() : "";
                        if (!patch.isEmpty()) {
                            String ver = type + "_" + patch;
                            boolean stable = !patch.contains("pre") && !patch.contains("alpha");
                            if (seen.add(ver)) {
                                result.add(new FabricLoaderVersion(ver, stable));
                            }
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        return result;
    }

    /**
     * Downloads the official OptiFine JAR for (mcVersion, ofVersion) from optifine.net (or BMCLAPI fallback)
     * and runs optifine.Installer.doInstall(GAME_DIR) headlessly so no GUI click is required.
     */
    public String installOptiFine(String mcVersion, String ofVersion, Path javaExe, Path manualJarOrNull) throws Exception {
        Safe.requireSafeId(mcVersion, "Minecraft version");
        ensureLauncherProfilesJson();

        Path installersDir = LauncherConfig.ROOT_DIR.resolve("installers");
        Files.createDirectories(installersDir);

        Path ofJar = manualJarOrNull;
        if (ofJar == null || !Files.isRegularFile(ofJar)) {
            Safe.requireSafeId(ofVersion, "OptiFine version");
            String fileName = "OptiFine_" + mcVersion + "_" + ofVersion + ".jar";
            String previewName = "preview_" + fileName;
            ofJar = installersDir.resolve(fileName);

            if (!Files.isRegularFile(ofJar) || Files.size(ofJar) < 100_000L) {
                boolean downloaded = false;
                // S3: Only download executable OptiFine JAR from official optifine.net over HTTPS (no unverified mirror fallback)
                for (String candidateFile : List.of(fileName, previewName)) {
                    try {
                        String adHtml = FileDownloader.getString("https://optifine.net/adloadx?f=" + URLEncoder.encode(candidateFile, StandardCharsets.UTF_8));
                        java.util.regex.Matcher m = java.util.regex.Pattern
                                .compile("downloadx\\?f=[^\"'<>\\s]+")
                                .matcher(adHtml);
                        if (m.find()) {
                            String rel = m.group(0).replace("&amp;", "&");
                            if (rel.contains("..") || rel.contains("@")) continue;
                            String dlUrl = "https://optifine.net/" + rel;
                            FileDownloader.fetch(dlUrl, ofJar, null, 0L, Safe::requireTrustedGameUrl);
                            if (Files.isRegularFile(ofJar) && Files.size(ofJar) > 100_000L) {
                                downloaded = true;
                                break;
                            }
                        }
                    } catch (Exception ignored) {}
                }
                if (!downloaded) {
                    throw new SecurityException("Could not download OptiFine " + ofVersion + " for " + mcVersion + " from official optifine.net.");
                }
            }
        }

        String ofKey = mcVersion + "_" + ofVersion;
        String pinnedOfSha256 = PINNED_OPTIFINE_SHA256.get(ofKey);
        if (pinnedOfSha256 != null) {
            String gotOfSha256 = site.kpeclub.launcher.launch.FpsBoost.sha256Hex(ofJar);
            if (!pinnedOfSha256.equalsIgnoreCase(gotOfSha256)) {
                Files.deleteIfExists(ofJar);
                throw new SecurityException("OptiFine JAR failed pinned SHA-256 verification for " + ofKey);
            }
        }
        if (Files.isSymbolicLink(ofJar)) {
            throw new SecurityException("Refusing symbolic link for OptiFine JAR: " + ofJar);
        }
        if (!jarContainsEntry(ofJar, "optifine/Installer.class")) {
            Files.deleteIfExists(ofJar);
            throw new SecurityException("Downloaded OptiFine file is not a valid OptiFine installer JAR.");
        }

        // Run optifine.Installer.doInstall(File) headlessly via a tiny inline helper class or main class
        runHeadlessOptiFineInstaller(ofJar, javaExe, mcVersion, ofVersion);

        String found = findInstalledLoaderVersionId("OptiFine", mcVersion, ofVersion);
        if (found != null) return found;

        throw new IOException("OptiFine installer finished, but could not find the installed OptiFine profile for " + mcVersion);
    }

    private void runHeadlessOptiFineInstaller(Path ofJar, Path javaExe, String mcVersion, String ofVersion) throws Exception {
        // Single-file source launch ("java OfRunner.java") only exists on Java 11+. OptiFine for older
        // Minecraft versions runs on Java 8, so only use it when the chosen Java is 11 or newer.
        site.kpeclub.launcher.util.JavaProbe.Info javaInfo = site.kpeclub.launcher.util.JavaProbe.probe(javaExe);
        int javaMajor = javaInfo != null ? javaInfo.majorVersion() : 8;
        boolean headlessOk = false;
        if (javaMajor >= 11) {
            Path helperDir = LauncherConfig.ROOT_DIR.resolve("installers").resolve("of-helper");
            Files.createDirectories(helperDir);
            Path srcFile = helperDir.resolve("OfRunner.java");
            String code = "import java.io.File;\n"
                    + "import java.lang.reflect.Method;\n"
                    + "public class OfRunner {\n"
                    + "    public static void main(String[] args) throws Exception {\n"
                    + "        Class<?> cls = Class.forName(\"optifine.Installer\");\n"
                    + "        Method m = cls.getDeclaredMethod(\"doInstall\", File.class);\n"
                    + "        m.setAccessible(true);\n"
                    + "        m.invoke(null, new File(args[0]));\n"
                    + "    }\n"
                    + "}\n";
            if (Files.isSymbolicLink(srcFile)) {
                throw new SecurityException("Refusing symbolic link for OfRunner.java: " + srcFile);
            }
            Files.writeString(srcFile, code, StandardCharsets.UTF_8);

            Safe.ProcessResult res = Safe.runProcessWithTimeout(new ProcessBuilder(
                    javaExe.toAbsolutePath().toString(),
                    "-cp",
                    ofJar.toAbsolutePath().toString(),
                    srcFile.toAbsolutePath().toString(),
                    LauncherConfig.GAME_DIR.toAbsolutePath().toString()
            ).directory(LauncherConfig.GAME_DIR.toFile()), 2, TimeUnit.MINUTES);
            headlessOk = !res.timedOut() && res.exitCode() == 0;
        }

        if (!headlessOk && findInstalledLoaderVersionId("OptiFine", mcVersion, ofVersion) == null) {
            // Fallback: run the official OptiFine installer JAR directly (opens its own window if Java < 11).
            Safe.ProcessResult fallback = Safe.runProcessWithTimeout(new ProcessBuilder(
                    javaExe.toAbsolutePath().toString(),
                    "-jar",
                    ofJar.toAbsolutePath().toString()
            ).directory(LauncherConfig.GAME_DIR.toFile()), 3, TimeUnit.MINUTES);
            if (fallback.timedOut()) {
                throw new IOException("OptiFine installer timed out after 3 minutes.");
            }
            if (fallback.exitCode() != 0) {
                throw new IOException("OptiFine installer failed (exit code " + fallback.exitCode() + "): "
                        + tail(fallback.output()));
            }
        }
    }

    private static String tail(String s) {
        if (s == null) return "";
        String t = s.trim();
        return t.length() > 500 ? t.substring(t.length() - 500) : t;
    }

    public JsonObject fetchFabricProfile(String minecraftVersion, String loaderVersion) throws IOException, InterruptedException {
        Safe.requireSafeId(minecraftVersion, "Minecraft version");
        Safe.requireSafeId(loaderVersion, "Fabric loader version");
        String encodedMc = URLEncoder.encode(minecraftVersion, StandardCharsets.UTF_8).replace("+", "%20");
        String encodedLoader = URLEncoder.encode(loaderVersion, StandardCharsets.UTF_8).replace("+", "%20");
        String url = FABRIC_META_BASE + "/versions/loader/" + encodedMc + "/" + encodedLoader + "/profile/json";
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("User-Agent", "KPEClubLauncher/" + site.kpeclub.launcher.download.LauncherUpdater.CURRENT_VERSION)
                .GET().build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() >= 400) {
            throw new IOException("Failed to fetch Fabric profile for " + minecraftVersion + " + loader " + loaderVersion);
        }
        return JsonParser.parseString(resp.body()).getAsJsonObject();
    }

    public JsonObject fetchQuiltProfile(String minecraftVersion, String loaderVersion) throws IOException, InterruptedException {
        Safe.requireSafeId(minecraftVersion, "Minecraft version");
        Safe.requireSafeId(loaderVersion, "Quilt loader version");
        String encodedMc = URLEncoder.encode(minecraftVersion, StandardCharsets.UTF_8).replace("+", "%20");
        String encodedLoader = URLEncoder.encode(loaderVersion, StandardCharsets.UTF_8).replace("+", "%20");
        String url = QUILT_META_BASE + "/versions/loader/" + encodedMc + "/" + encodedLoader + "/profile/json";
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("User-Agent", "KPEClubLauncher/" + site.kpeclub.launcher.download.LauncherUpdater.CURRENT_VERSION)
                .GET().build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() >= 400) {
            throw new IOException("Failed to fetch Quilt profile for " + minecraftVersion + " + loader " + loaderVersion);
        }
        return JsonParser.parseString(resp.body()).getAsJsonObject();
    }

    public JsonObject buildMergedVersionJson(JsonObject vanillaJson, JsonObject fabricProfile) {
        JsonObject merged = vanillaJson.deepCopy();
        merged.addProperty("id", fabricProfile.get("id").getAsString());
        merged.addProperty("mainClass", fabricProfile.get("mainClass").getAsString());
        String parentId = fabricProfile.has("inheritsFrom")
                ? fabricProfile.get("inheritsFrom").getAsString()
                : (vanillaJson.has("id") ? vanillaJson.get("id").getAsString() : null);
        if (parentId != null && !parentId.isBlank()) {
            merged.addProperty("inheritsFrom", parentId);
            merged.addProperty("inheritsFromResolvedParentId", parentId);
        }

        JsonArray combinedLibraries = new JsonArray();
        if (vanillaJson.has("libraries")) combinedLibraries.addAll(vanillaJson.getAsJsonArray("libraries"));
        if (fabricProfile.has("libraries")) combinedLibraries.addAll(fabricProfile.getAsJsonArray("libraries"));
        merged.add("libraries", combinedLibraries);

        if (fabricProfile.has("arguments")) {
            JsonObject fabricArgs = fabricProfile.getAsJsonObject("arguments");
            JsonObject mergedArgs = merged.has("arguments") ? merged.getAsJsonObject("arguments") : new JsonObject();

            if (fabricArgs.has("game")) {
                JsonArray combinedGame = mergedArgs.has("game") ? mergedArgs.getAsJsonArray("game") : new JsonArray();
                combinedGame.addAll(fabricArgs.getAsJsonArray("game"));
                mergedArgs.add("game", combinedGame);
            }
            if (fabricArgs.has("jvm")) {
                JsonArray combinedJvm = mergedArgs.has("jvm") ? mergedArgs.getAsJsonArray("jvm") : new JsonArray();
                combinedJvm.addAll(fabricArgs.getAsJsonArray("jvm"));
                mergedArgs.add("jvm", combinedJvm);
            }
            merged.add("arguments", mergedArgs);
        }
        return merged;
    }

    /**
     * Ensures .minecraft/launcher_profiles.json exists so Forge, NeoForge, and OptiFine
     * installers recognize the .minecraft directory even if the official launcher was never run.
     */
    public static void ensureLauncherProfilesJson() {
        try {
            Files.createDirectories(LauncherConfig.GAME_DIR);
            Path profiles = LauncherConfig.GAME_DIR.resolve("launcher_profiles.json");
            if (!Files.isRegularFile(profiles)) {
                String minimal = "{\n  \"profiles\": {\n    \"KPEClub\": {\n      \"name\": \"KPE Club\",\n      \"type\": \"latest-release\"\n    }\n  },\n  \"version\": 3\n}\n";
                Files.writeString(profiles, minimal, StandardCharsets.UTF_8);
            }
        } catch (IOException ignored) {}
    }

    /**
     * Downloads and executes the official Forge or NeoForge installer JAR (--installClient)
     * and returns the newly installed version ID inside .minecraft/versions/.
     */
    public String installForgeOrNeoForge(String loaderKind, String mcVersion, String loaderVersion, Path javaExe) throws Exception {
        Safe.requireSafeId(mcVersion, "Minecraft version");
        Safe.requireSafeId(loaderVersion, loaderKind + " version");
        ensureLauncherProfilesJson();

        Path installersDir = LauncherConfig.ROOT_DIR.resolve("installers");
        Files.createDirectories(installersDir);

        String installerUrl;
        Path installerJar;
        if ("NeoForge".equalsIgnoreCase(loaderKind)) {
            installerUrl = "https://maven.neoforged.net/releases/net/neoforged/neoforge/"
                    + loaderVersion + "/neoforge-" + loaderVersion + "-installer.jar";
            installerJar = installersDir.resolve("neoforge-" + loaderVersion + "-installer.jar");
        } else {
            String coord = mcVersion + "-" + loaderVersion;
            installerUrl = "https://maven.minecraftforge.net/net/minecraftforge/forge/"
                    + coord + "/forge-" + coord + "-installer.jar";
            installerJar = installersDir.resolve("forge-" + coord + "-installer.jar");
        }

        String expectedSha1 = fetchOptionalMavenSha1(installerUrl + ".sha1");
        if (expectedSha1 == null) {
            throw new SecurityException("Missing required SHA-1 checksum for " + loaderKind + " installer: " + installerUrl);
        }
        FileDownloader.fetch(installerUrl, installerJar, expectedSha1, 0L, Safe::requireTrustedGameUrl);
        if (!jarContainsEntry(installerJar, "install_profile.json")) {
            Files.deleteIfExists(installerJar);
            throw new SecurityException("Downloaded " + loaderKind + " installer JAR is missing install_profile.json.");
        }

        Safe.ProcessResult res = Safe.runProcessWithTimeout(new ProcessBuilder(
                javaExe.toAbsolutePath().toString(),
                "-jar",
                installerJar.toAbsolutePath().toString(),
                "--installClient",
                LauncherConfig.GAME_DIR.toAbsolutePath().toString()
        ).directory(LauncherConfig.GAME_DIR.toFile()), 4, TimeUnit.MINUTES);
        if (res.timedOut()) {
            throw new IOException(loaderKind + " installer timed out after 4 minutes.");
        }
        if (res.exitCode() != 0) {
            throw new IOException(loaderKind + " installer failed (exit code " + res.exitCode() + "): " + tail(res.output()));
        }

        String found = findInstalledLoaderVersionId(loaderKind, mcVersion, loaderVersion);
        if (found != null) return found;

        throw new IOException(loaderKind + " installer finished, but could not find the installed profile for "
                + mcVersion + " (" + loaderVersion + ") in .minecraft/versions/.");
    }

    /**
     * Finds an installed version folder in .minecraft/versions/ matching the given loader type and MC version.
     */
    public static String findInstalledLoaderVersionId(String loaderKind, String mcVersion, String preferredBuild) {
        try {
            if (!Files.isDirectory(LauncherConfig.VERSIONS_DIR)) return null;
            List<String> matches = new ArrayList<>();
            try (var stream = Files.list(LauncherConfig.VERSIONS_DIR)) {
                for (Path dir : stream.filter(Files::isDirectory).toList()) {
                    String id = dir.getFileName().toString();
                    Path jsonPath = dir.resolve(id + ".json");
                    if (!Files.isRegularFile(jsonPath)) continue;
                    String low = id.toLowerCase(Locale.ROOT);
                    String kind = loaderKind.toLowerCase(Locale.ROOT);

                    boolean kindMatch = switch (kind) {
                        case "fabric" -> low.startsWith("fabric-loader-");
                        case "quilt" -> low.startsWith("quilt-loader-");
                        case "neoforge" -> low.contains("neoforge");
                        case "forge" -> low.contains("forge") && !low.contains("neoforge");
                        case "optifine" -> low.contains("optifine");
                        default -> false;
                    };
                    if (!kindMatch) continue;

                    if (mcVersion == null || mcVersion.isBlank()) continue;
                    String parentMc = readInheritsFromOrMc(id, jsonPath);
                    boolean exactMcMatch;
                    if (parentMc != null && !parentMc.equals(id)) {
                        exactMcMatch = mcVersion.equalsIgnoreCase(parentMc);
                    } else {
                        exactMcMatch = hasExactMcToken(id, mcVersion);
                    }
                    if (exactMcMatch) {
                        if (preferredBuild != null && !preferredBuild.isBlank()) {
                            // A specific build was requested: never silently substitute a different one.
                            if (id.equalsIgnoreCase(preferredBuild) || hasExactBuildToken(id, preferredBuild)) {
                                return id;
                            }
                            continue;
                        }
                        matches.add(id);
                    }
                }
            }
            if (!matches.isEmpty()) {
                matches.sort(Comparator.reverseOrder());
                return matches.get(0);
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static String fetchOptionalMavenSha1(String sha1Url) {
        try {
            String raw = FileDownloader.getString(sha1Url).trim();
            if (raw.length() >= 40) {
                String candidate = raw.substring(0, 40);
                if (Safe.isValidSha1Hex(candidate)) {
                    return candidate;
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static boolean jarContainsEntry(Path jarPath, String entryName) {
        if (jarPath == null || !Files.isRegularFile(jarPath)) return false;
        try (java.util.jar.JarFile jf = new java.util.jar.JarFile(jarPath.toFile())) {
            return jf.getEntry(entryName) != null;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean hasExactBuildToken(String id, String build) {
        if (id == null || build == null || build.isBlank()) return false;
        String pattern = "(?<![0-9.])" + java.util.regex.Pattern.quote(build)
                + "(?![0-9A-Za-z.]|[-_](?:pre|beta|alpha))";
        return java.util.regex.Pattern.compile(pattern, java.util.regex.Pattern.CASE_INSENSITIVE).matcher(id).find();
    }

    private static boolean hasExactMcToken(String id, String mcVersion) {
        if (id == null || mcVersion == null || mcVersion.isBlank()) return false;
        String pattern = "(?:^|[-_])" + java.util.regex.Pattern.quote(mcVersion) + "(?:[-_]|$)";
        return java.util.regex.Pattern.compile(pattern, java.util.regex.Pattern.CASE_INSENSITIVE).matcher(id).find();
    }

    private static String readInheritsFromOrMc(String id, Path jsonPath) {
        try {
            JsonObject obj = JsonParser.parseString(Files.readString(jsonPath, StandardCharsets.UTF_8)).getAsJsonObject();
            if (obj.has("inheritsFrom") && !obj.get("inheritsFrom").isJsonNull()) {
                return obj.get("inheritsFrom").getAsString();
            }
        } catch (Exception ignored) {}
        return id;
    }
}
