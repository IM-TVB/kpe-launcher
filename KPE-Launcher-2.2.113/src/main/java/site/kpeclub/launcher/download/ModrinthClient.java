package site.kpeclub.launcher.download;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import site.kpeclub.launcher.model.ModSearchResult;
import site.kpeclub.launcher.util.LauncherConfig;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Talks to Modrinth's v2 API to search for individual mods and download specific mod files
 * directly into .minecraft/mods — independent of the modpack importer, for people who just
 * want to add one or two mods rather than a whole pack.
 *
 * https://docs.modrinth.com/api/
 * Modrinth requires a real, identifying User-Agent on every request or it may block the call.
 */
public class ModrinthClient {

    private static final String API_BASE = "https://api.modrinth.com/v2";

    public record ModFile(String projectId, String versionId, String versionNumber, String fileName,
                           String downloadUrl, String sha1, long size, List<String> gameVersions, List<String> loaders,
                           List<String> requiredDeps) {}

    /** Searches Modrinth for mods matching the query, optionally filtered to a Minecraft
     *  version and loader (pass null for either to skip that filter). */
    public List<ModSearchResult> search(String query, String minecraftVersion, String loader) throws IOException, InterruptedException {
        return search(query, minecraftVersion, loader, null);
    }

    /** Like search, with an optional Modrinth category (e.g. "optimization", "utility").
     *  An empty query lists the most downloaded mods — so the page is never empty. */
    public List<ModSearchResult> search(String query, String minecraftVersion, String loader, String category) throws IOException, InterruptedException {
        return searchProjects("mod", query, minecraftVersion, loader, category);
    }

    /** Searches Modrinth for Fabric modpacks (.mrpack), optionally filtered by Minecraft version and category. */
    public List<ModSearchResult> searchModpacks(String query, String minecraftVersion, String category) throws IOException, InterruptedException {
        return searchModpacks(query, minecraftVersion, "fabric", category);
    }

    /** Searches Modrinth for modpacks (.mrpack) across any loader (pass null/blank loader for all loaders). */
    public List<ModSearchResult> searchModpacks(String query, String minecraftVersion, String loader, String category) throws IOException, InterruptedException {
        return searchProjects("modpack", query, minecraftVersion, loader, category);
    }

    /** Searches Modrinth for resource packs (.zip), optionally filtered by Minecraft version and category. */
    public List<ModSearchResult> searchResourcePacks(String query, String minecraftVersion, String category) throws IOException, InterruptedException {
        return searchProjects("resourcepack", query, minecraftVersion, null, category);
    }

    private List<ModSearchResult> searchProjects(String projectType, String query, String minecraftVersion, String loader, String category) throws IOException, InterruptedException {
        StringBuilder facets = new StringBuilder("[[\"project_type:").append(projectType).append("\"]");
        if (loader != null && !loader.isBlank()) facets.append(",[\"loaders:").append(loader.toLowerCase()).append("\"]");
        if (minecraftVersion != null && !minecraftVersion.isBlank()) facets.append(",[\"versions:").append(minecraftVersion).append("\"]");
        if (category != null && !category.isBlank()) facets.append(",[\"categories:").append(category).append("\"]");
        facets.append("]");

        boolean browse = query == null || query.isBlank();
        String url = API_BASE + "/search?query=" + URLEncoder.encode(browse ? "" : query, StandardCharsets.UTF_8) +
                "&facets=" + URLEncoder.encode(facets.toString(), StandardCharsets.UTF_8) +
                "&index=" + (browse ? "downloads" : "relevance") + "&limit=30";

        JsonObject response = fetchJson(url);
        JsonArray hits = response.getAsJsonArray("hits");

        List<ModSearchResult> results = new ArrayList<>();
        for (int i = 0; i < hits.size(); i++) {
            JsonObject hit = hits.get(i).getAsJsonObject();
            results.add(new ModSearchResult(
                    hit.get("project_id").getAsString(),
                    hit.has("slug") ? hit.get("slug").getAsString() : hit.get("project_id").getAsString(),
                    hit.get("title").getAsString(),
                    hit.has("description") ? hit.get("description").getAsString() : "",
                    hit.has("author") ? hit.get("author").getAsString() : "",
                    hit.has("downloads") ? hit.get("downloads").getAsLong() : 0,
                    hit.has("icon_url") && !hit.get("icon_url").isJsonNull() ? hit.get("icon_url").getAsString() : null
            ));
        }
        return results;
    }

