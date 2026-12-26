package site.kpeclub.launcher.util;

import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Small input-safety helpers used wherever data comes from outside the launcher
 *  (text fields, internet, modpack files, files on disk). */
public final class Safe {

    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_]{3,16}$");
    private static final Pattern ID = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._+\\- ]{0,99}$");
    private static final Pattern MAIN_CLASS = Pattern.compile("^[A-Za-z_$][A-Za-z0-9_$]*(?:\\.[A-Za-z_$][A-Za-z0-9_$]*)+$");
    private static final Pattern SHA1_HEX = Pattern.compile("^[0-9a-fA-F]{40}$");

    /** Official Modrinth CDN host allowed for mod and modpack file downloads. */
    private static final Set<String> TRUSTED_FILE_HOSTS = Set.of("cdn.modrinth.com");

    /** Trusted hosts for Minecraft version manifests, client jars, assets, and loader libraries. */
    private static final Set<String> TRUSTED_GAME_HOSTS = Set.of(
            "launchermeta.mojang.com",
            "launcher.mojang.com",
            "piston-meta.mojang.com",
            "piston-data.mojang.com",
            "libraries.minecraft.net",
            "resources.download.minecraft.net",
            "meta.fabricmc.net",
            "maven.fabricmc.net",
            "meta.quiltmc.org",
            "maven.quiltmc.org",
            "files.minecraftforge.net",
            "maven.minecraftforge.net",
            "maven.neoforged.net",
            "optifine.net",
            "www.optifine.net",
            "bmclapi2.bangbang93.com",
            "repo1.maven.org",
            "repo.maven.apache.org"
    );

    private Safe() {}

    public static boolean isValidUsername(String name) {
        return name != null && USERNAME.matcher(name).matches();
    }

    public static boolean isSafeId(String id) {
        return id != null && ID.matcher(id).matches() && !id.contains("..") && !id.endsWith(" ") && !id.endsWith(".");
    }

    public static String requireSafeId(String id, String what) {
        if (!isSafeId(id)) throw new SecurityException("Refusing unsafe " + what + ": " + id);
        return id;
    }

    public static String requireValidMainClass(String mainClass) {
        if (mainClass == null || !MAIN_CLASS.matcher(mainClass.trim()).matches()) {
            throw new SecurityException("Refusing invalid or unsafe Java mainClass: " + mainClass);
        }
        return mainClass.trim();
    }

    public static boolean isValidSha1Hex(String sha1) {
        return sha1 != null && SHA1_HEX.matcher(sha1.trim()).matches();
    }

    public static void requireHttps(String url) {
        if (url == null || url.isBlank()) {
            throw new SecurityException("Refusing empty download URL.");
        }
        try {
            URI u = URI.create(url.trim());
            if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost() == null) {
                throw new SecurityException("Refusing non-HTTPS download: " + url);
            }
        } catch (IllegalArgumentException e) {
            throw new SecurityException("Refusing malformed download URL: " + url, e);
        }
    }

    public static void requireTrustedGameUrl(String url) {
        requireHttps(url);
        URI u = URI.create(url.trim());
        String host = u.getHost().toLowerCase(Locale.ROOT);
        if (!TRUSTED_GAME_HOSTS.contains(host) && !host.endsWith(".mojang.com") && !host.endsWith(".minecraft.net")) {
            throw new SecurityException("Refusing untrusted game download host: " + host);
        }
    }

    public static boolean isTrustedFileHost(String url) {
        try {
            URI u = URI.create(url);
            return "https".equalsIgnoreCase(u.getScheme()) && u.getHost() != null
                    && TRUSTED_FILE_HOSTS.contains(u.getHost().toLowerCase(Locale.ROOT));
        } catch (Exception e) {
            return false;
        }
    }

    public static Path resolveInside(Path base, String rel) {
        if (rel == null || rel.isBlank() || rel.indexOf(':') >= 0 || rel.indexOf('\0') >= 0) {
            throw new SecurityException("Unsafe path: " + rel);
        }
        String normalizedRel = rel.replace('\\', '/');
        if (normalizedRel.startsWith("/")) {
            throw new SecurityException("Unsafe absolute path: " + rel);
        }
        for (String seg : normalizedRel.split("/")) {
            if ("..".equals(seg)) {
                throw new SecurityException("Path traversal segment refused: " + rel);
            }
        }
        Path b = base.toAbsolutePath().normalize();
        Path r = b.resolve(normalizedRel).normalize();
        if (!r.startsWith(b) || r.equals(b)) throw new SecurityException("Path escapes its folder: " + rel);
        return r;
    }

    public static String systemExe(String relativeToSystem32) {
        String root = System.getenv("SystemRoot");
        if (root == null || root.isBlank()) root = "C:\\Windows";
        return root + "\\System32\\" + relativeToSystem32;
    }

    public static String windowsExe(String relativeToWindows) {
        String root = System.getenv("SystemRoot");
        if (root == null || root.isBlank()) root = "C:\\Windows";
        return root + "\\" + relativeToWindows;
    }

    private static final Set<String> SAFE_EXACT_MODULE_TARGETS = Set.of(
            "ALL-MODULE-PATH",
            "ALL-UNNAMED",
            "java.base/java.util.jar",
            "java.base/java.lang",
            "java.base/java.lang.invoke",
            "java.base/java.nio",
            "java.base/java.io",
            "java.base/java.util",
            "java.base/sun.security.util",
            "jdk.naming.dns/com.sun.jndi.dns",
            "cpw.mods.securejarhandler"
    );

    /**
     * Strict allow-list for JVM arguments parsed from versionJson's arguments.jvm.
     * Prevents malicious version JSONs from injecting arbitrary JVM flags, agents, or properties.
     */
    public static boolean isAllowedVersionJsonJvmArg(String tok) {
        if (tok == null || tok.isBlank()) return false;
        String t = tok.trim();
        String lower = t.toLowerCase(Locale.ROOT);
        // Exact values used by Mojang and Forge version files.
        if (lower.equals("-dos.name=windows 10") || lower.matches("-dos\\.version=\\d+(\\.\\d+)*")
                || lower.equals("-djava.net.preferipv6addresses=system")
                || lower.equals("-xx:heapdumppath=mojangtricksinteldriversforperformance_javaw.exe_minecraft.exe.heapdump")) {
            return true;
        }
        if (lower.equals("-xstartonfirstthread")
                || lower.equals("-xx:+useg1gc")
                || lower.equals("-xx:+useparalleloldgc")
                || lower.equals("-xx:+useconcmarksweepgc")
                || lower.equals("-xx:+usezgc")
                || lower.equals("-xx:+unlockexperimentalvmoptions")
                || lower.equals("-xx:+cmsincrementalmode")
                || lower.equals("-xx:-useadaptivesizepolicy")
                || lower.equals("-p")
                || lower.equals("--add-modules")
                || lower.equals("--add-opens")
                || lower.equals("--add-exports")
                || lower.equals("--module-path")
                || lower.equals("--enable-native-access")) {
            return true;
        }
        if (lower.matches("^-xs[ms]\\d+[kmg]?$") || lower.matches("^-xmn\\d+[kmg]?$")) {
            return true;
        }
        if (lower.startsWith("-xx:+use") && lower.endsWith("gc")) {
            return true;
        }
        if (lower.startsWith("-xx:maxgcpausemillis=") || lower.startsWith("-xx:g1")
                || lower.startsWith("-xx:initiatingheapoccupancypercent=")
                || lower.startsWith("-xx:survivorratio=")
                || lower.startsWith("-xx:maxtenuringthreshold=")
                || lower.startsWith("-xx:+parallelrefprocenabled")
                || lower.startsWith("-xx:+perfdisablesharedmem")) {
            return true;
        }
        if (lower.startsWith("-dorg.lwjgl.")
                || lower.startsWith("-djna.")
                || lower.startsWith("-dminecraft.")
                || lower.startsWith("-dfml.")
                || lower.startsWith("-dforge.")
                || lower.startsWith("-dneoforge.")
                || lower.startsWith("-dignorelist=")
                || lower.startsWith("-dmergemodules=")
                || lower.startsWith("-dlibrarydirectory=")
                || lower.startsWith("-dlegacyclasspath=")
                || lower.startsWith("-djava.net.preferipv4stack=")
                || lower.startsWith("-dio.netty.native.workdir=")
                || lower.startsWith("-dstdout.encoding=")
                || lower.startsWith("-dsun.stdout.encoding=")
                || lower.startsWith("-dfabric.")
                || lower.startsWith("-dquilt.")) {
            return !lower.startsWith("-dlog4j2.formatmsgnolookups=");
        }
        if (lower.startsWith("--module-path=")) {
            return isLibraryPathList(t.substring(t.indexOf('=') + 1));
        }
        if (lower.startsWith("--enable-native-access=")) {
            String rhs = t.substring(t.indexOf('=') + 1).trim();
            return "ALL-UNNAMED".equals(rhs) || "ALL-MODULE-PATH".equals(rhs);
        }
        if (lower.startsWith("--add-opens=") || lower.startsWith("--add-exports=") || lower.startsWith("--add-modules=")) {
            int eq = t.indexOf('=');
            String rhs = t.substring(eq + 1);
            return rhs.contains("java.base/") || rhs.contains("ALL-MODULE-PATH") || rhs.contains("ALL-UNNAMED")
                    || rhs.contains("jdk.naming.dns/") || SAFE_EXACT_MODULE_TARGETS.contains(rhs);
        }
        if (!t.startsWith("-")) {
            if (SAFE_EXACT_MODULE_TARGETS.contains(t)) {
                return true;
            }
            if (t.matches("^[A-Za-z0-9_.]+/[A-Za-z0-9_.]+=(?:ALL-UNNAMED|ALL-MODULE-PATH|[A-Za-z0-9_.]+)$")) {
                return true;
            }
            // Allow -p / --module-path lists only if every entry stays inside LauncherConfig.LIBRARIES_DIR
            return isLibraryPathList(t);
        }
        return false;
    }

    private static boolean isLibraryPathList(String t) {
        if (t == null || (!t.endsWith(".jar") && !t.contains(java.io.File.pathSeparator)) || t.contains("..")) {
            return false;
        }
        Path libsBase = LauncherConfig.LIBRARIES_DIR.toAbsolutePath().normalize();
        for (String part : t.split(java.util.regex.Pattern.quote(java.io.File.pathSeparator))) {
            if (part.isBlank()) continue;
            Path resolved;
            try {
                resolved = Path.of(part).toAbsolutePath().normalize();
            } catch (Exception e) {
                return false;
            }
            if (!resolved.startsWith(libsBase)) {
                return false;
            }
        }
        return true;
    }

    public static List<String> sanitizeExtraJvmArgs(String raw) {
        List<String> safe = new ArrayList<>();
        if (raw == null || raw.isBlank()) return safe;
        List<String> tokens = splitQuotedArgs(raw);
        for (int i = 0; i < tokens.size(); i++) {
            String tok = tokens.get(i);
            if (tok.isEmpty() || !tok.startsWith("-")) continue;
            // "--add-opens a/b=c" and "--add-opens=a/b=c" mean the same; keep the value attached.
            if (tok.equals("--add-opens") || tok.equals("--add-exports") || tok.equals("--add-reads")) {
                if (i + 1 >= tokens.size() || tokens.get(i + 1).startsWith("-")) continue;
                tok = tok + "=" + tokens.get(++i);
            }
            String lower = tok.toLowerCase(Locale.ROOT);
            if (lower.startsWith("-javaagent")
                    || lower.startsWith("-agentpath")
                    || lower.startsWith("-agentlib")
                    || lower.startsWith("-xx:onerror")
                    || lower.startsWith("-xx:onoutofmemoryerror")
                    || lower.startsWith("-xx:errorfile")
                    || lower.startsWith("-xx:flags=")
                    || lower.startsWith("-xx:vmoptionsfile")
                    || lower.startsWith("-xx:+unlockdiagnosticvmoptions")
                    || lower.startsWith("-dlog4j2.formatmsgnolookups=")
                    || lower.startsWith("-xbootclasspath")
                    || lower.startsWith("--patch-module")
                    || lower.startsWith("--upgrade-module-path")
                    || lower.startsWith("--add-modules")
                    || lower.startsWith("-djava.system.class.loader=")
                    || lower.startsWith("-djava.ext.dirs=")
                    || lower.startsWith("-dsun.boot.library.path=")
                    || lower.startsWith("-djava.security.manager")
                    || lower.startsWith("-djava.library.path=")
                    || lower.startsWith("-dorg.lwjgl.librarypath=")
                    || lower.equals("-cp")
                    || lower.equals("-classpath")
                    || lower.equals("-jar")
                    || lower.equals("-m")
                    || lower.equals("--module")) {
                continue;
            }
            safe.add(tok);
        }
        return safe;
    }

    private static List<String> splitQuotedArgs(String raw) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (Character.isWhitespace(c) && !inQuotes) {
                if (!cur.isEmpty()) {
                    out.add(cur.toString());
                    cur.setLength(0);
                }
            } else {
                cur.append(c);
            }
        }
        if (!cur.isEmpty()) {
            out.add(cur.toString());
        }
        return out;
    }

    public record ProcessResult(int exitCode, String output, boolean timedOut) {}

    /**
     * Runs an external process, drains its combined stdout/stderr on a background daemon thread,
     * waits up to the given timeout FIRST, and forcibly destroys the process on timeout (B2).
     */
    public static ProcessResult runProcessWithTimeout(ProcessBuilder pb, long timeout, java.util.concurrent.TimeUnit unit)
            throws java.io.IOException, InterruptedException {
        pb.redirectErrorStream(true);
        Process p = pb.start();
        StringBuffer out = new StringBuffer();
        Thread reader = new Thread(() -> {
            try (var br = new java.io.BufferedReader(
                    new java.io.InputStreamReader(p.getInputStream(), java.nio.charset.StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (out.length() < 128 * 1024) {
                        if (!out.isEmpty()) out.append('\n');
                        out.append(line);
                    }
                }
            } catch (java.io.IOException ignored) {}
        }, "kpe-proc-drain");
        reader.setDaemon(true);
        reader.start();

        boolean finished = p.waitFor(timeout, unit);
        if (!finished) {
            p.destroyForcibly();
            reader.join(500);
            return new ProcessResult(-1, out.toString(), true);
        }
        reader.join(1000);
        return new ProcessResult(p.exitValue(), out.toString(), false);
    }
}
