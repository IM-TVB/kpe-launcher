package site.kpeclub.launcher.util;

import site.kpeclub.launcher.Main;
import site.kpeclub.launcher.auth.MicrosoftAuth;
import site.kpeclub.launcher.download.LauncherUpdater;
import site.kpeclub.launcher.launch.GameLauncher;
import site.kpeclub.launcher.ui.MainController;

import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Runtime integrity & anti-instrumentation guard (best-effort defense-in-depth on client PCs).
 *
 * Note: Because KPE Launcher is open-source Java running on the user's own machine, a user with
 * local administrator/debugging access can always modify local code. These checks defend against
 * accidental/unauthorized agent injection, --patch-module class shadowing, and casual vault tampering.
 */
public final class RuntimeIntegrityGuard {

    private static final List<Class<?>> CORE_CLASSES = List.of(
            RuntimeIntegrityGuard.class,
            Main.class,
            MicrosoftAuth.class,
            GameLauncher.class,
            LauncherUpdater.class,
            Safe.class,
            MainController.class
    );

    private static final List<String> FORBIDDEN_JVM_TOKENS = List.of(
            "-javaagent:",
            "-agentlib:",
            "-agentpath:",
            "--patch-module",
            "-xbootclasspath",
            "-xx:onerror",
            "-xx:onoutofmemoryerror",
            "-djavax.net.ssl.truststore",
            "jdwp"
    );

    private static final String[] MANDATORY_GUARD_MARKERS = {
            "JAVA_TOOL_OPTIONS",
            "_JAVA_OPTIONS",
            "JDK_JAVA_OPTIONS",
            "--patch-module",
            "-javaagent:",
            "-agentlib:",
            "-agentpath:",
            "-djavax.net.ssl.truststore",
            "HmacSHA256",
            "site.kpeclub.launcher"
    };

    private RuntimeIntegrityGuard() {}

    public static void verifyUntamperedRuntime() {
        lockDefaultTlsTrustStore();
        verifyCleanEnvironmentHooks();
        verifyCleanProcessArguments();
        verifyCoreClassesOrigin();
        verifyGuardBytecodeMarkers();
    }

    private static void lockDefaultTlsTrustStore() {
        String customTrust = System.getProperty("javax.net.ssl.trustStore");
        if (customTrust != null && !customTrust.isBlank()) {
            System.clearProperty("javax.net.ssl.trustStore");
            System.clearProperty("javax.net.ssl.trustStorePassword");
            System.clearProperty("javax.net.ssl.trustStoreType");
            throw new SecurityException("Custom SSL trustStore override is forbidden.");
        }
    }

    private static void verifyCleanEnvironmentHooks() {
        String[] envVars = {"JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS", "JDK_JAVA_OPTIONS"};
        for (String key : envVars) {
            String val = System.getenv(key);
            if (val != null && !val.isBlank()) {
                String lower = val.toLowerCase(Locale.ROOT);
                for (String token : FORBIDDEN_JVM_TOKENS) {
                    if (lower.contains(token)) {
                        throw new SecurityException("Unauthorized JVM instrumentation environment variable detected (" + key + ").");
                    }
                }
            }
        }
    }

    private static void verifyCleanProcessArguments() {
        try {
            ProcessHandle.Info info = ProcessHandle.current().info();
            Optional<String[]> argsOpt = info.arguments();
            if (argsOpt.isPresent()) {
                for (String arg : argsOpt.get()) {
                    if (arg == null) continue;
                    String lower = arg.toLowerCase(Locale.ROOT);
                    for (String token : FORBIDDEN_JVM_TOKENS) {
                        if (lower.contains(token)) {
                            throw new SecurityException("Unauthorized JVM argument detected on launcher process.");
                        }
                    }
                }
            }
            Optional<String> cmdOpt = info.commandLine();
            if (cmdOpt.isPresent()) {
                String lowerCmd = cmdOpt.get().toLowerCase(Locale.ROOT);
                for (String token : FORBIDDEN_JVM_TOKENS) {
                    if (lowerCmd.contains(token)) {
                        throw new SecurityException("Unauthorized JVM command-line flag detected on launcher process.");
                    }
                }
            }
        } catch (SecurityException se) {
            throw se;
        } catch (Throwable ignored) {}
    }

