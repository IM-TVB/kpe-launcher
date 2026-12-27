package site.kpeclub.launcher.launch;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import site.kpeclub.launcher.auth.MicrosoftAuth.MinecraftSession;
import site.kpeclub.launcher.download.GameDownloader;
import site.kpeclub.launcher.download.JreManager;
import site.kpeclub.launcher.model.LauncherSettings;
import site.kpeclub.launcher.util.*;
import site.kpeclub.launcher.util.PlatformInfo.Arch;
import site.kpeclub.launcher.util.LibraryResolver.LibFile;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.*;
import java.util.*;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Builds the Java command line for a downloaded version and starts Minecraft.
 *
 * Works for every era of Minecraft:
 *  - old versions (1.5 - 1.12): "minecraftArguments" text + legacy assets
 *  - new versions (1.13+):      "arguments" with rules
 *  - loaders (Fabric, Forge, OptiFine) through "inheritsFrom"
 * and for both 32-bit and 64-bit Java.
 */
public class GameLauncher {

    private static final int MAX_LOG_LINES = 400;
    /** Output is kept per game, so two games running at once never mix. */
    private static final class GameOutput {
        final Deque<String> lines = new ArrayDeque<>();
        Path log;
        Thread reader;
    }

    private static final Map<Process, GameOutput> OUTPUTS = new java.util.WeakHashMap<>();
    private static volatile String lastJavaBinary = "";

    /** Last lines the game printed — used to explain a crash in the UI. */
    public static synchronized List<String> lastOutput(Process process) {
        GameOutput out = OUTPUTS.get(process);
        return out == null ? new ArrayList<>() : new ArrayList<>(out.lines);
    }

    public static String lastJavaUsed() {
        return lastJavaBinary;
    }

    public static Path logFile() {
        return LauncherConfig.ROOT_DIR.resolve("logs").resolve("latest.log");
    }

    public static synchronized Path logFile(Process process) {
        GameOutput out = OUTPUTS.get(process);
        return out == null ? logFile() : out.log;
    }

    public Process launch(String versionId, MinecraftSession session,
                          String serverHost, Integer serverPort,
                          int width, int height, JavaChoice choice) throws Exception {
        return launch(versionId, session, serverHost, serverPort, width, height, choice, null);
    }

    public Process launch(String versionId, MinecraftSession session,
                          String serverHost, Integer serverPort,
                          int width, int height, JavaChoice choice, Path gameDirOverride) throws Exception {
        return launch(versionId, session, serverHost, serverPort, width, height, choice, gameDirOverride, false);
    }

