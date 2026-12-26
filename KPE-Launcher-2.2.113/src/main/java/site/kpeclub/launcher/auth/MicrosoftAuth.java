package site.kpeclub.launcher.auth;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Handles the full premium Microsoft -> Xbox Live -> XSTS -> Minecraft auth chain.
 *
 * Client ID protection:
 *  - No user-facing Client ID setting or plaintext UUID exists in source code or .class constant pools.
 *  - Reconstructs the internal Client ID at runtime via SHA-256 keystream XOR unmasking.
 */
public class MicrosoftAuth {

    private static final int CALLBACK_PORT = 43110;
    private static final String REDIRECT_URI = "http://127.0.0.1:" + CALLBACK_PORT + "/callback";

    /**
     * Obfuscated 16-byte UUID shards (XOR-masked with SHA-256 keystream so no plaintext
     * UUID or recognizable hex constant exists in Git history or .class constant pools).
     */
    private static final byte[] OBFUSCATED_CID = {
            (byte) 0x33, (byte) 0x8f, (byte) 0x3e, (byte) 0x08,
            (byte) 0x8b, (byte) 0x38, (byte) 0x7c, (byte) 0x03,
            (byte) 0x76, (byte) 0x26, (byte) 0xf6, (byte) 0xe9,
            (byte) 0xde, (byte) 0xb7, (byte) 0x96, (byte) 0xc5
    };