    private static void verifyCoreClassesOrigin() {
        ClassLoader expectedLoader = RuntimeIntegrityGuard.class.getClassLoader();
        Module expectedModule = RuntimeIntegrityGuard.class.getModule();
        String expectedProtocol = null;

        boolean isBundledJlinkRuntime = isRunningInsideJlinkImage();
        if (isBundledJlinkRuntime && (!expectedModule.isNamed() || !"site.kpeclub.launcher".equals(expectedModule.getName()))) {
            throw new SecurityException("Unpacked or unnamed module execution is forbidden on the packaged runtime.");
        }

        for (Class<?> cls : CORE_CLASSES) {
            if (cls.isSynthetic() || java.lang.reflect.Proxy.isProxyClass(cls)) {
                throw new SecurityException("Synthetic or proxy class replacement detected: " + cls.getName());
            }
            if (cls.getClassLoader() != expectedLoader) {
                throw new SecurityException("ClassLoader mismatch on core class: " + cls.getName());
            }
            if (cls.getModule() != expectedModule) {
                throw new SecurityException("Module mismatch on core class: " + cls.getName());
            }
            if (expectedModule.isNamed() && !"site.kpeclub.launcher".equals(expectedModule.getName())) {
                throw new SecurityException("Unexpected module name: " + expectedModule.getName());
            }
            URL res = cls.getResource(cls.getSimpleName() + ".class");
            if (res == null) {
                throw new SecurityException("Missing class resource for " + cls.getName());
            }
            String proto = res.getProtocol().toLowerCase(Locale.ROOT);
            if (isBundledJlinkRuntime && !"jrt".equals(proto)) {
                throw new SecurityException("Tampered runtime: core class loaded outside JLink jrt:/ image (" + proto + ").");
            }
            if (!proto.equals("jrt") && !proto.equals("jar") && !proto.equals("file")) {
                throw new SecurityException("Untrusted class resource protocol (" + proto + ") for " + cls.getName());
            }
            if (expectedProtocol == null) {
                expectedProtocol = proto;
            } else if (!expectedProtocol.equals(proto)) {
                throw new SecurityException("Mixed class resource protocols detected (--patch-module tampering).");
            }
        }
    }

    private static boolean isRunningInsideJlinkImage() {
        try {
            String javaHome = System.getProperty("java.home");
            if (javaHome == null || javaHome.isBlank()) return false;
            Path home = Path.of(javaHome);
            return Files.isRegularFile(home.resolve("lib").resolve("modules"))
                    && !Files.isDirectory(home.resolve("jmods"))
                    && !Files.isRegularFile(home.resolve("bin").resolve("javac.exe"));
        } catch (Throwable e) {
            return false;
        }
    }

    public static String verifyGuardBytecodeMarkers() {
        try (InputStream in = RuntimeIntegrityGuard.class.getResourceAsStream("RuntimeIntegrityGuard.class")) {
            if (in == null) {
                throw new SecurityException("Cannot read RuntimeIntegrityGuard bytecode resource.");
            }
            byte[] bytes = in.readAllBytes();
            if (bytes.length < 1200) {
                throw new SecurityException("RuntimeIntegrityGuard bytecode truncated or hollowed.");
            }
            String latin1 = new String(bytes, StandardCharsets.ISO_8859_1);
            StringBuilder markerTranscript = new StringBuilder("KPE-GUARD-V222");
            for (String marker : MANDATORY_GUARD_MARKERS) {
                if (!latin1.contains(marker)) {
                    throw new SecurityException("RuntimeIntegrityGuard bytecode missing mandatory guard marker.");
                }
                markerTranscript.append('|').append(marker);
            }
            return markerTranscript.toString();
        } catch (SecurityException se) {
            throw se;
        } catch (Exception e) {
            throw new SecurityException("Failed to verify RuntimeIntegrityGuard bytecode integrity.", e);
        }
    }

    public static String computeVaultMac(String canonicalPayload) {
        try {
            String guardMarkers = verifyGuardBytecodeMarkers();
            String user = Optional.ofNullable(System.getenv("USERNAME")).orElse("user");
            String host = Optional.ofNullable(System.getenv("COMPUTERNAME")).orElse("host");
            String mod = Optional.ofNullable(RuntimeIntegrityGuard.class.getModule().getName()).orElse("site.kpeclub.launcher");
            String seed = "KPE-VAULT-HMAC-V222|" + guardMarkers + "|" + mod + "|" + user.toLowerCase(Locale.ROOT) + "|" + host.toLowerCase(Locale.ROOT);

            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = sha.digest(seed.getBytes(StandardCharsets.UTF_8));
            for (int i = 0; i < 256; i++) {
                sha.reset();
                sha.update(keyBytes);
                sha.update((byte) i);
                keyBytes = sha.digest();
            }

            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(keyBytes, "HmacSHA256"));
            byte[] tag = mac.doFinal(canonicalPayload.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(tag);
        } catch (Exception e) {
            throw new IllegalStateException("Could not compute vault integrity tag.", e);
        }
    }

    public static boolean verifyVaultMac(String canonicalPayload, String expectedHexMac) {
        if (canonicalPayload == null || expectedHexMac == null || expectedHexMac.length() != 64) {
            return false;
        }
        String actual = computeVaultMac(canonicalPayload);
        return MessageDigest.isEqual(
                actual.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII),
                expectedHexMac.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII)
        );
    }
}