    public Process launch(String versionId, MinecraftSession session,
                          String serverHost, Integer serverPort,
                          int width, int height, JavaChoice choice, Path gameDirOverride,
                          boolean kpeClientMode) throws Exception {

        RuntimeIntegrityGuard.verifyUntamperedRuntime();
        Path activeGameDir = gameDirOverride != null ? gameDirOverride : LauncherConfig.GAME_DIR;
        Files.createDirectories(activeGameDir);

        if (!Safe.isValidUsername(session.username())) {
            throw new IllegalStateException("Invalid player name. Use 3-16 letters, numbers or _.");
        }
        Safe.requireSafeId(versionId, "version id");
        LauncherSettings settings = LauncherConfig.loadSettings();
        Path versionDir = LauncherConfig.VERSIONS_DIR.resolve(versionId);
        if (Files.isSymbolicLink(versionDir)) {
            throw new SecurityException("Refusing symbolic link for version directory: " + versionDir);
        }
        JsonObject versionJson = JsonParser.parseString(
                Files.readString(versionDir.resolve(versionId + ".json"))).getAsJsonObject();

        if (versionJson.has("inheritsFrom")) {
            JsonObject resolved = VersionInheritanceResolver.resolve(versionJson, LauncherConfig.VERSIONS_DIR);
            if (resolved == null) {
                throw new IllegalStateException("Cannot launch " + versionId + ": it needs \""
                        + versionJson.get("inheritsFrom").getAsString()
                        + "\" which is not installed. Install that vanilla version first.");
            }
            versionJson = resolved;
        }
        if (!versionJson.has("mainClass") || !versionJson.has("assetIndex")) {
            throw new IllegalStateException("Version file for " + versionId + " is incomplete. "
                    + "Delete the folder \"" + versionDir + "\" and try again.");
        }

        // 1.16.4/1.16.5 shipped with authlib 2.1.28, which greys out the Multiplayer button
        // and disables chat for offline/cracked accounts. Upgrade to Mojang's authlib 2.3.31.
        if (AuthlibCompat.patchVersionLibraries(versionJson)) {
            AuthlibCompat.ensurePatchedAuthlibDownloaded();
        }

        Arch arch = choice.arch();
        List<LibFile> libs = LibraryResolver.resolve(versionJson, arch);

        Path nativesDir = versionDir.resolve("natives");
        extractNatives(libs, nativesDir);

        Path assetsRoot = GameDownloader.prepareAssets(versionJson);
        Path resolvedClientJarPath = resolveClientJar(versionJson, versionId);
        String clientJarFileName = resolvedClientJarPath.getFileName().toString();
        String classpath = buildClasspath(libs, versionJson, versionId);
        String assetIndexId = versionJson.getAsJsonObject("assetIndex").get("id").getAsString();

        boolean offlineSession = "TEST_MODE_NO_TOKEN".equals(session.accessToken());
        String effectiveUuid;
        String effectiveToken;
        if (offlineSession) {
            // Deterministically enforce OfflinePlayer UUID in Cracked mode so an arbitrary Premium UUID cannot be spoofed
            effectiveUuid = UUID.nameUUIDFromBytes(
                    ("OfflinePlayer:" + session.username()).getBytes( java.nio.charset.StandardCharsets.UTF_8)
            ).toString();
            effectiveToken = "0";
        } else {
            if (session.accessToken() == null || session.accessToken().length() < 32
                    || session.accessToken().chars().anyMatch(ch -> Character.isISOControl(ch) || Character.isWhitespace(ch))) {
                throw new SecurityException("Invalid Premium access token.");
            }
            if (session.uuid() == null || !session.uuid().matches("^[0-9a-fA-F]{8}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{12}$")) {
                throw new SecurityException("Invalid Premium player UUID.");
            }
            effectiveUuid = session.uuid();
            effectiveToken = session.accessToken();
        }
        Path customModsDir = (gameDirOverride == null)
                ? settings.resolveCustomModsFolder(versionId, kpeClientMode)
                : null;
        Path sharedGameDir = activeGameDir;
        Path bridgeDir = null;
        String resolvedMainClass = versionJson.get("mainClass").getAsString();
        boolean isFabricLaunch = kpeClientMode
                || versionId.toLowerCase(Locale.ROOT).contains("fabric")
                || resolvedMainClass.contains("fabricmc");
        boolean isQuiltLaunch = versionId.toLowerCase(Locale.ROOT).contains("quilt")
                || resolvedMainClass.contains("quiltmc");
        if (customModsDir != null) {
            Files.createDirectories(customModsDir);
            if (!isFabricLaunch && !isQuiltLaunch) {
                // Forge / NeoForge / other loaders: build an NTFS junction bridge gameDir so worlds/config stay shared
                bridgeDir = prepareCustomModsBridgeDir(versionId, customModsDir, activeGameDir);
                activeGameDir = bridgeDir;
            }
        }

        String versionType = versionJson.has("type") && !versionJson.get("type").isJsonNull()
                ? versionJson.get("type").getAsString() : "release";

        Map<String, String> vars = new HashMap<>();
        vars.put("auth_player_name", session.username());
        vars.put("version_name", versionId);
        vars.put("game_directory", activeGameDir.toAbsolutePath().toString());
        vars.put("assets_root", assetsRoot.toAbsolutePath().toString());
        vars.put("game_assets", assetsRoot.toAbsolutePath().toString());
        vars.put("assets_index_name", assetIndexId);
        vars.put("auth_uuid", effectiveUuid);
        vars.put("auth_access_token", effectiveToken);
        vars.put("auth_session", "token:" + effectiveToken + ":" + effectiveUuid);
        vars.put("user_type", offlineSession ? "legacy" : "msa");
        vars.put("user_properties", "{}");
        vars.put("version_type", versionType);
        vars.put("resolution_width", String.valueOf(width));
        vars.put("resolution_height", String.valueOf(height));
        vars.put("natives_directory", nativesDir.toAbsolutePath().toString());
        vars.put("launcher_name", kpeClientMode ? "KPEClient" : "KPELauncher");
        vars.put("launcher_version", site.kpeclub.launcher.download.LauncherUpdater.CURRENT_VERSION);
        vars.put("classpath", classpath);
        vars.put("classpath_separator", File.pathSeparator);
        vars.put("library_directory", LauncherConfig.LIBRARIES_DIR.toAbsolutePath().toString());
        vars.put("legacy_classpath", classpath);
        vars.put("clientid", "0");
        vars.put("auth_xuid", "0");

        boolean legacy1165OrOlder = isLegacy1165OrOlder(versionId, versionJson);
        boolean useDriverBypass = settings.isBypassDriverCheck() && !legacy1165OrOlder;
        if (legacy1165OrOlder) {
            FpsBoost.removeMesaFromDir(nativesDir);
        }

        Path javaBinaryPath = findJavaBinary(versionJson, choice, legacy1165OrOlder);
        int requiredJavaMajor = new JreManager().requiredMajor(versionJson);
        if (useDriverBypass) {
            javaBinaryPath = FpsBoost.prepareJavaForDriverBypass(javaBinaryPath, nativesDir, arch);
        }
        lastJavaBinary = javaBinaryPath.toString();

        List<String> command = new ArrayList<>();
        command.add(javaBinaryPath.toString());

        // ---- memory ----
        int ramMb = chooseRamMb(settings, choice.is64Bit());
        command.add("-Xmx" + ramMb + "M");

        // ---- JVM arguments ----
        List<String> jvm = new ArrayList<>();
        if (versionJson.has("arguments") && versionJson.getAsJsonObject("arguments").has("jvm")) {
            collectArgs(versionJson.getAsJsonObject("arguments").getAsJsonArray("jvm"), arch, vars, jvm);
        }
        // we add -cp ourselves — drop any "-cp <classpath>" pair the json carries,
        // and ensure Forge 1.17+ / NeoForge -DignoreList includes the actual inherited client jar filename
        java.util.Set<String> twoTokenJvmOpts = java.util.Set.of(
                "-p", "--add-modules", "--add-opens", "--add-exports", "--module-path", "--enable-native-access");
        for (int i = 0; i < jvm.size(); i++) {
            String arg = jvm.get(i);
            if (arg.equals("-cp") || arg.equals("-classpath")) {
                jvm.remove(i);
                if (i < jvm.size()) jvm.remove(i);
                i--;
            } else if (twoTokenJvmOpts.contains(arg)) {
                // Keep or drop an option together with its value, so a dropped flag never strands
                // a path/value that Java would mistake for the main class.
                String val = (i + 1 < jvm.size()) ? jvm.get(i + 1) : null;
                if (val != null && Safe.isAllowedVersionJsonJvmArg(val)) {
                    i++;
                } else {
                    jvm.remove(i);
                    if (i < jvm.size()) jvm.remove(i);
                    i--;
                }
            } else if (!Safe.isAllowedVersionJsonJvmArg(arg)
                    || arg.equals("ALL-MODULE-PATH") || arg.equals("ALL-UNNAMED")) {
                // Bare ALL-* tokens are only valid right after an option that consumed its value above;
                // leaving one in the flag list would make Java treat it as the main class.
                jvm.remove(i);
                i--;
            } else if (arg.startsWith("-DignoreList=") && !arg.contains(clientJarFileName)) {
                jvm.set(i, arg + "," + clientJarFileName);
            }
        }
        command.addAll(jvm);
        if (!choice.is64Bit() && !jvm.contains("-Xss1M")) command.add("-Xss1M"); // old versions have no rule for it
        if (jvm.stream().noneMatch(a -> a.startsWith("-Djava.library.path="))) {
            command.add("-Djava.library.path=" + nativesDir.toAbsolutePath());
        }
        if (kpeClientMode) {
            command.removeIf(a -> a.startsWith("-Dminecraft.launcher.brand="));
            command.add("-Dminecraft.launcher.brand=KPEClient");
            site.kpeclub.launcher.util.CapeManager.cleanupLegacyExternalCapeFile();
            command.removeIf(a -> a.startsWith("-Dkpe.cape."));
            String activeCapeId = site.kpeclub.launcher.util.CapeManager.getActiveCapeId();
            if (!activeCapeId.isEmpty()) {
                command.add("-Dkpe.cape.id=" + activeCapeId);
            }
            command.add("-Dkpe.cape.config=" + site.kpeclub.launcher.util.CapeManager.configFile().toAbsolutePath());
        } else if (jvm.stream().noneMatch(a -> a.startsWith("-Dminecraft.launcher.brand="))) {
            command.add("-Dminecraft.launcher.brand=KPELauncher");
        }
        if (customModsDir != null) {
            String absMods = customModsDir.toAbsolutePath().normalize().toString();
            if (isFabricLaunch) {
                command.removeIf(a -> a.startsWith("-Dfabric.modsFolder="));
                command.add("-Dfabric.modsFolder=" + absMods);
                if (kpeClientMode) {
                    // The version id may be a custom Fabric profile name (no MC version in it), so
                    // ask the launcher's settings resolver first and only then fall back to the id.
                    String mcVer = LauncherSettings.mcVersionOf(versionId);
                    if (mcVer == null || mcVer.isBlank()) mcVer = LauncherSettings.extractMcVersionFromId(versionId);
                    if (mcVer != null && FpsBoost.hasBundledKpeClientMod(mcVer)) {
                        Path cachedKpeJar = FpsBoost.extractBundledKpeClientModToCache(mcVer);
                        if (cachedKpeJar != null) {
                            command.removeIf(a -> a.startsWith("-Dfabric.addMods="));
                            StringBuilder addMods = new StringBuilder(cachedKpeJar.toAbsolutePath().normalize().toString());
                            for (Path api : FpsBoost.fabricApiForCustomFolder(mcVer, customModsDir)) {
                                addMods.append(java.io.File.pathSeparator).append(api.toAbsolutePath().normalize());
                            }
                            command.add("-Dfabric.addMods=" + addMods);
                        }
                    }
                }
            } else if (isQuiltLaunch) {
                command.removeIf(a -> a.startsWith("-Dloader.modsDir=") || a.startsWith("-Dfabric.modsFolder="));
                command.add("-Dloader.modsDir=" + absMods);
                command.add("-Dfabric.modsFolder=" + absMods);
            }
        } else if (kpeClientMode && isFabricLaunch) {
            // KPE Client JAR is installed into mods/ instead; drop any addMods from the version json
            // so the game never loads a stale KPE Client from the private cache or the old folder.
            command.removeIf(a -> a.startsWith("-Dfabric.addMods="));
        }
        // Unconditionally enforce Log4Shell mitigation on every version
        command.removeIf(a -> a.toLowerCase(Locale.ROOT).startsWith("-dlog4j2.formatmsgnolookups="));
        command.add("-Dlog4j2.formatMsgNoLookups=true");
        addLoggingArg(versionJson, command);

        List<String> extraJvm = Safe.sanitizeExtraJvmArgs(settings.getExtraJvmArgs());
        if (settings.isFpsBoost() || kpeClientMode) {
            boolean userHasCustomGc = extraJvm.stream().anyMatch(a -> a.startsWith("-XX:+Use") && a.endsWith("GC"));
            boolean userHasNonG1Gc = userHasCustomGc && extraJvm.stream().noneMatch(a -> a.equals("-XX:+UseG1GC"));
            boolean userHasXms = extraJvm.stream().anyMatch(a -> a.startsWith("-Xms"));
            for (String flag : FpsBoost.jvmFlags(choice.is64Bit(), ramMb, kpeClientMode)) {
                if (userHasXms && flag.startsWith("-Xms")) continue;
                if (userHasCustomGc && flag.startsWith("-XX:+Use") && flag.endsWith("GC")) continue;
                if (userHasNonG1Gc && (flag.startsWith("-XX:G1")
                        || flag.startsWith("-XX:InitiatingHeapOccupancyPercent=")
                        || flag.equals("-XX:+UseStringDeduplication")
                        || flag.startsWith("-XX:SurvivorRatio=")
                        || flag.startsWith("-XX:MaxTenuringThreshold=")
                        || flag.startsWith("-XX:MaxGCPauseMillis="))) {
                    continue;
                }
                if (flag.startsWith("-Xms")) {
                    if (jvm.stream().noneMatch(a -> a.startsWith("-Xms"))) command.add(flag);
                    continue;
                }
                String name = flag.contains("=") ? flag.substring(0, flag.indexOf('=')) : flag;
                String baseToggle = (flag.startsWith("-XX:+") || flag.startsWith("-XX:-"))
                        ? flag.substring(5) : null;
                boolean overriddenInJvm = jvm.stream().anyMatch(a ->
                        a.startsWith(name) || (baseToggle != null && (a.equals("-XX:+" + baseToggle) || a.equals("-XX:-" + baseToggle))));
                boolean overriddenInExtra = extraJvm.stream().anyMatch(a ->
                        a.startsWith(name) || (baseToggle != null && (a.equals("-XX:+" + baseToggle) || a.equals("-XX:-" + baseToggle))));
                if (!overriddenInJvm && !overriddenInExtra) {
                    command.add(flag);
                }
            }
        }

        if (useDriverBypass) {
            for (String flag : FpsBoost.driverBypassJvmFlags(javaBinaryPath, nativesDir, arch, requiredJavaMajor)) {
                if (flag.startsWith("-javaagent:")) {
                    if (!command.contains(flag)) command.add(flag);
                } else {
                    String name = flag.contains("=") ? flag.substring(0, flag.indexOf('=') + 1) : flag;
                    if (command.stream().noneMatch(a -> a.startsWith(name))) command.add(flag);
                }
            }
        }

        if (extraJvm.stream().anyMatch(a -> a.startsWith("-Xmx"))) {
            command.removeIf(a -> a.startsWith("-Xmx"));
        }
        command.addAll(extraJvm);

        command.add("-cp");
        command.add(classpath);
        command.add(Safe.requireValidMainClass(versionJson.get("mainClass").getAsString()));

        // ---- game arguments ----
        List<String> game = new ArrayList<>();
        boolean quickPlay = false;
        if (versionJson.has("arguments") && versionJson.getAsJsonObject("arguments").has("game")) {
            JsonArray ga = versionJson.getAsJsonObject("arguments").getAsJsonArray("game");
            quickPlay = ga.toString().contains("quickPlayMultiplayer");
            collectArgs(ga, arch, vars, game);
        } else if (versionJson.has("minecraftArguments")) { // old format: one long string (used only if modern arguments.game is absent)
            for (String tok : versionJson.get("minecraftArguments").getAsString().trim().split("\\s+")) {
                game.add(substitute(tok, vars));
            }
        }
        // Honor the window size for every kind of version file (custom loader jsons may lack the rule).
        if (!game.contains("--width")) {
            game.add("--width"); game.add(String.valueOf(width));
            game.add("--height"); game.add(String.valueOf(height));
        }
        command.addAll(game);

        if (serverHost != null) {
            if (quickPlay) {
                command.add("--quickPlayMultiplayer");
                command.add(serverHost + ":" + (serverPort != null ? serverPort : 25565));
            } else {
                command.add("--server"); command.add(serverHost);
                command.add("--port"); command.add(String.valueOf(serverPort != null ? serverPort : 25565));
            }
        }

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.directory(activeGameDir.toFile());
        if (useDriverBypass) {
            FpsBoost.applyDriverBypassEnv(pb.environment(), nativesDir, arch, requiredJavaMajor);
        }
        if (kpeClientMode) {
            applyKpeClientLaunchAttestation(pb.environment());
        } else {
            pb.environment().remove("KPE_LAUNCH_TS");
            pb.environment().remove("KPE_LAUNCH_NONCE");
            pb.environment().remove("KPE_LAUNCH_SIG");
        }
        if (settings.isFpsBoost() || kpeClientMode) {
            FpsBoost.applyOptimizedModConfigs(activeGameDir, false, kpeClientMode);
            FpsBoost.applyFpsOptions(sharedGameDir, kpeClientMode);
            if (kpeClientMode && "1.16.5".equals(LauncherSettings.mcVersionOf(versionId))) {
                FpsBoost.enableUnicodeFontOnce(sharedGameDir);
            }
        }
        pb.redirectErrorStream(true);
        Process process = pb.start();
        if (bridgeDir != null) {
            Path bridged = bridgeDir;
            process.onExit().thenRun(() -> syncSharedFiles(sharedGameDir, bridged));
        }
        if (settings.isFpsBoost() || kpeClientMode) FpsBoost.setHighPriority(process.pid());

        GameOutput output = new GameOutput();
        synchronized (GameLauncher.class) {
            boolean anotherRunning = OUTPUTS.keySet().stream().anyMatch(Process::isAlive);
            output.log = anotherRunning ? logFile().resolveSibling("latest-" + process.pid() + ".log") : logFile();
            OUTPUTS.put(process, output);
        }
        Thread reader = new Thread(() -> {
            BufferedWriter log = null;
            try {
                Files.createDirectories(output.log.getParent());
                log = Files.newBufferedWriter(output.log);
            } catch (IOException ignored) {
                // If latest.log cannot be opened, still drain stdout so the game pipe never blocks
            }
            try (BufferedReader br = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                String secretToken = session.accessToken();
                while ((line = br.readLine()) != null) {
                    if (secretToken != null && secretToken.length() > 20 && !secretToken.equals("TEST_MODE_NO_TOKEN")
                            && line.contains(secretToken)) {
                        line = line.replace(secretToken, "[REDACTED_TOKEN]");
                    }
                    if (line.contains("eyJ")) {
                        line = line.replaceAll("eyJ[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}", "[REDACTED_JWT]");
                    }
                    if (log != null) {
                        try {
                            log.write(line);
                            log.newLine();
                            log.flush();
                        } catch (IOException writeErr) {
                            try { log.close(); } catch (IOException ignored) {}
                            log = null; // keep draining stdout even if disk fills up
                        }
                    }
                    synchronized (GameLauncher.class) {
                        output.lines.addLast(line);
                        while (output.lines.size() > MAX_LOG_LINES) output.lines.removeFirst();
                    }
                }
            } catch (IOException ignored) {
                // process ended — normal
            } finally {
                if (log != null) {
                    try { log.close(); } catch (IOException ignored) {}
                }
            }
        }, "kpe-game-output");
        reader.setDaemon(true);
        output.reader = reader;
        reader.start();
        return process;
    }