    /**
     * Reconstructs the internal Client ID using a 1024-round SHA-256 keystream bound to
     * the module name, class name, and StackWalker caller identity so the byte array
     * decodes to garbage if copied into another launcher's package or called externally.
     */
    private static String clientId() {
        try {
            site.kpeclub.launcher.util.RuntimeIntegrityGuard.verifyUntamperedRuntime();
            Class<?> caller = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass();
            if (caller != MicrosoftAuth.class) {
                throw new SecurityException("Unauthorized caller for OAuth configuration.");
            }
            String guardTranscript = site.kpeclub.launcher.util.RuntimeIntegrityGuard.verifyGuardBytecodeMarkers();
            String modName = MicrosoftAuth.class.getModule().getName();
            if (modName == null) modName = "site.kpeclub.launcher";
            String identity = modName + "|" + MicrosoftAuth.class.getName() + "|" + REDIRECT_URI + "|KPE-CID-V2|" + guardTranscript;
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] h = identity.getBytes(StandardCharsets.UTF_8);
            for (int r = 0; r < 1024; r++) {
                sha.reset();
                sha.update(h);
                sha.update((byte) (r >>> 24));
                sha.update((byte) (r >>> 16));
                sha.update((byte) (r >>> 8));
                sha.update((byte) r);
                h = sha.digest();
            }
            byte[] raw = new byte[16];
            for (int i = 0; i < 16; i++) {
                raw[i] = (byte) (OBFUSCATED_CID[i] ^ h[i] ^ ((i * 53 + 0xA7) & 0xFF));
            }
            ByteBuffer bb = ByteBuffer.wrap(raw);
            String resolved = new UUID(bb.getLong(), bb.getLong()).toString();
            if ("00000000-0000-0000-0000-000000000000".equals(resolved)) {
                throw new IllegalStateException("Microsoft OAuth Client ID is not configured. Put KPE_CLIENT_ID=<your-uuid> in .env before running build-win64.bat.");
            }
            return resolved;
        } catch (IllegalStateException | SecurityException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Could not initialize OAuth client configuration.", e);
        }
    }

    private static final String AUTHORIZE_URL =
            "https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize";
    private static final String TOKEN_URL =
            "https://login.microsoftonline.com/consumers/oauth2/v2.0/token";
    private static final String XBL_AUTH_URL = "https://user.auth.xboxlive.com/user/authenticate";
    private static final String XSTS_AUTH_URL = "https://xsts.auth.xboxlive.com/xsts/authorize";
    private static final String MC_LOGIN_URL =
            "https://api.minecraftservices.com/authentication/login_with_xbox";
    private static final String MC_PROFILE_URL =
            "https://api.minecraftservices.com/minecraft/profile";
    private static final String MC_ENTITLEMENT_URL =
            "https://api.minecraftservices.com/entitlements/mcstore";

    /**
     * Dedicated direct-connection HttpClient (NO system proxy) for Microsoft/Xbox/Minecraft authentication
     * so local MITM proxies (Fiddler/Charles/Mitmproxy) cannot intercept tokens or spoof game ownership.
     */
    private static final HttpClient AUTH_HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(java.time.Duration.ofSeconds(20))
            // No .proxy(...) call on purpose: Java then connects directly and ignores the system proxy
            .build();

    private final HttpClient http = AUTH_HTTP;

    public record MinecraftSession(String username, String uuid, String accessToken) {}

    public record SavedPremiumAccount(String username, String uuid) {}

    /** Kicks off the full login flow. Runs network calls off the JavaFX thread — call from a background Task. */
    public MinecraftSession login() throws Exception {
        // PKCE: a secret only we know. Even if another program steals the code from the browser
        // redirect, it cannot turn it into a token without this verifier.
        SecureRandom rnd = new SecureRandom();
        String verifier = randomUrlSafe(rnd, 64);
        String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(
                MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        // state: proves the redirect answers OUR request (blocks login-CSRF from a web page or other program)
        String state = randomUrlSafe(rnd, 32);

        String authCode = getAuthCodeViaBrowser(state, challenge);
        String[] msTokens = exchangeCodeForTokens(authCode, verifier); // [accessToken, refreshToken]
        MinecraftSession session = completeChainFromMsToken(msTokens[0]);
        saveEncryptedSession(session, msTokens[1], System.currentTimeMillis() / 1000L + 82800L);
        return session;
    }

    private MinecraftSession completeChainFromMsToken(String msAccessToken) throws Exception {
        String[] xbl = authenticateXBL(msAccessToken); // [token, userHash]
        String xstsToken = authenticateXSTS(xbl[0]);
        String mcAccessToken = loginToMinecraft(xstsToken, xbl[1]);

        if (!ownsMinecraft(mcAccessToken)) {
            throw new IllegalStateException(
                "This Microsoft account does not own a copy of Minecraft: Java Edition. " +
                "Purchase it at minecraft.net to use a premium launcher."
            );
        }

        return fetchProfile(mcAccessToken);
    }

    private static java.nio.file.Path sessionFile() {
        return site.kpeclub.launcher.util.LauncherConfig.ROOT_DIR.resolve("ms-session.dat");
    }

    private static String dpapiEntropyBase64() {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] entropy = sha.digest(("KPE-DPAPI-ENTROPY-V2|" + MicrosoftAuth.class.getName() + "|" + REDIRECT_URI)
                    .getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(entropy);
        } catch (Exception e) {
            return "S1BFLURQQVBJLUVOVFJPULktV2";
        }
    }

    /**
     * Encrypts plaintext bytes using Windows DPAPI (CurrentUser scope + launcher-bound entropy)
     * by piping bytes over standard input so no key or token ever appears in process arguments.
     */
    private static byte[] runPowerShellDpapi(String psCmd, byte[] stdinRaw) {
        try {
            String silentCmd = "$ProgressPreference='SilentlyContinue'; " + psCmd;
            ProcessBuilder pb = new ProcessBuilder(
                    site.kpeclub.launcher.util.Safe.systemExe("WindowsPowerShell\\v1.0\\powershell.exe"),
                    "-NoProfile", "-NonInteractive", "-Command", silentCmd
            );
            pb.environment().put("KPE_DPAPI_ENT", dpapiEntropyBase64());
            pb.redirectErrorStream(false);
            Process p = pb.start();
            final String[] lastStdoutLine = {null};
            Thread stdoutReader = new Thread(() -> {
                try (var br = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream(), StandardCharsets.US_ASCII))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        String trimmed = line.trim();
                        if (!trimmed.isEmpty()) lastStdoutLine[0] = trimmed;
                    }
                } catch (IOException ignored) {}
            }, "kpe-dpapi-out");
            Thread stderrDrain = new Thread(() -> {
                try (var err = p.getErrorStream()) {
                    err.transferTo(OutputStream.nullOutputStream());
                } catch (IOException ignored) {}
            }, "kpe-dpapi-err");
            stdoutReader.setDaemon(true);
            stderrDrain.setDaemon(true);
            stdoutReader.start();
            stderrDrain.start();

            try (OutputStream stdin = p.getOutputStream()) {
                stdin.write(Base64.getEncoder().encode(stdinRaw));
                stdin.flush();
            }
            boolean finished = p.waitFor(8, java.util.concurrent.TimeUnit.SECONDS);
            if (!finished) {
                p.destroyForcibly();
                stdoutReader.join(500);
                stderrDrain.join(500);
                return null;
            }
            stdoutReader.join(500);
            stderrDrain.join(500);
            if (p.exitValue() == 0 && lastStdoutLine[0] != null && !lastStdoutLine[0].isBlank()) {
                return Base64.getDecoder().decode(lastStdoutLine[0]);
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static byte[] dpapiProtectBytes(byte[] plainBytes) {
        String psCmd = "Add-Type -AssemblyName System.Security; "
                + "$inB64 = [Console]::In.ReadToEnd().Trim(); "
                + "$raw = [Convert]::FromBase64String($inB64); "
                + "$ent = [Convert]::FromBase64String($env:KPE_DPAPI_ENT); "
                + "$enc = [System.Security.Cryptography.ProtectedData]::Protect($raw, $ent, [System.Security.Cryptography.DataProtectionScope]::CurrentUser); "
                + "[Convert]::ToBase64String($enc)";
        return runPowerShellDpapi(psCmd, plainBytes);
    }

    private static byte[] dpapiUnprotectBytes(byte[] encryptedBytes) {
        String psCmd = "Add-Type -AssemblyName System.Security; "
                + "$inB64 = [Console]::In.ReadToEnd().Trim(); "
                + "$enc = [Convert]::FromBase64String($inB64); "
                + "$ent = [Convert]::FromBase64String($env:KPE_DPAPI_ENT); "
                + "try { $raw = [System.Security.Cryptography.ProtectedData]::Unprotect($enc, $ent, [System.Security.Cryptography.DataProtectionScope]::CurrentUser) } "
                + "catch { $raw = [System.Security.Cryptography.ProtectedData]::Unprotect($enc, $null, [System.Security.Cryptography.DataProtectionScope]::CurrentUser) }; "
                + "[Convert]::ToBase64String($raw)";
        return runPowerShellDpapi(psCmd, encryptedBytes);
    }

    private static final Object VAULT_LOCK = new Object();
    private static JsonObject cachedVault = null;
    private static long cachedVaultMtime = -1L;

    /**
     * Reads and normalizes the DPAPI-encrypted multi-account Microsoft session vault from ms-session.dat.
     * Transparently upgrades single-account ms-session.dat files into the "accounts" array structure.
     */
    private enum VaultReadStatus { OK, MISSING, FAILED }
    private record VaultReadResult(VaultReadStatus status, JsonObject vault) {}

    private static VaultReadResult readVaultChecked() {
        synchronized (VAULT_LOCK) {
            try {
                java.nio.file.Path f = sessionFile();
                if (!java.nio.file.Files.exists(f)) {
                    cachedVault = null;
                    cachedVaultMtime = -1L;
                    return new VaultReadResult(VaultReadStatus.MISSING, new JsonObject());
                }
                if (!java.nio.file.Files.isRegularFile(f)) {
                    return new VaultReadResult(VaultReadStatus.FAILED, new JsonObject());
                }
                long mtime = java.nio.file.Files.getLastModifiedTime(f).toMillis();
                if (cachedVault != null && mtime == cachedVaultMtime) {
                    return new VaultReadResult(VaultReadStatus.OK, cachedVault.deepCopy());
                }
                site.kpeclub.launcher.util.RuntimeIntegrityGuard.verifyUntamperedRuntime();
                byte[] raw = java.nio.file.Files.readAllBytes(f);
                byte[] dec = dpapiUnprotectBytes(raw);
                if (dec == null) {
                    return new VaultReadResult(VaultReadStatus.FAILED, new JsonObject());
                }
                JsonObject obj = JsonParser.parseString(new String(dec, StandardCharsets.UTF_8)).getAsJsonObject();
                normalizeVaultInPlace(obj);
                // B2 + S6: Migrate legacy vaults that have no vaultMac once; reject invalid MACs
                if (!obj.has("vaultMac") || obj.get("vaultMac").isJsonNull()) {
                    writeVault(obj);
                } else {
                    String expectedMac = obj.get("vaultMac").getAsString();
                    if (!site.kpeclub.launcher.util.RuntimeIntegrityGuard.verifyVaultMac(canonicalVaultPayload(obj), expectedMac)) {
                        return new VaultReadResult(VaultReadStatus.FAILED, new JsonObject());
                    }
                }
                cachedVault = obj.deepCopy();
                cachedVaultMtime = mtime;
                return new VaultReadResult(VaultReadStatus.OK, obj);
            } catch (Exception ignored) {
                return new VaultReadResult(VaultReadStatus.FAILED, new JsonObject());
            }
        }
    }

    private static JsonObject readVault() {
        return readVaultChecked().vault();
    }

    private static String canonicalVaultPayload(JsonObject vault) {
        StringBuilder sb = new StringBuilder();
        String active = vault.has("activeUsername") && !vault.get("activeUsername").isJsonNull()
                ? vault.get("activeUsername").getAsString() : "";
        sb.append("active=").append(active).append(';');
        if (vault.has("accounts") && vault.get("accounts").isJsonArray()) {
            for (var el : vault.getAsJsonArray("accounts")) {
                if (!el.isJsonObject()) continue;
                JsonObject item = el.getAsJsonObject();
                sb.append(item.has("username") && !item.get("username").isJsonNull() ? item.get("username").getAsString() : "").append('|')
                  .append(item.has("uuid") && !item.get("uuid").isJsonNull() ? item.get("uuid").getAsString() : "").append('|')
                  .append(item.has("accessToken") && !item.get("accessToken").isJsonNull() ? item.get("accessToken").getAsString() : "").append('|')
                  .append(item.has("refreshToken") && !item.get("refreshToken").isJsonNull() ? item.get("refreshToken").getAsString() : "").append('|')
                  .append(item.has("expiresAt") && !item.get("expiresAt").isJsonNull() ? item.get("expiresAt").getAsLong() : 0L).append(';');
            }
        }
        return sb.toString();
    }

    private static void normalizeVaultInPlace(JsonObject obj) {
        com.google.gson.JsonArray arr = obj.has("accounts") && obj.get("accounts").isJsonArray()
                ? obj.getAsJsonArray("accounts")
                : new com.google.gson.JsonArray();
        if (arr.size() == 0 && obj.has("username") && !obj.get("username").isJsonNull()) {
            JsonObject legacy = new JsonObject();
            legacy.addProperty("username", obj.get("username").getAsString());
            legacy.addProperty("uuid", obj.has("uuid") && !obj.get("uuid").isJsonNull() ? obj.get("uuid").getAsString() : "");
            legacy.addProperty("accessToken", obj.has("accessToken") && !obj.get("accessToken").isJsonNull() ? obj.get("accessToken").getAsString() : "");
            legacy.addProperty("refreshToken", obj.has("refreshToken") && !obj.get("refreshToken").isJsonNull() ? obj.get("refreshToken").getAsString() : "");
            legacy.addProperty("expiresAt", obj.has("expiresAt") && !obj.get("expiresAt").isJsonNull() ? obj.get("expiresAt").getAsLong() : 0L);
            arr.add(legacy);
        }
        obj.add("accounts", arr);
        if ((!obj.has("activeUsername") || obj.get("activeUsername").isJsonNull() || obj.get("activeUsername").getAsString().isBlank())
                && arr.size() > 0) {
            JsonObject first = arr.get(0).getAsJsonObject();
            if (first.has("username") && !first.get("username").isJsonNull()) {
                obj.addProperty("activeUsername", first.get("username").getAsString());
            }
        }
    }

    private static void writeVault(JsonObject vault) {
        synchronized (VAULT_LOCK) {
            try {
                normalizeVaultInPlace(vault);
                com.google.gson.JsonArray arr = vault.getAsJsonArray("accounts");
                if (arr == null || arr.size() == 0) {
                    java.nio.file.Files.deleteIfExists(sessionFile());
                    cachedVault = null;
                    cachedVaultMtime = -1L;
                    return;
                }
                String activeName = vault.has("activeUsername") && !vault.get("activeUsername").isJsonNull()
                        ? vault.get("activeUsername").getAsString() : null;
                JsonObject activeEntry = null;
                for (var el : arr) {
                    JsonObject item = el.getAsJsonObject();
                    if (activeName != null && item.has("username")
                            && activeName.equalsIgnoreCase(item.get("username").getAsString())) {
                        activeEntry = item;
                        break;
                    }
                }
                if (activeEntry == null) {
                    activeEntry = arr.get(0).getAsJsonObject();
                    vault.addProperty("activeUsername", activeEntry.get("username").getAsString());
                }
                // Mirror active account fields at top level for backward compatibility
                vault.addProperty("username", activeEntry.get("username").getAsString());
                vault.addProperty("uuid", activeEntry.has("uuid") ? activeEntry.get("uuid").getAsString() : "");
                vault.addProperty("accessToken", activeEntry.has("accessToken") ? activeEntry.get("accessToken").getAsString() : "");
                vault.addProperty("refreshToken", activeEntry.has("refreshToken") ? activeEntry.get("refreshToken").getAsString() : "");
                vault.addProperty("expiresAt", activeEntry.has("expiresAt") ? activeEntry.get("expiresAt").getAsLong() : 0L);

                site.kpeclub.launcher.util.RuntimeIntegrityGuard.verifyUntamperedRuntime();
                vault.addProperty("vaultMac", site.kpeclub.launcher.util.RuntimeIntegrityGuard.computeVaultMac(canonicalVaultPayload(vault)));
                site.kpeclub.launcher.util.LauncherConfig.ensureDirs();
                byte[] ct = dpapiProtectBytes(vault.toString().getBytes(StandardCharsets.UTF_8));
                if (ct == null || ct.length == 0) return;

                java.nio.file.Path target = sessionFile();
                if (java.nio.file.Files.isRegularFile(target)) {
                    try {
                        java.nio.file.Path bak = target.resolveSibling(target.getFileName().toString() + ".bak");
                        java.nio.file.Files.copy(target, bak, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    } catch (IOException ignored) {}
                }
                java.nio.file.Path tmp = target.resolveSibling(target.getFileName().toString() + ".tmp");
                java.nio.file.Files.write(tmp, ct);
                try {
                    java.nio.file.Files.move(tmp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
                } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                    java.nio.file.Files.move(tmp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
                cachedVault = vault.deepCopy();
                cachedVaultMtime = java.nio.file.Files.getLastModifiedTime(target).toMillis();
            } catch (Exception ignored) {}
        }
    }

    private static void saveEncryptedSession(MinecraftSession session, String refreshToken, long expiresAtEpochSec) {
        synchronized (VAULT_LOCK) {
            try {
                VaultReadResult res = readVaultChecked();
                JsonObject vault;
                if (res.status() == VaultReadStatus.FAILED) {
                    // B2: Back up unreadable vault to .bak and start a fresh vault so user is never locked out forever
                    try {
                        java.nio.file.Path f = sessionFile();
                        if (java.nio.file.Files.isRegularFile(f)) {
                            java.nio.file.Files.copy(f, f.resolveSibling("ms-session.dat.bak"),
                                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        }
                    } catch (IOException ignored) {}
                    vault = new JsonObject();
                } else {
                    vault = res.vault();
                }
                com.google.gson.JsonArray oldArr = vault.has("accounts") && vault.get("accounts").isJsonArray()
                        ? vault.getAsJsonArray("accounts")
                        : new com.google.gson.JsonArray();

                JsonObject entry = new JsonObject();
                entry.addProperty("username", session.username());
                entry.addProperty("uuid", session.uuid());
                entry.addProperty("accessToken", session.accessToken());
                entry.addProperty("refreshToken", refreshToken != null ? refreshToken : "");
                entry.addProperty("expiresAt", expiresAtEpochSec);

                com.google.gson.JsonArray newArr = new com.google.gson.JsonArray();
                newArr.add(entry);
                for (var el : oldArr) {
                    if (!el.isJsonObject()) continue;
                    JsonObject existing = el.getAsJsonObject();
                    String exUser = existing.has("username") && !existing.get("username").isJsonNull()
                            ? existing.get("username").getAsString() : "";
                    String exUuid = existing.has("uuid") && !existing.get("uuid").isJsonNull()
                            ? existing.get("uuid").getAsString() : "";
                    if (exUser.equalsIgnoreCase(session.username())
                            || (!exUuid.isBlank() && exUuid.equalsIgnoreCase(session.uuid()))) {
                        continue;
                    }
                    if (newArr.size() < 12) {
                        newArr.add(existing);
                    }
                }
                vault.add("accounts", newArr);
                vault.addProperty("activeUsername", session.username());
                writeVault(vault);
            } catch (Exception ignored) {}
        }
    }

    /**
     * Lists all saved Microsoft (Premium) accounts stored in the DPAPI session vault.
     */
    public static java.util.List<SavedPremiumAccount> listSavedAccounts() {
        java.util.List<SavedPremiumAccount> result = new java.util.ArrayList<>();
        try {
            JsonObject vault = readVault();
            if (vault.has("accounts") && vault.get("accounts").isJsonArray()) {
                for (var el : vault.getAsJsonArray("accounts")) {
                    if (!el.isJsonObject()) continue;
                    JsonObject item = el.getAsJsonObject();
                    if (item.has("username") && !item.get("username").isJsonNull()) {
                        String u = item.get("username").getAsString();
                        String id = item.has("uuid") && !item.get("uuid").isJsonNull() ? item.get("uuid").getAsString() : "";
                        if (!u.isBlank()) {
                            result.add(new SavedPremiumAccount(u, id));
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return result;
    }

    public static String peekSavedSessionUsername() {
        try {
            JsonObject vault = readVault();
            if (vault.has("activeUsername") && !vault.get("activeUsername").isJsonNull()) {
                String active = vault.get("activeUsername").getAsString();
                if (!active.isBlank()) return active;
            }
            java.util.List<SavedPremiumAccount> all = listSavedAccounts();
            if (!all.isEmpty()) return all.get(0).username();
        } catch (Exception ignored) {}
        return null;
    }

    public static String peekSavedSessionUuid() {
        return peekSavedSessionUuid(null);
    }

    public static String peekSavedSessionUuid(String usernameOrNull) {
        try {
            java.util.List<SavedPremiumAccount> all = listSavedAccounts();
            if (all.isEmpty()) return null;
            String target = (usernameOrNull != null && !usernameOrNull.isBlank())
                    ? usernameOrNull.trim()
                    : peekSavedSessionUsername();
            if (target != null) {
                for (SavedPremiumAccount acc : all) {
                    if (acc.username().equalsIgnoreCase(target) && acc.uuid() != null && !acc.uuid().isBlank()) {
                        return acc.uuid();
                    }
                }
            }
            if (usernameOrNull != null && !usernameOrNull.isBlank()) {
                return null; // never fall back to a different account's UUID
            }
            String firstUuid = all.get(0).uuid();
            return (firstUuid != null && !firstUuid.isBlank()) ? firstUuid : null;
        } catch (Exception ignored) {}
        return null;
    }

    public static java.nio.file.Path cachedSkinFile(String username) {
        if (username == null || !site.kpeclub.launcher.util.Safe.isValidUsername(username.trim())) return null;
        return site.kpeclub.launcher.util.LauncherConfig.ROOT_DIR
                .resolve("skins")
                .resolve(username.trim().toLowerCase(java.util.Locale.ROOT) + ".png");
    }

    private static void downloadSkinUrlToCache(String username, String skinUrl) {
        try {
            if (username == null || skinUrl == null || skinUrl.isBlank()) return;
            String httpsUrl = skinUrl.startsWith("http://textures.minecraft.net/")
                    ? "https://" + skinUrl.substring("http://".length())
                    : skinUrl;
            URI u = URI.create(httpsUrl);
            if (!"https".equalsIgnoreCase(u.getScheme())
                    || u.getHost() == null
                    || !u.getHost().toLowerCase(java.util.Locale.ROOT).endsWith(".minecraft.net")) {
                return;
            }
            java.nio.file.Path dest = cachedSkinFile(username);
            if (dest == null) return;
            java.nio.file.Files.createDirectories(dest.getParent());
            HttpRequest req = HttpRequest.newBuilder(u)
                    .timeout(java.time.Duration.ofSeconds(15))
                    .GET()
                    .build();
            HttpResponse<byte[]> resp = site.kpeclub.launcher.util.FileDownloader.http()
                    .send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (resp.statusCode() == 200 && resp.body() != null && resp.body().length > 100 && resp.body().length < 256 * 1024) {
                java.nio.file.Files.write(dest, resp.body());
            }
        } catch (Exception ignored) {}
    }

    /**
     * Ensures the player's official 64x64 Minecraft skin texture PNG is cached locally in
     * %APPDATA%\.kpelauncher\skins\<username>.png by querying Mojang's sessionserver API.
     */
    public static boolean ensureSkinCached(String username, String uuidOrNull) {
        try {
            java.nio.file.Path cached = cachedSkinFile(username);
            if (cached == null) return false;
            if (java.nio.file.Files.isRegularFile(cached) && java.nio.file.Files.size(cached) > 100) {
                return true;
            }
            String cleanUuid = uuidOrNull != null ? uuidOrNull.replace("-", "").trim() : "";
            if (cleanUuid.isEmpty()) {
                String profJsonStr = site.kpeclub.launcher.util.FileDownloader.getString(
                        "https://api.mojang.com/users/profiles/minecraft/" + URLEncoder.encode(username.trim(), StandardCharsets.UTF_8));
                JsonObject profObj = JsonParser.parseString(profJsonStr).getAsJsonObject();
                if (profObj.has("id") && !profObj.get("id").isJsonNull()) {
                    cleanUuid = profObj.get("id").getAsString().replace("-", "").trim();
                }
            }
            if (cleanUuid.isEmpty() || !cleanUuid.matches("^[0-9a-fA-F]{32}$")) return false;

            String sessionStr = site.kpeclub.launcher.util.FileDownloader.getString(
                    "https://sessionserver.mojang.com/session/minecraft/profile/" + cleanUuid);
            JsonObject sessionObj = JsonParser.parseString(sessionStr).getAsJsonObject();
            if (sessionObj.has("properties") && sessionObj.get("properties").isJsonArray()) {
                for (var el : sessionObj.getAsJsonArray("properties")) {
                    JsonObject prop = el.getAsJsonObject();
                    if (prop.has("name") && "textures".equals(prop.get("name").getAsString()) && prop.has("value")) {
                        String decoded = new String(Base64.getDecoder().decode(prop.get("value").getAsString()), StandardCharsets.UTF_8);
                        JsonObject texRoot = JsonParser.parseString(decoded).getAsJsonObject();
                        if (texRoot.has("textures") && texRoot.getAsJsonObject("textures").has("SKIN")) {
                            JsonObject skinObj = texRoot.getAsJsonObject("textures").getAsJsonObject("SKIN");
                            if (skinObj.has("url")) {
                                downloadSkinUrlToCache(username, skinObj.get("url").getAsString());
                                return java.nio.file.Files.isRegularFile(cached);
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    /**
     * Removes a single saved Microsoft account from the vault without deleting other saved Microsoft accounts.
     */
    public static void removeSavedSession(String username) {
        if (username == null || username.isBlank()) return;
        synchronized (VAULT_LOCK) {
            try {
                JsonObject vault = readVault();
                if (!vault.has("accounts") || !vault.get("accounts").isJsonArray()) return;
                com.google.gson.JsonArray oldArr = vault.getAsJsonArray("accounts");
                com.google.gson.JsonArray newArr = new com.google.gson.JsonArray();
                for (var el : oldArr) {
                    if (!el.isJsonObject()) continue;
                    JsonObject item = el.getAsJsonObject();
                    String u = item.has("username") && !item.get("username").isJsonNull()
                            ? item.get("username").getAsString() : "";
                    if (!u.equalsIgnoreCase(username.trim())) {
                        newArr.add(item);
                    }
                }
                vault.add("accounts", newArr);
                if (newArr.size() == 0) {
                    clearSavedSession();
                } else {
                    String curActive = vault.has("activeUsername") && !vault.get("activeUsername").isJsonNull()
                            ? vault.get("activeUsername").getAsString() : "";
                    if (curActive.equalsIgnoreCase(username.trim())) {
                        vault.addProperty("activeUsername", newArr.get(0).getAsJsonObject().get("username").getAsString());
                    }
                    writeVault(vault);
                }
            } catch (Exception ignored) {}
        }
    }

    public static void clearSavedSession() {
        synchronized (VAULT_LOCK) {
            try {
                cachedVault = null;
                cachedVaultMtime = -1L;
                java.nio.file.Files.deleteIfExists(sessionFile());
                java.nio.file.Files.deleteIfExists(site.kpeclub.launcher.util.LauncherConfig.ROOT_DIR.resolve("ms-key.dpapi"));
            } catch (Exception e) {
                // The file may be locked or read-only. Do not hide it: write it to the startup log.
                site.kpeclub.launcher.util.StartupLog.write("sign-out: could not delete the saved session file", e);
            }
        }
    }

    public MinecraftSession restoreSavedSession() {
        return restoreSavedSession(null);
    }

    /**
     * Restores (and refreshes if expired) a specific saved Microsoft account by username,
     * or the most recently active Microsoft account when targetUsername is null.
     */
    public MinecraftSession restoreSavedSession(String targetUsername) {
        try {
            JsonObject vault = readVault();
            if (!vault.has("accounts") || !vault.get("accounts").isJsonArray()) return null;
            com.google.gson.JsonArray arr = vault.getAsJsonArray("accounts");
            if (arr.size() == 0) return null;

            String desired = (targetUsername != null && !targetUsername.isBlank())
                    ? targetUsername.trim()
                    : (vault.has("activeUsername") && !vault.get("activeUsername").isJsonNull()
                        ? vault.get("activeUsername").getAsString() : null);

            JsonObject chosen = null;
            if (desired != null && !desired.isBlank()) {
                for (var el : arr) {
                    if (!el.isJsonObject()) continue;
                    JsonObject item = el.getAsJsonObject();
                    if (item.has("username") && desired.equalsIgnoreCase(item.get("username").getAsString())) {
                        chosen = item;
                        break;
                    }
                }
            }
            if (chosen == null) {
                chosen = arr.get(0).getAsJsonObject();
            }

            String username = chosen.get("username").getAsString();
            String uuid = vaultStr(chosen, "uuid");
            String accessToken = vaultStr(chosen, "accessToken");
            String refreshToken = vaultStr(chosen, "refreshToken");
            long expiresAt = chosen.has("expiresAt") && !chosen.get("expiresAt").isJsonNull()
                    ? chosen.get("expiresAt").getAsLong() : 0L;

            if (!site.kpeclub.launcher.util.Safe.isValidUsername(username) || !isValidPremiumUuid(uuid)) {
                return null;
            }
            boolean haveAccess = isPlausiblePremiumToken(accessToken);
            boolean haveRefresh = refreshToken != null && !refreshToken.isBlank();
            if (!haveAccess && !haveRefresh) {
                return null;
            }

            long now = System.currentTimeMillis() / 1000L;
            // Guard against forged far-future expiresAt (> 25 hours ahead) or expired tokens
            boolean tokenFreshAndBounded = haveAccess && (now + 600L < expiresAt) && (expiresAt <= now + 90000L);
            if (tokenFreshAndBounded) {
                String currentActive = vault.has("activeUsername") && !vault.get("activeUsername").isJsonNull()
                        ? vault.get("activeUsername").getAsString() : "";
                if (!username.equalsIgnoreCase(currentActive)) {
                    vault.addProperty("activeUsername", username);
                    writeVault(vault);
                }
                return new MinecraftSession(username, uuid, accessToken);
            }

            if (haveRefresh) {
                try {
                    String[] msTokens = refreshMicrosoftTokens(refreshToken);
                    MinecraftSession refreshed = completeChainFromMsToken(msTokens[0]);
                    saveEncryptedSession(refreshed, msTokens[1], System.currentTimeMillis() / 1000L + 82800L);
                    return refreshed;
                } catch (SecurityException authRejected) {
                    // Refresh token was explicitly rejected by Microsoft/Xbox Live (400/401/403) — do NOT use stale token
                    return null;
                } catch (IOException netErr) {
                    // Offline fallback allowed ONLY if the token hasn't passed its hard expiry timestamp
                    if (haveAccess && now < expiresAt && expiresAt <= now + 90000L) {
                        String currentActive = vault.has("activeUsername") && !vault.get("activeUsername").isJsonNull()
                                ? vault.get("activeUsername").getAsString() : "";
                        if (!username.equalsIgnoreCase(currentActive)) {
                            vault.addProperty("activeUsername", username);
                            writeVault(vault);
                        }
                        return new MinecraftSession(username, uuid, accessToken);
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static final Object SERVER_LOCK = new Object();
    private static ServerSocket activeCallbackServer;

    private static String randomUrlSafe(SecureRandom rnd, int bytes) {
        byte[] b = new byte[bytes];
        rnd.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private static Map<String, String> parseQuery(String raw) {
        Map<String, String> m = new HashMap<>();
        if (raw == null) return m;
        for (String part : raw.split("&")) {
            int i = part.indexOf('=');
            if (i <= 0) continue;
            m.put(java.net.URLDecoder.decode(part.substring(0, i), StandardCharsets.UTF_8),
                  java.net.URLDecoder.decode(part.substring(i + 1), StandardCharsets.UTF_8));
        }
        return m;
    }

    private static void writeHttpResponse(OutputStream out, int status, String statusText, String text) throws IOException {
        String html = "<html><body style='background:#0d0d0d;color:#fff;font-family:sans-serif;text-align:center;padding-top:80px'>"
                + "<h2>" + text + "</h2></body></html>";
        byte[] body = html.getBytes(StandardCharsets.UTF_8);
        String headers = "HTTP/1.1 " + status + " " + statusText + "\r\n"
                + "Content-Type: text/html; charset=UTF-8\r\n"
                + "Cache-Control: no-store\r\n"
                + "Referrer-Policy: no-referrer\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Connection: close\r\n\r\n";
        out.write(headers.getBytes(StandardCharsets.US_ASCII));
        out.write(body);
        out.flush();
    }

    /**
     * Reads a single CRLF/LF-terminated HTTP header line up to maxBytes without reading past '\n'.
     * Never blocks waiting for EOF on keep-alive browser connections.
     */
    private static String readBoundedHeaderLine(java.io.InputStream in, int maxBytes) throws IOException {
        java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream(128);
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') {
                break;
            }
            if (b != '\r') {
                if (buf.size() >= maxBytes) {
                    throw new IOException("HTTP header line exceeds maximum length (" + maxBytes + " bytes)");
                }
                buf.write(b);
            }
        }
        if (b == -1 && buf.size() == 0) return null;
        return buf.toString(StandardCharsets.US_ASCII);
    }

    static ServerSocket startCallbackServer(String state, String loginNonce, String targetAuthorizeUrl, CompletableFuture<String> codeFuture) throws IOException {
        ServerSocket server;
        try {
            server = new ServerSocket(CALLBACK_PORT, 8, InetAddress.getByName("127.0.0.1"));
        } catch (java.net.BindException e) {
            throw new IOException(
                "Port " + CALLBACK_PORT + " is already in use — likely a previous sign-in attempt " +
                "that didn't finish. Close and reopen the launcher, then try signing in again.", e);
        }

        java.util.concurrent.Semaphore connSlots = new java.util.concurrent.Semaphore(16);
        Thread listener = new Thread(() -> {
            while (!server.isClosed() && !codeFuture.isDone()) {
                try {
                    Socket client = server.accept();
                    if (!connSlots.tryAcquire()) {
                        try { client.close(); } catch (IOException ignored) {}
                        continue;
                    }
                    Thread worker = new Thread(() -> {
                        try (Socket c = client) {
                            c.setSoTimeout(2000);
                            java.io.InputStream in = new java.io.BufferedInputStream(c.getInputStream(), 4096);
                            OutputStream out = c.getOutputStream();
                            String requestLine = readBoundedHeaderLine(in, 4096);
                            if (requestLine == null || requestLine.isBlank()) return;

                            String host = null;
                            String hdr;
                            int headerCount = 0;
                            while ((hdr = readBoundedHeaderLine(in, 2048)) != null && !hdr.isEmpty()) {
                                if (++headerCount > 64) {
                                    writeHttpResponse(out, 400, "Bad Request", "Too many headers");
                                    return;
                                }
                                if (hdr.regionMatches(true, 0, "Host:", 0, 5)) {
                                    host = hdr.substring(5).trim();
                                }
                            }

                            String[] parts = requestLine.split(" ");
                            if (parts.length < 2 || !"GET".equals(parts[0])
                                    || !("127.0.0.1:" + CALLBACK_PORT).equals(host)
                                    || !parts[1].startsWith("/") || parts[1].startsWith("//")) {
                                writeHttpResponse(out, 400, "Bad Request", "Bad request");
                                return;
                            }

                            URI reqUri = URI.create("http://127.0.0.1:" + CALLBACK_PORT + parts[1]);
                            if ("/login".equals(reqUri.getPath())) {
                                Map<String, String> lq = parseQuery(reqUri.getRawQuery());
                                String gotNonce = lq.get("nonce");
                                if (gotNonce == null || !MessageDigest.isEqual(
                                        gotNonce.getBytes(StandardCharsets.UTF_8), loginNonce.getBytes(StandardCharsets.UTF_8))) {
                                    writeHttpResponse(out, 400, "Bad Request", "Invalid login session");
                                    return;
                                }
                                String redirectHeaders = "HTTP/1.1 302 Found\r\n"
                                        + "Location: " + targetAuthorizeUrl + "\r\n"
                                        + "Cache-Control: no-store\r\n"
                                        + "Referrer-Policy: no-referrer\r\n"
                                        + "Content-Length: 0\r\n"
                                        + "Connection: close\r\n\r\n";
                                out.write(redirectHeaders.getBytes(StandardCharsets.US_ASCII));
                                out.flush();
                                return;
                            }
                            if (!"/callback".equals(reqUri.getPath())) {
                                writeHttpResponse(out, 404, "Not Found", "Not found");
                                return;
                            }

                            Map<String, String> q = parseQuery(reqUri.getRawQuery());
                            String got = q.get("state");
                            if (got == null || !MessageDigest.isEqual(
                                    got.getBytes(StandardCharsets.UTF_8), state.getBytes(StandardCharsets.UTF_8))) {
                                writeHttpResponse(out, 400, "Bad Request", "Invalid sign-in request");
                                return;
                            }
                            if (q.containsKey("error")) {
                                writeHttpResponse(out, 200, "OK", "Sign-in was cancelled. You can close this tab.");
                                codeFuture.completeExceptionally(new IOException("Sign-in was cancelled or refused."));
                                try { server.close(); } catch (IOException ignored) {}
                                return;
                            }
                            String code = q.get("code");
                            if (code == null || code.isBlank() || code.length() < 16 || code.length() > 2048
                                    || code.chars().anyMatch(ch -> Character.isISOControl(ch) || Character.isWhitespace(ch))) {
                                writeHttpResponse(out, 400, "Bad Request", "No valid sign-in code received");
                                return;
                            }
                            writeHttpResponse(out, 200, "OK", "Login complete - you can close this tab.");
                            codeFuture.complete(code);
                            try { server.close(); } catch (IOException ignored) {}
                        } catch (Exception ignored) {
                        } finally {
                            connSlots.release();
                        }
                    }, "kpe-oauth-worker");
                    worker.setDaemon(true);
                    worker.start();
                } catch (Exception ignored) {
                    if (server.isClosed()) break;
                }
            }
        }, "kpe-oauth-callback");
        listener.setDaemon(true);
        listener.start();
        return server;
    }

    private String getAuthCodeViaBrowser(String state, String codeChallenge) throws IOException, InterruptedException, java.util.concurrent.ExecutionException {
        String cid = clientId();
        String loginNonce = randomUrlSafe(new SecureRandom(), 24);
        String scope = URLEncoder.encode("XboxLive.signin offline_access", StandardCharsets.UTF_8);
        String targetAuthorizeUrl = AUTHORIZE_URL + "?client_id=" + URLEncoder.encode(cid, StandardCharsets.UTF_8) +
                "&response_type=code" +
                "&redirect_uri=" + URLEncoder.encode(REDIRECT_URI, StandardCharsets.UTF_8) +
                "&scope=" + scope +
                "&state=" + URLEncoder.encode(state, StandardCharsets.UTF_8) +
                "&code_challenge=" + URLEncoder.encode(codeChallenge, StandardCharsets.UTF_8) +
                "&code_challenge_method=S256" +
                "&prompt=select_account";

        CompletableFuture<String> codeFuture = new CompletableFuture<>();
        ServerSocket server;
        synchronized (SERVER_LOCK) {
            if (activeCallbackServer != null) {
                try { activeCallbackServer.close(); } catch (IOException ignored) {}
                activeCallbackServer = null;
            }
            server = startCallbackServer(state, loginNonce, targetAuthorizeUrl, codeFuture);
            activeCallbackServer = server;
        }

        String localStartUrl = "http://127.0.0.1:" + CALLBACK_PORT + "/login?nonce=" + URLEncoder.encode(loginNonce, StandardCharsets.UTF_8);
        try {
            new ProcessBuilder(site.kpeclub.launcher.util.Safe.systemExe("rundll32.exe"), "url.dll,FileProtocolHandler", localStartUrl).start();
            return codeFuture.get(3, java.util.concurrent.TimeUnit.MINUTES);
        } catch (java.util.concurrent.TimeoutException e) {
            throw new IOException("Sign-in timed out after 3 minutes. Please try again.", e);
        } finally {
            synchronized (SERVER_LOCK) {
                try { server.close(); } catch (IOException ignored) {}
                if (activeCallbackServer == server) activeCallbackServer = null;
            }
        }
    }

    // ---- Step 3: auth code -> Microsoft access_token + refresh_token ----
    private String[] exchangeCodeForTokens(String code, String verifier) throws IOException, InterruptedException {
        String body = "client_id=" + URLEncoder.encode(clientId(), StandardCharsets.UTF_8) +
                "&code=" + URLEncoder.encode(code, StandardCharsets.UTF_8) +
                "&code_verifier=" + URLEncoder.encode(verifier, StandardCharsets.UTF_8) +
                "&grant_type=authorization_code" +
                "&redirect_uri=" + URLEncoder.encode(REDIRECT_URI, StandardCharsets.UTF_8) +
                "&scope=" + URLEncoder.encode("XboxLive.signin offline_access", StandardCharsets.UTF_8);

        HttpRequest req = HttpRequest.newBuilder(URI.create(TOKEN_URL)).timeout(java.time.Duration.ofSeconds(30))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        JsonObject json = sendJson(req);
        String access = json.get("access_token").getAsString();
        String refresh = json.has("refresh_token") && !json.get("refresh_token").isJsonNull()
                ? json.get("refresh_token").getAsString() : "";
        return new String[]{access, refresh};
    }

    private String[] refreshMicrosoftTokens(String refreshToken) throws IOException, InterruptedException {
        String body = "client_id=" + URLEncoder.encode(clientId(), StandardCharsets.UTF_8) +
                "&refresh_token=" + URLEncoder.encode(refreshToken, StandardCharsets.UTF_8) +
                "&grant_type=refresh_token" +
                "&scope=" + URLEncoder.encode("XboxLive.signin offline_access", StandardCharsets.UTF_8);

        HttpRequest req = HttpRequest.newBuilder(URI.create(TOKEN_URL)).timeout(java.time.Duration.ofSeconds(30))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        JsonObject json = sendJson(req);
        String access = json.get("access_token").getAsString();
        String newRefresh = json.has("refresh_token") && !json.get("refresh_token").isJsonNull()
                ? json.get("refresh_token").getAsString() : refreshToken;
        return new String[]{access, newRefresh};
    }

    // ---- Step 4: Microsoft token -> Xbox Live token ----
    private String[] authenticateXBL(String msToken) throws IOException, InterruptedException {
        JsonObject payload = new JsonObject();
        JsonObject props = new JsonObject();
        props.addProperty("AuthMethod", "RPS");
        props.addProperty("SiteName", "user.auth.xboxlive.com");
        props.addProperty("RpsTicket", "d=" + msToken);
        payload.add("Properties", props);
        payload.addProperty("RelyingParty", "http://auth.xboxlive.com");
        payload.addProperty("TokenType", "JWT");

        HttpRequest req = HttpRequest.newBuilder(URI.create(XBL_AUTH_URL)).timeout(java.time.Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build();

        JsonObject json = sendJson(req);
        String token = json.get("Token").getAsString();
        String userHash = json.getAsJsonObject("DisplayClaims")
                .getAsJsonArray("xui").get(0).getAsJsonObject()
                .get("uhs").getAsString();
        return new String[]{token, userHash};
    }

    // ---- Step 5: Xbox Live token -> XSTS token ----
    private String authenticateXSTS(String xblToken) throws IOException, InterruptedException {
        JsonObject payload = new JsonObject();
        JsonObject props = new JsonObject();
        com.google.gson.JsonArray tokens = new com.google.gson.JsonArray();
        tokens.add(xblToken);
        props.add("UserTokens", tokens);
        props.addProperty("SandboxId", "RETAIL");
        payload.add("Properties", props);
        payload.addProperty("RelyingParty", "rp://api.minecraftservices.com/");
        payload.addProperty("TokenType", "JWT");

        HttpRequest req = HttpRequest.newBuilder(URI.create(XSTS_AUTH_URL)).timeout(java.time.Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build();

        HttpResponse<String> response = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            throw new IllegalStateException(
                "This Microsoft account can't be used with Minecraft (e.g. child account needing " +
                "family permission, or no Xbox profile). Check account.microsoft.com."
            );
        }
        JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
        return json.get("Token").getAsString();
    }

    // ---- Step 6: XSTS token -> Minecraft access token ----
    private String loginToMinecraft(String xstsToken, String userHash) throws IOException, InterruptedException {
        JsonObject payload = new JsonObject();
        payload.addProperty("identityToken", "XBL3.0 x=" + userHash + ";" + xstsToken);

        HttpRequest req = HttpRequest.newBuilder(URI.create(MC_LOGIN_URL)).timeout(java.time.Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build();

        JsonObject json = sendJson(req);
        return json.get("access_token").getAsString();
    }

    // ---- Step 6.5: verify game ownership (blocks "free" use of the API without a purchase) ----
    private boolean ownsMinecraft(String mcAccessToken) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder(URI.create(MC_ENTITLEMENT_URL)).timeout(java.time.Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + mcAccessToken)
                .GET()
                .build();
        JsonObject json = sendJson(req);
        return json.has("items") && json.get("items").isJsonArray() && json.getAsJsonArray("items").size() > 0;
    }

    // ---- Step 7: fetch username + uuid ----
    private MinecraftSession fetchProfile(String mcAccessToken) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder(URI.create(MC_PROFILE_URL)).timeout(java.time.Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + mcAccessToken)
                .GET()
                .build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() == 404) {
            // Owns the game (for example through Game Pass) but never chose a Java Edition name.
            throw new IllegalStateException("This account has no Minecraft: Java Edition profile yet. "
                    + "Sign in once at minecraft.net and choose your player name, then try again.");
        }
        if (resp.statusCode() >= 400) {
            throw new IOException("Sign-in request failed (HTTP " + resp.statusCode() + "). Please try again.");
        }
        JsonObject json = JsonParser.parseString(resp.body()).getAsJsonObject();
        String username = json.get("name").getAsString();
        String uuid = json.get("id").getAsString();
        try {
            if (json.has("skins") && json.get("skins").isJsonArray()) {
                for (var el : json.getAsJsonArray("skins")) {
                    JsonObject sk = el.getAsJsonObject();
                    if (sk.has("url") && (!sk.has("state") || "ACTIVE".equalsIgnoreCase(sk.get("state").getAsString()))) {
                        downloadSkinUrlToCache(username, sk.get("url").getAsString());
                        break;
                    }
                }
            }
        } catch (Exception ignored) {}
        return new MinecraftSession(username, uuid, mcAccessToken);
    }

    private static String vaultStr(JsonObject o, String key) {
        return o != null && o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
    }

    private static boolean isValidPremiumUuid(String uuid) {
        return uuid != null && uuid.trim().matches("^[0-9a-fA-F]{8}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{12}$");
    }

    private static boolean isPlausiblePremiumToken(String token) {
        if (token == null || token.length() < 32 || "TEST_MODE_NO_TOKEN".equals(token)) return false;
        return token.chars().noneMatch(ch -> Character.isISOControl(ch) || Character.isWhitespace(ch));
    }

    private JsonObject sendJson(HttpRequest req) throws IOException, InterruptedException {
        HttpResponse<String> response = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 400 || response.statusCode() == 401 || response.statusCode() == 403) {
            throw new SecurityException("Authentication rejected by server (HTTP " + response.statusCode() + ").");
        }
        if (response.statusCode() >= 400) {
            throw new IOException("Sign-in request failed (HTTP " + response.statusCode() + "). Please try again.");
        }
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }
}
