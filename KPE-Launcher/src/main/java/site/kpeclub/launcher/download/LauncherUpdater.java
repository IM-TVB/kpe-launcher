package site.kpeclub.launcher.download;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import site.kpeclub.launcher.launch.FpsBoost;
import site.kpeclub.launcher.util.FileDownloader;
import site.kpeclub.launcher.util.LauncherConfig;
import site.kpeclub.launcher.util.PlatformInfo;
import site.kpeclub.launcher.util.Safe;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Checks for a newer version of KPE Launcher and downloads + runs the Inno Setup
 * installer in upgrade mode (preserving all player settings, modpacks, mods, and worlds).
 *
 * Expected JSON format at UPDATE_MANIFEST_URL (https://kpeclub.site/launcher/version.json):
 * {
 *   "version": "2.2.111",
 *   "url64": "https://kpeclub.site/launcher/KPE-Launcher-Setup-2.2.111-x64.exe",
 *   "sha256_64": "<64-char-hex-sha256>",
 *   "size64": 45000000,
 *   "url32": "https://kpeclub.site/launcher/KPE-Launcher-Setup-2.2.111-x86.exe",
 *   "sha256_32": "<64-char-hex-sha256>",
 *   "size32": 42000000,
 *   "notes": "Bug fixes and performance improvements."
 * }
 */
public final class LauncherUpdater {

    public static final String CURRENT_VERSION = "2.2.111";
    public static final String UPDATE_MANIFEST_URL = site.kpeclub.launcher.util.AppConfig.UPDATE_MANIFEST_URL;

    public record UpdateInfo(String version, String downloadUrl, String sha256, long size, String notes) {}

    private LauncherUpdater() {}

    /**
     * Checks if a newer launcher version is published at UPDATE_MANIFEST_URL.
     * Requires a valid 64-character hex SHA-256 hash in the manifest.
     */
    public static UpdateInfo checkForUpdate() throws IOException, InterruptedException {
        String raw = FileDownloader.getString(UPDATE_MANIFEST_URL);
        JsonObject json = JsonParser.parseString(raw).getAsJsonObject();
        if (!json.has("version") || json.get("version").isJsonNull()) return null;

        String latestVersion = json.get("version").getAsString().trim();
        if (latestVersion.startsWith("v") || latestVersion.startsWith("V")) {
            latestVersion = latestVersion.substring(1).trim();
        }
        if (compareVersions(latestVersion, CURRENT_VERSION) <= 0) {
            return null; // Already running the latest (or newer) version
        }

        boolean is64 = PlatformInfo.isOs64Bit();
        String urlKey = is64 ? "url64" : "url32";
        String sha256Key = is64 ? "sha256_64" : "sha256_32";
        String sizeKey = is64 ? "size64" : "size32";

        String url = json.has(urlKey) && !json.get(urlKey).isJsonNull()
                ? json.get(urlKey).getAsString()
                : (json.has("url") && !json.get("url").isJsonNull() ? json.get("url").getAsString() : null);
        if (url == null || url.isBlank()) return null;
        requireTrustedUpdateHost(url);

        String sha256 = json.has(sha256Key) && !json.get(sha256Key).isJsonNull()
                ? json.get(sha256Key).getAsString().trim()
                : (json.has("sha256") && !json.get("sha256").isJsonNull() ? json.get("sha256").getAsString().trim() : null);
        if (sha256 == null || !sha256.matches("(?i)^[0-9a-f]{64}$")) {
            throw new SecurityException("Update manifest is missing a required 64-character SHA-256 checksum.");
        }

        long size = json.has(sizeKey) && !json.get(sizeKey).isJsonNull()
                ? json.get(sizeKey).getAsLong() : 0L;
        String notes = json.has("notes") && !json.get("notes").isJsonNull()
                ? json.get("notes").getAsString() : "";

        return new UpdateInfo(latestVersion, url, sha256.toLowerCase(Locale.ROOT), size, notes);
    }

    /**
     * Always fresh-downloads the update installer into %APPDATA%/.kpelauncher/updates/
     * (never shared %TEMP%) and verifies its required SHA-256 checksum.
     */
    public static Path downloadUpdateInstaller(UpdateInfo info,
                                               Consumer<DownloadProgress> progress,
                                               BooleanSupplier cancelled) throws Exception {
        requireTrustedUpdateHost(info.downloadUrl());
        requireSignaturePinConfigured(); // fail before wasting a download
        if (info.sha256() == null || !info.sha256().matches("(?i)^[0-9a-f]{64}$")) {
            throw new SecurityException("Refusing to download update without a required SHA-256 hash.");
        }
        String safeVer = Safe.requireSafeId(info.version(), "update version");
        String archSuffix = PlatformInfo.isOs64Bit() ? "x64" : "x86";
        Path updatesDir = LauncherConfig.ROOT_DIR.resolve("updates");
        Files.createDirectories(updatesDir);
        Path dest = updatesDir.resolve("KPE-Launcher-Setup-" + safeVer + "-" + archSuffix + ".exe");

        // Always delete any pre-existing file so a stale or planted binary is never reused
        Files.deleteIfExists(dest);

        progress.accept(new DownloadProgress(0, Math.max(1L, info.size()), "Downloading update v" + safeVer + "..."));
        if (cancelled.getAsBoolean()) throw new java.util.concurrent.CancellationException("Update cancelled.");

        FileDownloader.fetch(info.downloadUrl(), dest, null, info.size(), LauncherUpdater::requireTrustedUpdateHost);
        String actualSha256 = FpsBoost.sha256Hex(dest);
        if (!info.sha256().equalsIgnoreCase(actualSha256)) {
            Files.deleteIfExists(dest);
            throw new SecurityException("Downloaded update failed SHA-256 verification (expected "
                    + info.sha256() + ", got " + actualSha256 + ").");
        }
        progress.accept(new DownloadProgress(1, 1, "Update verified"));
        return dest;
    }

    // Pinned SHA-1 thumbprint of the KPE Club publisher certificate (populated by sign-installer.ps1 or commercial cert)
    private static final String PINNED_CERT_THUMBPRINT = "0000000000000000000000000000000000000000";

    /**
     * Launches an Inno Setup installer (.exe) to upgrade the existing installation in place.
     * S2: Always verifies the Authenticode digital signature (for both silent and manual updates).
     */
    public static void runInstallerAndExit(Path installerExe, boolean silent) throws IOException {
        if (installerExe == null || Files.isSymbolicLink(installerExe) || !Files.isRegularFile(installerExe)
                || !installerExe.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".exe")) {
            throw new IOException("Invalid installer file: " + installerExe);
        }
        Path normalizedExe = installerExe.toAbsolutePath().normalize();
        if (silent) {
            Path expectedDir = LauncherConfig.ROOT_DIR.resolve("updates").toAbsolutePath().normalize();
            if (!normalizedExe.startsWith(expectedDir)) {
                throw new SecurityException("Auto-update installer must reside inside " + expectedDir);
            }
        }
        if (!hasValidAuthenticodeSignature(normalizedExe)) {
            throw new SecurityException("Refusing to run unsigned or untrusted update installer: "
                    + installerExe.getFileName());
        }
        java.util.List<String> cmd = new java.util.ArrayList<>();
        cmd.add(normalizedExe.toString());
        cmd.add("/CLOSEAPPLICATIONS");
        if (silent) {
            cmd.add("/SILENT");
        }
        new ProcessBuilder(cmd)
                .directory(normalizedExe.getParent().toFile())
                .start();
        javafx.application.Platform.runLater(javafx.application.Platform::exit);
        Thread exitGuard = new Thread(() -> {
            try { Thread.sleep(350L); } catch (InterruptedException ignored) {}
            System.exit(0);
        }, "kpe-update-exit");
        exitGuard.setDaemon(true);
        exitGuard.start();
    }

    private static String activePinnedThumbprint() {
        String configured = site.kpeclub.launcher.util.AppConfig.SIGNING_THUMBPRINT;
        return configured.isEmpty() ? PINNED_CERT_THUMBPRINT.trim() : configured;
    }

    /** The update installer may only be downloaded from KPE Club's own domains (checked again after redirects). */
    private static void requireTrustedUpdateHost(String url) {
        Safe.requireHttps(url);
        String host = java.net.URI.create(url.trim()).getHost().toLowerCase(Locale.ROOT);
        boolean ok = site.kpeclub.launcher.util.AppConfig.isTrustedUpdateHost(host);
        if (!ok) throw new SecurityException("Refusing update download from untrusted host: " + host);
    }

    private static void requireSignaturePinConfigured() {
        String pin = activePinnedThumbprint();
        if (pin.isEmpty() || "0000000000000000000000000000000000000000".equals(pin)) {
            throw new SecurityException("Update installer signature pin is not configured in this build. "
                    + "Please download the latest installer manually from " + site.kpeclub.launcher.util.AppConfig.WEBSITE_URL + ".");
        }
    }

    private static boolean hasValidAuthenticodeSignature(Path exePath) {
        String pinnedThumb = activePinnedThumbprint();
        if (pinnedThumb.isEmpty() || "0000000000000000000000000000000000000000".equals(pinnedThumb)) {
            throw new SecurityException(
                    "Update installer signature pin is not configured in this build. Please download the latest installer manually from " + site.kpeclub.launcher.util.AppConfig.WEBSITE_URL + ".");
        }
        try {
            // B1: Accept Valid OR NotTrusted/UnknownError (self-signed cert not in Root store) ONLY when the
            // embedded Authenticode hash is intact (Status -ne 'HashMismatch') and the thumbprint matches our pin.
            String psCmd = "$ProgressPreference='SilentlyContinue'; "
                    + "$sig = Get-AuthenticodeSignature -LiteralPath $env:KPE_VERIFY_EXE; "
                    + "$pinned = ($env:KPE_PINNED_THUMB -replace '\\s','').ToUpperInvariant(); "
                    + "if ($sig -and $sig.SignerCertificate -and $sig.Status -ne 'HashMismatch' -and $sig.Status -ne 'NotSigned') { "
                    + "  $thumb = ($sig.SignerCertificate.Thumbprint -replace '\\s','').ToUpperInvariant(); "
                    + "  if ($thumb -eq $pinned -and ($sig.Status -eq 'Valid' -or $sig.Status -eq 'UnknownError' -or $sig.Status -eq 'NotTrusted')) { 'VALID_KPE' } else { 'INVALID:' + $sig.Status } "
                    + "} else { 'INVALID:' + $(if ($sig) { $sig.Status } else { 'NONE' }) }";
            ProcessBuilder pb = new ProcessBuilder(
                    Safe.systemExe("WindowsPowerShell\\v1.0\\powershell.exe"),
                    "-NoProfile", "-NonInteractive", "-Command", psCmd
            );
            pb.environment().put("KPE_VERIFY_EXE", exePath.toAbsolutePath().toString());
            pb.environment().put("KPE_PINNED_THUMB", pinnedThumb);
            Safe.ProcessResult res = Safe.runProcessWithTimeout(pb, 10, TimeUnit.SECONDS);
            return !res.timedOut() && res.exitCode() == 0 && "VALID_KPE".equals(res.output().trim());
        } catch (SecurityException se) {
            throw se;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Semantic version comparison where a final release ("2.2.16") is newer than its
     * pre-release ("2.2.16-beta" or "2.2.16-rc1"), while "2.2.16.1" is newer than "2.2.16".
     */
    public static int compareVersions(String a, String b) {
        String[] pa = a.split("[.\\-]"), pb = b.split("[.\\-]");
        for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
            boolean missX = i >= pa.length, missY = i >= pb.length;
            String x = missX ? "" : pa[i], y = missY ? "" : pb[i];
            boolean nx = x.matches("\\d+"), ny = y.matches("\\d+");
            int c;
            if (missX || missY) {
                boolean extraIsNumber = missX ? ny : nx;
                if (extraIsNumber) {
                    long num = parseVersionPart(missX ? y : x);
                    if (num == 0L) continue;
                    c = missX ? -1 : 1;
                } else {
                    c = missX ? 1 : -1;
                }
            } else if (nx && ny) c = Long.compare(parseVersionPart(x), parseVersionPart(y)); else if (nx != ny) {
                c = nx ? 1 : -1;
            } else {
                c = x.compareToIgnoreCase(y);
            }
            if (c != 0) return c;
        }
        return 0;
    }

    private static long parseVersionPart(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return Long.MAX_VALUE;
        }
    }
}