    /**
     * Waits (at most maxMillis) until the game's output has been completely read. Call this after the
     * game exits and BEFORE lastOutput(), otherwise the final lines (the crash message) can be missing.
     */
    public static void awaitOutputDrained(Process process, long maxMillis) {
        Thread t;
        synchronized (GameLauncher.class) {
            GameOutput out = OUTPUTS.get(process);
            t = out == null ? null : out.reader;
        }
        if (t == null) return;
        try {
            t.join(maxMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ------------------------------------------------------------------------------------

    /** Handles both plain strings and rule-based entries from an "arguments" array. */
    private void collectArgs(JsonArray array, Arch arch, Map<String, String> vars, List<String> out) {
        for (JsonElement el : array) {
            if (el.isJsonPrimitive()) {
                out.add(substitute(el.getAsString(), vars));
            } else if (el.isJsonObject()) {
                JsonObject o = el.getAsJsonObject();
                if (!Rules.allowed(o, arch) || !o.has("value")) continue;
                JsonElement v = o.get("value");
                if (v.isJsonArray()) {
                    for (JsonElement x : v.getAsJsonArray()) out.add(substitute(x.getAsString(), vars));
                } else {
                    out.add(substitute(v.getAsString(), vars));
                }
            }
        }
    }

    private static final java.util.regex.Pattern PLACEHOLDER_PATTERN =
            java.util.regex.Pattern.compile("\\$\\{([A-Za-z0-9_]+)\\}");

    private String substitute(String raw, Map<String, String> vars) {
        if (raw == null || !raw.contains("${")) return raw;
        java.util.regex.Matcher m = PLACEHOLDER_PATTERN.matcher(raw);
        StringBuilder sb = new StringBuilder(raw.length() + 32);
        while (m.find()) {
            String key = m.group(1);
            String replacement = vars.getOrDefault(key, m.group(0));
            m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(replacement));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private void addLoggingArg(JsonObject versionJson, List<String> command) {
        try {
            if (!versionJson.has("logging")) return;
            JsonObject c = versionJson.getAsJsonObject("logging").getAsJsonObject("client");
            JsonObject fileObj = c.getAsJsonObject("file");
            String logConfigId = Safe.requireSafeId(fileObj.get("id").getAsString(), "log config id");
            Path file = Safe.resolveInside(LauncherConfig.ASSETS_DIR.resolve("log_configs"), logConfigId);
            if (!Files.exists(file) && fileObj.has("url")) {
                String url = fileObj.get("url").getAsString();
                Safe.requireTrustedGameUrl(url);
                String sha1 = fileObj.has("sha1") ? fileObj.get("sha1").getAsString() : null;
                long size = fileObj.has("size") ? fileObj.get("size").getAsLong() : 0L;
                FileDownloader.fetch(url, file, sha1, size);
            }
            if (Files.exists(file) && c.has("argument")) {
                String rawArg = c.get("argument").getAsString();
                if (rawArg.startsWith("-Dlog4j.configurationFile=") && Safe.isAllowedVersionJsonJvmArg(rawArg)) {
                    command.add(rawArg.replace("${path}", file.toAbsolutePath().toString()));
                }
            }
        } catch (Exception ignored) {
            // -Dlog4j2.formatMsgNoLookups=true is already set above as baseline protection
        }
    }

    private int chooseRamMb(LauncherSettings s, boolean java64) {
        int max = PlatformInfo.maxSafeHeapMb(java64);
        int ram = s.getRamMb();
        if (ram <= 0) {
            if (!java64) return 1024;
            long total = PlatformInfo.totalPhysicalMemoryMb();
            ram = total > 0 ? (int) Math.max(1024, Math.min(4096, total / 2)) : 2048;
        }
        return Math.max(512, Math.min(ram, max));
    }

    private String buildClasspath(List<LibFile> libs, JsonObject versionJson, String versionId) {
        List<String> paths = new ArrayList<>();
        for (LibFile lf : libs) {
            if (!lf.nativeJar()) paths.add(lf.path().toAbsolutePath().toString());
        }
        paths.add(resolveClientJar(versionJson, versionId).toAbsolutePath().toString());
        return String.join(File.pathSeparator, paths);
    }

    private Path resolveClientJar(JsonObject versionJson, String versionId) {
        Path own = LauncherConfig.VERSIONS_DIR.resolve(versionId).resolve(versionId + ".jar");
        if (Files.exists(own)) return own;
        if (versionJson.has("inheritsFromResolvedParentId")) {
            String parent = versionJson.get("inheritsFromResolvedParentId").getAsString();
            Path pj = LauncherConfig.VERSIONS_DIR.resolve(parent).resolve(parent + ".jar");
            if (Files.exists(pj)) return pj;
        }
        if (versionJson.has("inheritsFrom")) {
            String parent = versionJson.get("inheritsFrom").getAsString();
            Path pj = LauncherConfig.VERSIONS_DIR.resolve(parent).resolve(parent + ".jar");
            if (Files.exists(pj)) return pj;
        }
        throw new IllegalStateException("Missing client JAR for version \"" + versionId + "\" at " + own);
    }

    /** Extracts the .dll files of old-style natives jars into this version's OWN natives folder
     *  (the old shared folder mixed 32-bit/64-bit and LWJGL 2/3 files between versions). */
    private void extractNatives(List<LibFile> libs, Path nativesDir) throws IOException {
        if (Files.isSymbolicLink(nativesDir)) {
            throw new SecurityException("Refusing symbolic link for natives directory: " + nativesDir);
        }
        Files.createDirectories(nativesDir);
        for (LibFile lf : libs) {
            if (!lf.nativeJar() || !Files.exists(lf.path())) continue;
            try (JarFile jar = new JarFile(lf.path().toFile())) {
                var entries = jar.entries();
                while (entries.hasMoreElements()) {
                    JarEntry entry = entries.nextElement();
                    String name = entry.getName();
                    if (entry.isDirectory() || lf.extractExcludes().stream().anyMatch(name::startsWith)) continue;
                    if (!name.toLowerCase().endsWith(".dll")) continue;
                    String cleanName = name.replace('\\', '/');
                    int slash = cleanName.lastIndexOf('/');
                    String fileName = (slash >= 0 ? cleanName.substring(slash + 1) : cleanName).replace(':', '_');
                    Path out = Safe.resolveInside(nativesDir, fileName);
                    if (Files.isSymbolicLink(out)) {
                        throw new SecurityException("Refusing to extract native DLL through symbolic link: " + out);
                    }
                    if (Files.exists(out) && entry.getSize() >= 0 && Files.size(out) == entry.getSize()) continue;
                    Path tmp = out.resolveSibling(fileName + ".kpe-tmp");
                    try {
                        try (var in = jar.getInputStream(entry);
                             var outStream = Files.newOutputStream(tmp, StandardOpenOption.CREATE,
                                     StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
                            byte[] buf = new byte[32 * 1024];
                            long total = 0L;
                            int n;
                            while ((n = in.read(buf)) > 0) {
                                total += n;
                                if (total > 128L * 1024L * 1024L) {
                                    throw new SecurityException("Native DLL exceeds maximum allowed size (128 MB): " + fileName);
                                }
                                outStream.write(buf, 0, n);
                            }
                        }
                        Files.move(tmp, out, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    } catch (IOException e) {
                        // A DLL that a running game still uses cannot be replaced: keep the existing file.
                        // But if there is NO usable file (disk full, bad jar ...), report the problem now
                        // instead of letting the game crash later with "UnsatisfiedLinkError".
                        if (!Files.exists(out)) throw e;
                    } finally {
                        try { Files.deleteIfExists(tmp); } catch (IOException ignored) { /* leftover temp file is harmless */ }
                    }
                }
            }
        }
    }

    /**
     * Returns true if the version is Minecraft 1.16.5 or older (uses OpenGL 2.1 and Java 8 original javaw.exe).
     */
    public static boolean isLegacy1165OrOlder(String versionId, JsonObject versionJson) {
        if (versionJson != null && new JreManager().requiredMajor(versionJson) <= 8) {
            return true;
        }
        for (String candidate : candidateVersionStrings(versionId, versionJson)) {
            if (isVersionString1165OrOlder(candidate)) {
                return true;
            }
        }
        return false;
    }

    private static List<String> candidateVersionStrings(String versionId, JsonObject versionJson) {
        List<String> list = new ArrayList<>();
        if (versionId != null && !versionId.isBlank()) list.add(versionId.trim());
        if (versionJson != null) {
            for (String key : new String[]{"id", "inheritsFrom", "inheritsFromResolvedParentId", "jar"}) {
                if (versionJson.has(key) && !versionJson.get(key).isJsonNull()) {
                    list.add(versionJson.get(key).getAsString().trim());
                }
            }
        }
        return list;
    }

    private static boolean isVersionString1165OrOlder(String raw) {
        if (raw == null || raw.isBlank()) return false;
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.startsWith("b1.") || s.startsWith("a1.") || s.startsWith("c0.") || s.startsWith("inf-") || s.startsWith("rd-")) {
            return true;
        }
        // B3: Mojang year-based versions (26.1, 26.1.2, 27.x, etc.) are always modern
        if (s.matches("^2[6-9]\\..*") || s.matches(".*[-_]2[6-9]\\..*")) {
            return false;
        }
        // Only match 1.x at the start of the string or after a known loader prefix (never .1.2 inside 26.1.2)
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?:^|fabric-loader-[^-]+-|quilt-loader-[^-]+-|neoforge-|forge-)1\\.(\\d+)(?:\\.(\\d+))?(?:$|[-_])")
                .matcher(s);
        if (m.find()) {
            int minor = Integer.parseInt(m.group(1));
            int patch = m.group(2) != null ? Integer.parseInt(m.group(2)) : 0;
            if (minor < 16) return true;
            if (minor == 16 && patch <= 5) return true;
            if (minor >= 17) return false;
        }
        return false;
    }

    private Path findJavaBinary(JsonObject versionJson, JavaChoice choice, boolean legacy1165OrOlder) throws IOException {
        if (choice.customJava() != null) {
            String customPathStr = choice.customJava().toString().toLowerCase(Locale.ROOT);
            boolean isMesaShim = customPathStr.contains("jre-shim-");
            if (!isMesaShim) {
                if (!legacy1165OrOlder) {
                    return choice.customJava();
                }
                JavaProbe.Info info = JavaProbe.probe(choice.customJava());
                if (info != null && info.majorVersion() <= 8) {
                    return choice.customJava();
                }
            }
        }

        JreManager jre = new JreManager();
        String component = jre.requiredComponent(versionJson);
        Path existing = jre.findExistingJava(versionJson, choice.arch());
        if (existing != null) return existing;

        throw new IllegalStateException("Could not find a compatible Java runtime for \"" + component + "\" ("
                + choice.arch().ruleName + "). Connect to the internet once so the launcher can download it, "
                + "or choose a compatible Java in Settings.");
    }


    private static final byte[] KPE_ATTEST_M1 = new byte[] {
        -55, -115, 81, -9, -43, 45, 91, 122,
        98, 84, 14, 50, 63, 5, 37, -46,
        -108, 8, -31, 62, 89, 44, -41, 25,
        -1, -59, -10, 17, -19, -127, -106, -123
    };
    private static final byte[] KPE_ATTEST_M2 = new byte[] {
        41, 1, -14, -21, 22, -102, 65, -75,
        23, 21, 16, -127, -122, 38, -39, 103,
        70, 109, 118, -121, 2, -34, 93, 82,
        -11, -42, -111, 87, 42, 127, -120, -70
    };

    /**
     * Generates a fresh per-launch HMAC-SHA256 attestation token in the child process
     * environment so KPE Client verifies it was launched by KPE Launcher.
     */
    private static final java.security.SecureRandom KPE_ATTEST_RANDOM = new java.security.SecureRandom();

    private static void applyKpeClientLaunchAttestation(Map<String, String> env) {
        try {
            long ts = System.currentTimeMillis() / 1000L;
            byte[] nonceBytes = new byte[16];
            KPE_ATTEST_RANDOM.nextBytes(nonceBytes);
            String nonce = toLowerHex(nonceBytes);

            byte[] key = new byte[KPE_ATTEST_M1.length];
            for (int i = 0; i < KPE_ATTEST_M1.length; i++) {
                key[i] = (byte) (KPE_ATTEST_M1[i] ^ KPE_ATTEST_M2[i]);
            }
            String payload = "kpe-launch-v1|" + ts + "|" + nonce + "|KPEClient";
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(key, "HmacSHA256"));
            String sig = toLowerHex(mac.doFinal(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8)));

            env.put("KPE_LAUNCH_TS", Long.toString(ts));
            env.put("KPE_LAUNCH_NONCE", nonce);
            env.put("KPE_LAUNCH_SIG", sig);
        } catch (Exception ignored) {
        }
    }

    private static String toLowerHex(byte[] bytes) {
        char[] hex = "0123456789abcdef".toCharArray();
        char[] out = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            int v = bytes[i] & 0xFF;
            out[i * 2] = hex[v >>> 4];
            out[i * 2 + 1] = hex[v & 0x0F];
        }
        return new String(out);
    }

    /**
     * Per-profile game directory for loaders without a mods-folder flag: {@code mods/} links to the chosen
     * folder and every other data folder links back to the shared game directory. A link that cannot be
     * made stops the launch, so the game never starts without the player's mods or worlds.
     */
    static Path prepareCustomModsBridgeDir(String versionId, Path customModsDir, Path baseGameDir) throws IOException {
        String safeKey = versionId.replaceAll("[^A-Za-z0-9._-]", "_");
        Path bridge = LauncherConfig.ROOT_DIR.resolve("custom-mods-bridge").resolve(safeKey);
        Files.createDirectories(bridge);
        Files.createDirectories(customModsDir);
        linkShared(bridge.resolve("mods"), customModsDir, true);

        java.util.Set<String> shared = new java.util.LinkedHashSet<>(List.of(
                "saves", "resourcepacks", "shaderpacks", "screenshots", "config", "logs"));
        for (String name : shared) Files.createDirectories(baseGameDir.resolve(name));
        try (var entries = Files.list(baseGameDir)) {
            entries.filter(Files::isDirectory).map(p -> p.getFileName().toString())
                    .filter(n -> !n.startsWith(".") && !List.of("mods", "versions", "libraries", "assets").contains(n))
                    .forEach(shared::add);
        }
        for (String name : shared) {
            linkShared(bridge.resolve(name), baseGameDir.resolve(name), name.equals("saves"));
        }
        syncSharedFiles(baseGameDir, bridge);
        return bridge;
    }

    /** @param required fail if a real folder with files is in the way, instead of leaving it */
    private static void linkShared(Path link, Path target, boolean required) throws IOException {
        if (Files.exists(link, java.nio.file.LinkOption.NOFOLLOW_LINKS) && !isLink(link)) {
            boolean empty = false;
            if (Files.isDirectory(link)) {
                try (var content = Files.list(link)) {
                    empty = content.findAny().isEmpty();
                }
            }
            if (!empty) {
                if (!required) return;
                throw new IOException("Move the files in " + link + " to " + target + ", then delete that folder.");
            }
            Files.delete(link);
        }
        replaceDirectoryLink(link, target);
    }

    private static boolean isLink(Path p) throws IOException {
        var attrs = Files.readAttributes(p, java.nio.file.attribute.BasicFileAttributes.class,
                java.nio.file.LinkOption.NOFOLLOW_LINKS);
        return attrs.isSymbolicLink() || attrs.isOther(); // NTFS junctions report "other"
    }

    /** Keeps options and the server list in step: the game replaces these files, so links do not last. */
    static void syncSharedFiles(Path base, Path bridge) {
        for (String name : new String[]{"options.txt", "optionsof.txt", "optionsshaders.txt", "servers.dat"}) {
            Path a = base.resolve(name);
            Path b = bridge.resolve(name);
            try {
                boolean hasA = Files.isRegularFile(a);
                boolean hasB = Files.isRegularFile(b);
                if (!hasA && !hasB || hasA && hasB && Files.isSameFile(a, b)) continue;
                boolean fromA = !hasB || hasA && Files.getLastModifiedTime(a).compareTo(Files.getLastModifiedTime(b)) >= 0;
                Files.copy(fromA ? a : b, fromA ? b : a, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.COPY_ATTRIBUTES);
            } catch (IOException e) {
                System.err.println("[KPE] Could not sync " + name + ": " + e.getMessage());
            }
        }
    }

    private static void replaceDirectoryLink(Path link, Path target) throws IOException {
        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        if (Files.exists(link, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            try {
                if (Files.isSameFile(link, target)) return;
            } catch (IOException ignored) {
                // dangling link
            }
            // Removes the link only, never the target's contents
            Files.delete(link);
        }
        if (!windows) {
            Files.createSymbolicLink(link, target.toAbsolutePath());
            return;
        }
        String from = link.toAbsolutePath().toString();
        String to = target.toAbsolutePath().toString();
        // cmd.exe would interpret these
        if ((from + to).matches(".*[&^|<>%].*")) {
            throw new IOException("A mods folder path cannot contain & ^ | < > or %: " + to);
        }
        try {
            Process p = new ProcessBuilder("cmd.exe", "/c", "mklink", "/J", from, to)
                    .redirectErrorStream(true).start();
            String output = new String(p.getInputStream().readAllBytes()).trim();
            boolean linked = p.waitFor() == 0
                    && Files.exists(link, java.nio.file.LinkOption.NOFOLLOW_LINKS)
                    && Files.isSameFile(link, target);
            if (!linked) {
                // cmd.exe splits unquoted arguments on , ; and = (e.g. "D:\Mods, 1.20.1").
                // Retry through PowerShell, which receives the paths in environment variables.
                String psError = createJunctionViaPowerShell(link, target);
                if (psError != null) {
                    throw new IOException("Could not link " + to + " (it must be on a local NTFS drive). "
                            + (psError.isBlank() ? output : psError));
                }
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted creating mods folder junction", ie);
        }
    }

    /** @return {@code null} when the junction was created, otherwise the PowerShell error output. */
    private static String createJunctionViaPowerShell(Path link, Path target) throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(
                Safe.systemExe("WindowsPowerShell\\v1.0\\powershell.exe"),
                "-NoProfile", "-NonInteractive", "-Command",
                "$ErrorActionPreference='Stop'; "
                        + "New-Item -ItemType Junction -Path $env:KPE_JUNC_LINK -Target $env:KPE_JUNC_TARGET | Out-Null");
        pb.redirectErrorStream(true);
        pb.environment().put("KPE_JUNC_LINK", link.toAbsolutePath().toString());
        pb.environment().put("KPE_JUNC_TARGET", target.toAbsolutePath().toString());
        Process p = pb.start();
        String output = new String(p.getInputStream().readAllBytes()).trim();
        boolean ok = p.waitFor() == 0
                && Files.exists(link, java.nio.file.LinkOption.NOFOLLOW_LINKS)
                && Files.isSameFile(link, target);
        return ok ? null : output;
    }
}