    /** Lists downloadable files for a project, optionally filtered to a Minecraft version + loader.
     *  Returns newest first (Modrinth's own ordering). */
    public List<ModFile> listVersions(String projectId, String minecraftVersion, String loader) throws IOException, InterruptedException {
        site.kpeclub.launcher.util.Safe.requireSafeId(projectId, "Modrinth project ID");
        String encodedProject = URLEncoder.encode(projectId, StandardCharsets.UTF_8).replace("+", "%20");
        StringBuilder url = new StringBuilder(API_BASE + "/project/" + encodedProject + "/version");
        List<String> queryParts = new ArrayList<>();
        if (minecraftVersion != null && !minecraftVersion.isBlank()) {
            queryParts.add("game_versions=" + URLEncoder.encode("[\"" + minecraftVersion.trim() + "\"]", StandardCharsets.UTF_8));
        }
        if (loader != null && !loader.isBlank()) {
            queryParts.add("loaders=" + URLEncoder.encode("[\"" + loader.trim().toLowerCase(java.util.Locale.ROOT) + "\"]", StandardCharsets.UTF_8));
        }
        if (!queryParts.isEmpty()) {
            url.append("?").append(String.join("&", queryParts));
        }

        JsonArray versions = JsonParser.parseString(
                site.kpeclub.launcher.util.FileDownloader.getString(url.toString())).getAsJsonArray();

        List<ModFile> files = new ArrayList<>();
        for (int i = 0; i < versions.size(); i++) {
            JsonObject version = versions.get(i).getAsJsonObject();
            JsonArray fileArray = version.getAsJsonArray("files");
            if (fileArray.isEmpty()) continue;

            // Prefer the file marked primary, otherwise take the first one.
            JsonObject file = fileArray.get(0).getAsJsonObject();
            for (int f = 0; f < fileArray.size(); f++) {
                JsonObject candidate = fileArray.get(f).getAsJsonObject();
                if (candidate.has("primary") && candidate.get("primary").getAsBoolean()) {
                    file = candidate;
                    break;
                }
            }

            List<String> gameVersions = new ArrayList<>();
            if (version.has("game_versions")) {
                for (var gv : version.getAsJsonArray("game_versions")) gameVersions.add(gv.getAsString());
            }
            List<String> loaders = new ArrayList<>();
            if (version.has("loaders")) {
                for (var l : version.getAsJsonArray("loaders")) loaders.add(l.getAsString());
            }

            String sha1 = null;
            if (file.has("hashes") && file.getAsJsonObject("hashes").has("sha1")) {
                sha1 = file.getAsJsonObject("hashes").get("sha1").getAsString();
            }

            String resolvedProjectId = version.has("project_id") && !version.get("project_id").isJsonNull()
                    ? version.get("project_id").getAsString() : projectId;

            files.add(new ModFile(
                    resolvedProjectId,
                    version.get("id").getAsString(),
                    version.has("version_number") ? version.get("version_number").getAsString() : "",
                    file.get("filename").getAsString(),
                    file.get("url").getAsString(),
                    sha1,
                    file.has("size") ? file.get("size").getAsLong() : 0,
                    gameVersions,
                    loaders,
                    requiredDeps(version)
            ));
        }
        return files;
    }

    /** Downloads the given file directly into .minecraft/mods. */
    public Path downloadModFile(ModFile file) throws IOException, InterruptedException {
        return downloadModFile(file, LauncherConfig.GAME_DIR.resolve("mods"));
    }

    /** Downloads the given file directly into {@code targetModsDir} (defaulting to .minecraft/mods if null). */
    public Path downloadModFile(ModFile file, Path targetModsDir) throws IOException, InterruptedException {
        Path modsDir = (targetModsDir != null) ? targetModsDir : LauncherConfig.GAME_DIR.resolve("mods");
        Files.createDirectories(modsDir);
        String fn = file.fileName();
        if (fn == null || !fn.toLowerCase().endsWith(".jar") || fn.contains("/") || fn.contains("\\")) {
            throw new IOException("Refusing a mod file with an unsafe name: " + fn);
        }
        if (!site.kpeclub.launcher.util.Safe.isTrustedFileHost(file.downloadUrl())) {
            throw new IOException("Refusing to download from an untrusted address.");
        }
        if (file.sha1() == null || file.sha1().isBlank()) {
            throw new IOException("This mod file has no checksum, so it cannot be verified.");
        }
        Path dest = site.kpeclub.launcher.util.Safe.resolveInside(modsDir, fn);

        site.kpeclub.launcher.util.FileDownloader.fetch(file.downloadUrl(), dest, file.sha1(), file.size(), redirectUrl -> {
            if (!site.kpeclub.launcher.util.Safe.isTrustedFileHost(redirectUrl)) {
                throw new SecurityException("Redirected to untrusted mod host: " + redirectUrl);
            }
        });
        return dest;
    }

    /** Downloads the given resource pack (.zip) directly into .minecraft/resourcepacks with host and SHA-1 verification. */
    public Path downloadResourcePackFile(ModFile file) throws IOException, InterruptedException {
        Path rpDir = site.kpeclub.launcher.util.ContentScanner.resourcePacksDir();
        Files.createDirectories(rpDir);
        String fn = file.fileName();
        if (fn == null || !fn.toLowerCase(java.util.Locale.ROOT).endsWith(".zip") || fn.contains("/") || fn.contains("\\") || fn.contains("..")) {
            throw new IOException("Refusing a resource pack file with an unsafe name: " + fn);
        }
        if (!site.kpeclub.launcher.util.Safe.isTrustedFileHost(file.downloadUrl())) {
            throw new IOException("Refusing to download resource pack from an untrusted address.");
        }
        if (file.sha1() == null || file.sha1().isBlank()) {
            throw new IOException("This resource pack file has no checksum, so it cannot be verified.");
        }
        Path dest = site.kpeclub.launcher.util.Safe.resolveInside(rpDir, fn);

        site.kpeclub.launcher.util.FileDownloader.fetch(file.downloadUrl(), dest, file.sha1(), file.size(), redirectUrl -> {
            if (!site.kpeclub.launcher.util.Safe.isTrustedFileHost(redirectUrl)) {
                throw new SecurityException("Redirected to untrusted resource pack host: " + redirectUrl);
            }
        });
        return dest;
    }

    /** Downloads a Modrinth .mrpack file into .kpelauncher/cache/modpacks/ with host and SHA-1 verification. */
    public Path downloadModpackFile(ModFile file) throws IOException, InterruptedException {
        Path cacheDir = LauncherConfig.ROOT_DIR.resolve("cache").resolve("modpacks");
        Files.createDirectories(cacheDir);
        String fn = file.fileName();
        if (fn == null || !fn.toLowerCase().endsWith(".mrpack") || fn.contains("/") || fn.contains("\\") || fn.contains("..")) {
            throw new IOException("Refusing a modpack file with an unsafe name: " + fn);
        }
        if (!site.kpeclub.launcher.util.Safe.isTrustedFileHost(file.downloadUrl())) {
            throw new IOException("Refusing to download modpack from an untrusted address.");
        }
        if (file.sha1() == null || file.sha1().isBlank()) {
            throw new IOException("This modpack file has no checksum, so it cannot be verified.");
        }
        Path dest = site.kpeclub.launcher.util.Safe.resolveInside(cacheDir, fn);
        site.kpeclub.launcher.util.FileDownloader.fetch(file.downloadUrl(), dest, file.sha1(), file.size(), redirectUrl -> {
            if (!site.kpeclub.launcher.util.Safe.isTrustedFileHost(redirectUrl)) {
                throw new SecurityException("Redirected to untrusted modpack host: " + redirectUrl);
            }
        });
        return dest;
    }

    /** Project ids this file needs (e.g. Fabric API), so we can install them too. */
    private static List<String> requiredDeps(JsonObject version) {
        List<String> deps = new ArrayList<>();
        if (!version.has("dependencies")) return deps;
        for (var d : version.getAsJsonArray("dependencies")) {
            JsonObject o = d.getAsJsonObject();
            if (o.has("dependency_type") && "required".equals(o.get("dependency_type").getAsString())
                    && o.has("project_id") && !o.get("project_id").isJsonNull()) {
                deps.add(o.get("project_id").getAsString());
            }
        }
        return deps;
    }

    private JsonObject fetchJson(String url) throws IOException, InterruptedException {
        return JsonParser.parseString(site.kpeclub.launcher.util.FileDownloader.getString(url)).getAsJsonObject();
    }
}
