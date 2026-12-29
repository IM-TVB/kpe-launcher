package site.kpeclub.launcher.launch;

import site.kpeclub.launcher.download.DownloadProgress;
import site.kpeclub.launcher.download.ModInstaller;
import site.kpeclub.launcher.util.JavaProbe;
import site.kpeclub.launcher.util.LauncherConfig;
import site.kpeclub.launcher.util.PlatformInfo.Arch;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import site.kpeclub.launcher.util.Safe;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Performance helpers and optional Old PC Mesa3D (opengl32.dll) GPU driver bypass management.
 */
public final class FpsBoost {

    /** Performance mods on Modrinth (Fabric) — similar stack to Lunar Client / Fabulously Optimized. */
    public static final List<String> FPS_MODS = List.of(
            "sodium",
            "sodium-extra",
            "lithium",
            "ferrite-core",
            "immediatelyfast",
            "entityculling",
            "clumps",
            "moreculling",
            "modernfix",
            "modernfix-mvus",
            "badoptimizations",
            "krypton",
            "ebe-reloaded",
            "dynamic-fps"
    );

    /**
     * Pinned Mesa3D Windows release from pal1000/mesa-dist-win (the official Windows binary
     * distribution linked by docs.mesa3d.org) with pinned SHA-256 verification.
     */
    private static final String MESA_ARCHIVE_URL =
            "https://github.com/pal1000/mesa-dist-win/releases/download/26.2.6/mesa3d-26.2.6-release-mingw.7z";
    private static final String MESA_ARCHIVE_SHA256 =
            "da0f71d9181b672c1918f3c342f11118c687f6059a46b16502845160733cc388";

    /**
     * Pinned standalone 7-Zip 9.20 CLI archive (7za920.zip) and 7zr.exe with pinned SHA-256 hashes.
     */
    private static final String SEVEN_ZA_ZIP_URL = "https://www.7-zip.org/a/7za920.zip";
    private static final String SEVEN_ZA_ZIP_MIRROR_URL =
            "https://sourceforge.net/projects/sevenzip/files/7-Zip/9.20/7za920.zip/download";
    private static final String SEVEN_ZA_ZIP_SHA256 =
            "2a3afe19c180f8373fa02ff00254d5394fec0349f5804e0ad2f6067854ff28ac";

    private static final String SEVEN_ZR_EXE_URL = "https://www.7-zip.org/a/7zr.exe";
    private static final String SEVEN_ZR_EXE_SHA256 =
            "a1c56fc63d58c613115c298baca7da311f021e451c4394b08323b95572c2ecb6";

    private static final String[] COMPANION_DLL_ORDER = {
            "libwinpthread-1.dll",
            "libgcc_s_seh-1.dll",
            "libgcc_s_dw2-1.dll",
            "libstdc++-6.dll",
            "libglapi.dll",
            "libgallium_wgl.dll"
    };

    private FpsBoost() {}

    /** Directory where optional Mesa3D OpenGL DLLs (opengl32.dll, libgallium_wgl.dll, libglapi.dll) live. */
    public static Path mesaDir(Arch arch) {
        return LauncherConfig.ROOT_DIR.resolve("mesa").resolve(arch == Arch.X86 ? "x86" : "x64");
    }

    /** True if Mesa3D's opengl32.dll is installed for the given CPU architecture. */
    public static boolean isMesaInstalled(Arch arch) {
        Path targetDir = mesaDir(arch);
        Path p1 = targetDir.resolve("opengl32.dll");
        if (!isValidMesaDll(p1, arch)) {
            Path p2 = LauncherConfig.ROOT_DIR.resolve("mesa").resolve("opengl32.dll");
            if (!isValidMesaDll(p2, arch)) return false;
            try {
                Files.createDirectories(targetDir);
                Files.copy(p2, p1, StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception ignored) {
                return false;
            }
        }
        // All callers must agree on whether Mesa is usable (DLLs match their SHA-256 manifest).
        return verifyMesaManifest(targetDir, arch);
    }

    private static Path mesaManifestFile(Arch arch) {
        return mesaDir(arch).resolve("mesa-sha256.properties");
    }

    private static void saveMesaDllHashes(Path targetDir, Arch arch) {
        try {
            Properties props = new Properties();
            for (Path p : walkFilesSafely(targetDir, 1)) {
                String fn = p.getFileName().toString().toLowerCase(Locale.ROOT);
                if (fn.endsWith(".dll") && matchesPeArch(p, arch)) {
                    props.setProperty(fn, sha256Hex(p));
                }
            }
            if (!props.isEmpty()) {
                try (OutputStream out = Files.newOutputStream(mesaManifestFile(arch))) {
                    props.store(out, "KPE Launcher Mesa3D DLL SHA-256 manifest");
                }
            }
        } catch (Exception ignored) {}
    }

    private static boolean verifyMesaManifest(Path dir, Arch arch) {
        try {
            Path manifest = mesaManifestFile(arch);
            if (!Files.isRegularFile(manifest)) {
                // B3: Migrate existing Mesa3D installations that predate mesa-sha256.properties (trust on first use)
                Path gl = dir.resolve("opengl32.dll");
                if (isValidMesaDll(gl, arch)) {
                    saveMesaDllHashes(dir, arch);
                    System.out.println("[Mesa3D] Created SHA-256 manifest for existing Mesa3D DLLs.");
                    return Files.isRegularFile(manifest);
                }
                return false;
            }
            Properties props = new Properties();
            try (InputStream in = Files.newInputStream(manifest)) {
                props.load(in);
            }
            String glHash = props.getProperty("opengl32.dll");
            Path gl = dir.resolve("opengl32.dll");
            if (glHash == null || !Files.isRegularFile(gl) || !glHash.equalsIgnoreCase(sha256Hex(gl))) {
                return false;
            }
            for (String fn : props.stringPropertyNames()) {
                Path dll = dir.resolve(fn);
                if (Files.isRegularFile(dll) && !props.getProperty(fn).equalsIgnoreCase(sha256Hex(dll))) {
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isValidMesaDll(Path dll, Arch arch) {
        try {
            return dll != null && Files.isRegularFile(dll) && Files.size(dll) > 80_000L && matchesPeArch(dll, arch);
        } catch (Exception e) {
            return false;
        }
    }

    public static String sha256Hex(Path file) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            try (InputStream in = Files.newInputStream(file)) {
                byte[] buf = new byte[32 * 1024];
                int n;
                while ((n = in.read(buf)) >= 0) {
                    md.update(buf, 0, n);
                }
            }
            byte[] digest = md.digest();
            StringBuilder sb = new StringBuilder(64);
            for (byte b : digest) {
                sb.append(String.format(Locale.ROOT, "%02x", b & 0xff));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IOException("Could not compute SHA-256 hash for " + file, e);
        }
    }

    /**
     * Walks a directory tree up to maxDepth without ever throwing AccessDeniedException or
     * UncheckedIOException when encountering protected Windows junctions.
     */
    private static List<Path> walkFilesSafely(Path root, int maxDepth) {
        List<Path> results = new ArrayList<>();
        if (root == null || !Files.isDirectory(root)) return results;
        try {
            Files.walkFileTree(root, EnumSet.noneOf(FileVisitOption.class), maxDepth,
                    new SimpleFileVisitor<>() {
                        @Override
                        public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                            if (!dir.equals(root) && (attrs.isSymbolicLink() || attrs.isOther())) {
                                return FileVisitResult.SKIP_SUBTREE;
                            }
                            return FileVisitResult.CONTINUE;
                        }

                        @Override
                        public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                            if (attrs.isRegularFile()) {
                                results.add(file);
                            }
                            return FileVisitResult.CONTINUE;
                        }

                        @Override
                        public FileVisitResult visitFileFailed(Path file, IOException exc) {
                            return FileVisitResult.CONTINUE;
                        }
                    });
        } catch (Throwable ignored) {
        }
        return results;
    }

    /**
     * Checks the Windows PE header of a .dll file to verify its architecture matches Arch (X64 = 0x8664, X86 = 0x014c).
     * Prevents loading a 32-bit opengl32.dll into 64-bit Java (or vice versa), which causes GLFW error 65542.
     */
    public static boolean matchesPeArch(Path dllFile, Arch arch) {
        try (RandomAccessFile raf = new RandomAccessFile(dllFile.toFile(), "r")) {
            if (raf.length() < 64) return false;
            if (raf.readUnsignedByte() != 'M' || raf.readUnsignedByte() != 'Z') return false;
            raf.seek(0x3C);
            int peOffset = Integer.reverseBytes(raf.readInt());
            if (peOffset < 0 || peOffset + 6 > raf.length()) return false;
            raf.seek(peOffset);
            if (raf.readUnsignedByte() != 'P' || raf.readUnsignedByte() != 'E'
                    || raf.readUnsignedByte() != 0 || raf.readUnsignedByte() != 0) {
                return false;
            }
            int machine = Short.toUnsignedInt(Short.reverseBytes(raf.readShort()));
            if (arch == Arch.X86) return machine == 0x014c;
            return machine == 0x8664;
        } catch (Throwable e) {
            return false;
        }
    }

    /**
     * Imports a user-selected opengl32.dll, .zip, or .7z archive containing Mesa3D DLLs
     * into %APPDATA%\.kpelauncher\mesa\<arch>\.
     */
    public static int importMesaFile(Path sourceFile, Arch arch) throws IOException {
        Path targetDir = mesaDir(arch);
        Files.createDirectories(targetDir);
        String name = sourceFile.getFileName().toString().toLowerCase(Locale.ROOT);
        int count = 0;
        if (name.endsWith(".dll")) {
            if (!matchesPeArch(sourceFile, arch)) {
                throw new IOException("That DLL does not match your " + arch.bits + "-bit Java architecture.");
            }
            Path dest = targetDir.resolve("opengl32.dll");
            Files.copy(sourceFile, dest, StandardCopyOption.REPLACE_EXISTING);
            count = 1;
            Path parent = sourceFile.getParent();
            if (parent != null && Files.isDirectory(parent)) {
                for (Path p : walkFilesSafely(parent, 1)) {
                    String fn = p.getFileName().toString().toLowerCase(Locale.ROOT);
                    if (matchesPeArch(p, arch) && isMesaRelatedDllName(fn)) {
                        try {
                            Files.copy(p, targetDir.resolve(p.getFileName().toString()), StandardCopyOption.REPLACE_EXISTING);
                            if (!fn.equals("opengl32.dll")) count++;
                        } catch (Exception ignored) {}
                    }
                }
            }
            saveMesaDllHashes(targetDir, arch);
            return count;
        } else if (name.endsWith(".zip")) {
            try (InputStream fis = Files.newInputStream(sourceFile);
                 ZipInputStream zis = new ZipInputStream(fis)) {
                ZipEntry entry;
                while ((entry = zis.getNextEntry()) != null) {
                    if (entry.isDirectory()) continue;
                    String entryName = entry.getName().replace('\\', '/');
                    String lower = entryName.toLowerCase(Locale.ROOT);
                    if (!lower.endsWith(".dll")) continue;
                    if ((lower.contains("/x86/") || lower.contains("/win32/")) && arch != Arch.X86) continue;
                    if ((lower.contains("/x64/") || lower.contains("/win64/")) && arch == Arch.X86) continue;
                    String baseName = Path.of(entryName).getFileName().toString();
                    if (!isMesaRelatedDllName(baseName.toLowerCase(Locale.ROOT))) continue;
                    Path out = Safe.resolveInside(targetDir, baseName);
                    if (Files.isSymbolicLink(out)) {
                        throw new SecurityException("Refusing to write Mesa3D DLL through symbolic link: " + out);
                    }
                    try (OutputStream outStream = Files.newOutputStream(out)) {
                        byte[] buf = new byte[32 * 1024];
                        long written = 0L;
                        int n;
                        while ((n = zis.read(buf)) > 0) {
                            written += n;
                            if (written > 128L * 1024L * 1024L) {
                                throw new SecurityException("Mesa3D DLL entry exceeds maximum allowed size (128 MB): " + baseName);
                            }
                            outStream.write(buf, 0, n);
                        }
                    }
                    if (!matchesPeArch(out, arch)) {
                        Files.deleteIfExists(out);
                    } else {
                        count++;
                    }
                }
            }
            if (!isValidMesaDll(targetDir.resolve("opengl32.dll"), arch)) {
                throw new IOException("No " + arch.bits + "-bit opengl32.dll found inside the selected .zip archive.");
            }
            saveMesaDllHashes(targetDir, arch);
            return count;
        } else if (name.endsWith(".7z")) {
            count = extractSevenZipArchive(sourceFile, targetDir, arch);
            if (!isValidMesaDll(targetDir.resolve("opengl32.dll"), arch)) {
                throw new IOException("No " + arch.bits + "-bit opengl32.dll found inside the selected .7z archive.");
            }
            saveMesaDllHashes(targetDir, arch);
            return count;
        }
        throw new IOException("Please choose an opengl32.dll file or a Mesa3D .zip / .7z archive.");
    }

    private static boolean isMesaRelatedDllName(String fn) {
        return fn.equals("opengl32.dll")
                || fn.startsWith("libgl")
                || fn.startsWith("libgallium")
                || fn.startsWith("libstdc++")
                || fn.startsWith("libgcc")
                || fn.startsWith("libwinpthread")
                || fn.equals("dxil.dll")
                || fn.equals("zink_dri.dll");
    }

    /**
     * Extracts a .7z archive into targetDir using:
     *  1. Installed 7-Zip / WinRAR or SHA-256 verified cached 7za.exe / 7zr.exe
     *  2. Windows 11+ System32\tar.exe
     *  3. Auto-downloaded SHA-256 verified standalone 7za920.zip / 7zr.exe
     */
    private static int extractSevenZipArchive(Path archiveFile, Path targetDir, Arch arch) throws IOException {
        Files.createDirectories(targetDir);
        Path tempExtract = targetDir.resolve("_extract_" + System.currentTimeMillis());
        Files.createDirectories(tempExtract);
        try {
            boolean extracted = false;

            for (String sevenZip : candidateSevenZipPaths()) {
                if (Files.isRegularFile(Path.of(sevenZip))) {
                    extracted = runArchiveExtractor(
                            List.of(sevenZip, "x", "-y", "-o" + tempExtract.toAbsolutePath(),
                                    archiveFile.toAbsolutePath().toString()),
                            tempExtract);
                    if (extracted) break;
                }
            }

            if (!extracted) {
                for (String winRar : candidateWinRarPaths()) {
                    if (Files.isRegularFile(Path.of(winRar))) {
                        extracted = runArchiveExtractor(
                                List.of(winRar, "x", "-ibck", "-y",
                                        archiveFile.toAbsolutePath().toString(),
                                        tempExtract.toAbsolutePath() + File.separator),
                                tempExtract);
                        if (extracted) break;
                    }
                }
            }

            if (!extracted) {
                extracted = runArchiveExtractor(
                        List.of(Safe.systemExe("tar.exe"), "-xf", archiveFile.toAbsolutePath().toString(),
                                "-C", tempExtract.toAbsolutePath().toString()),
                        tempExtract);
            }

            if (!extracted) {
                Path auto7z = ensureSevenZipExtractor();
                if (auto7z != null && Files.isRegularFile(auto7z)) {
                    extracted = runArchiveExtractor(
                            List.of(auto7z.toAbsolutePath().toString(), "x", "-y",
                                    "-o" + tempExtract.toAbsolutePath(),
                                    archiveFile.toAbsolutePath().toString()),
                            tempExtract);
                }
            }

            int copied = 0;
            for (Path p : walkFilesSafely(tempExtract, 5)) {
                String fn = p.getFileName().toString().toLowerCase(Locale.ROOT);
                if (!fn.endsWith(".dll") || !isMesaRelatedDllName(fn)) continue;
                String rel = tempExtract.relativize(p).toString().replace('\\', '/').toLowerCase(Locale.ROOT);
                if ((rel.contains("x86/") || rel.contains("win32/") || rel.contains("32bit")) && arch != Arch.X86) {
                    if (!matchesPeArch(p, arch)) continue;
                }
                if ((rel.contains("x64/") || rel.contains("win64/") || rel.contains("64bit")) && arch == Arch.X86) {
                    if (!matchesPeArch(p, arch)) continue;
                }
                if (matchesPeArch(p, arch)) {
                    Files.copy(p, targetDir.resolve(p.getFileName().toString()), StandardCopyOption.REPLACE_EXISTING);
                    copied++;
                }
            }
            return copied;
        } finally {
            deleteDirectoryQuietly(tempExtract);
        }
    }

    /**
     * Downloads the official standalone 7-Zip console extractor (7za920.zip or 7zr.exe) into
     * %APPDATA%\.kpelauncher\mesa\ and strictly verifies its pinned SHA-256 hash before extraction/use.
     */
    private static void copyBoundedStream(InputStream in, Path dest, long maxBytes) throws IOException {
        long written = 0L;
        try (OutputStream out = Files.newOutputStream(dest)) {
            byte[] buf = new byte[32 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                written += n;
                if (written > maxBytes) {
                    throw new SecurityException("Downloaded file exceeded maximum allowed size (" + maxBytes + " bytes).");
                }
                out.write(buf, 0, n);
            }
        }
    }

    private static Path ensureSevenZipExtractor() {
        Path toolsDir = LauncherConfig.ROOT_DIR.resolve("mesa");
        try {
            Files.createDirectories(toolsDir);
            Path sevenZa = toolsDir.resolve("7za.exe");
            Path sevenZr = toolsDir.resolve("7zr.exe");
            Path sevenZaHashFile = toolsDir.resolve("7za.exe.sha256");
            if (Files.isRegularFile(sevenZa) && Files.isRegularFile(sevenZaHashFile)) {
                String expectedZa = Files.readString(sevenZaHashFile, StandardCharsets.UTF_8).trim();
                String[] parts = expectedZa.split("\\s+");
                // Sidecar must tie 7za.exe to the pinned 7za920.zip hash as well as the extracted binary.
                if (parts.length == 2 && SEVEN_ZA_ZIP_SHA256.equalsIgnoreCase(parts[0])
                        && parts[1].equalsIgnoreCase(sha256Hex(sevenZa))) {
                    return sevenZa;
                }
            }
            if (Files.isRegularFile(sevenZr) && SEVEN_ZR_EXE_SHA256.equalsIgnoreCase(sha256Hex(sevenZr))) {
                return sevenZr;
            }

            HttpClient client = site.kpeclub.launcher.util.FileDownloader.http();

            // 1. Download versioned 7za920.zip, verify post-redirect HTTPS + 8 MB cap + pinned SHA-256, then extract 7za.exe
            for (String zipUrl : List.of(SEVEN_ZA_ZIP_URL, SEVEN_ZA_ZIP_MIRROR_URL)) {
                Path zipPart = toolsDir.resolve("7za920.zip.part");
                try {
                    Safe.requireHttps(zipUrl);
                    if (Files.isSymbolicLink(zipPart) || Files.isSymbolicLink(sevenZa)) {
                        throw new SecurityException("Refusing symbolic link in 7-Zip staging path.");
                    }
                    HttpRequest req = HttpRequest.newBuilder(URI.create(zipUrl))
                            .header("User-Agent", "KPEClubLauncher/" + site.kpeclub.launcher.download.LauncherUpdater.CURRENT_VERSION)
                            .timeout(Duration.ofSeconds(45))
                            .GET()
                            .build();
                    HttpResponse<InputStream> resp = client.send(req, HttpResponse.BodyHandlers.ofInputStream());
                    try (InputStream body = site.kpeclub.launcher.util.FileDownloader.withIdleTimeout(resp.body(), 30_000L)) {
                    Safe.requireHttps(resp.uri().toString());
                    if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                        copyBoundedStream(body, zipPart, 8L * 1024L * 1024L);
                        if (!SEVEN_ZA_ZIP_SHA256.equalsIgnoreCase(sha256Hex(zipPart))) {
                            Files.deleteIfExists(zipPart);
                            continue;
                        }
                        Path sevenZaPart = toolsDir.resolve("7za.exe.part");
                        try (InputStream fis = Files.newInputStream(zipPart);
                             ZipInputStream zis = new ZipInputStream(fis)) {
                            ZipEntry entry;
                            while ((entry = zis.getNextEntry()) != null) {
                                if (!entry.isDirectory() && entry.getName().toLowerCase(Locale.ROOT).endsWith("7za.exe")) {
                                    copyBoundedStream(zis, sevenZaPart, 8L * 1024L * 1024L);
                                    break;
                                }
                            }
                        }
                        Files.deleteIfExists(zipPart);
                        if (Files.isRegularFile(sevenZaPart) && Files.size(sevenZaPart) > 100_000L) {
                            Files.move(sevenZaPart, sevenZa, StandardCopyOption.REPLACE_EXISTING);
                            Files.writeString(sevenZaHashFile,
                                    SEVEN_ZA_ZIP_SHA256 + " " + sha256Hex(sevenZa), StandardCharsets.UTF_8);
                            Files.deleteIfExists(sevenZaPart);
                            return sevenZa;
                        }
                        Files.deleteIfExists(sevenZaPart);
                    }
                    }
                } catch (Throwable ignored) {
                    try { Files.deleteIfExists(zipPart); } catch (IOException ignored2) {}
                }
            }

            // 2. Fallback: download 7zr.exe and verify post-redirect HTTPS + 8 MB cap + pinned SHA-256
            Path zrPart = toolsDir.resolve("7zr.exe.part");
            try {
                Safe.requireHttps(SEVEN_ZR_EXE_URL);
                if (Files.isSymbolicLink(zrPart) || Files.isSymbolicLink(sevenZr)) {
                    throw new SecurityException("Refusing symbolic link in 7zr staging path.");
                }
                HttpRequest req = HttpRequest.newBuilder(URI.create(SEVEN_ZR_EXE_URL))
                        .header("User-Agent", "KPEClubLauncher/" + site.kpeclub.launcher.download.LauncherUpdater.CURRENT_VERSION)
                        .timeout(Duration.ofSeconds(45))
                        .GET()
                        .build();
                HttpResponse<InputStream> resp = client.send(req, HttpResponse.BodyHandlers.ofInputStream());
                try (InputStream body = site.kpeclub.launcher.util.FileDownloader.withIdleTimeout(resp.body(), 30_000L)) {
                    Safe.requireHttps(resp.uri().toString());
                    if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                        copyBoundedStream(body, zrPart, 8L * 1024L * 1024L);
                        if (SEVEN_ZR_EXE_SHA256.equalsIgnoreCase(sha256Hex(zrPart))) {
                            Files.move(zrPart, sevenZr, StandardCopyOption.REPLACE_EXISTING);
                            return sevenZr;
                        }
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                try { Files.deleteIfExists(zrPart); } catch (IOException ignored2) {}
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static boolean runArchiveExtractor(List<String> command, Path tempExtract) {
        try {
            Safe.ProcessResult res = Safe.runProcessWithTimeout(new ProcessBuilder(command), 60, TimeUnit.SECONDS);
            if (res.timedOut()) return false;
            for (Path f : walkFilesSafely(tempExtract, 4)) {
                if (f.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".dll")) {
                    return true;
                }
            }
            return false;
        } catch (Throwable e) {
            return false;
        }
    }

    private static List<String> candidateSevenZipPaths() {
        List<String> list = new ArrayList<>();
        String pf = System.getenv("ProgramFiles");
        String pf86 = System.getenv("ProgramFiles(x86)");
        if (pf != null) list.add(Path.of(pf, "7-Zip", "7z.exe").toString());
        if (pf86 != null) list.add(Path.of(pf86, "7-Zip", "7z.exe").toString());
        return list;
    }

    private static List<String> candidateWinRarPaths() {
        List<String> list = new ArrayList<>();
        String pf = System.getenv("ProgramFiles");
        String pf86 = System.getenv("ProgramFiles(x86)");
        if (pf != null) {
            list.add(Path.of(pf, "WinRAR", "WinRAR.exe").toString());
            list.add(Path.of(pf, "WinRAR", "UnRAR.exe").toString());
        }
        if (pf86 != null) {
            list.add(Path.of(pf86, "WinRAR", "WinRAR.exe").toString());
            list.add(Path.of(pf86, "WinRAR", "UnRAR.exe").toString());
        }
        return list;
    }

    /**
     * Ensures Mesa3D opengl32.dll is installed in %APPDATA%\.kpelauncher\mesa\<arch>\.
     * Downloads the pinned pal1000/mesa-dist-win release, verifies its SHA-256 hash,
     * and extracts opengl32.dll + libgallium_wgl.dll.
     */
    public static void ensureMesaInstalled(Arch arch,
                                           Consumer<DownloadProgress> progress,
                                           BooleanSupplier cancelled) throws Exception {
        if (isMesaInstalled(arch) && verifyMesaManifest(mesaDir(arch), arch)) {
            if (progress != null) progress.accept(new DownloadProgress(1, 1, "Mesa3D ready"));
            return;
        }

        Path targetDir = mesaDir(arch);
        Files.createDirectories(targetDir);
        Path archivePath = targetDir.resolve("mesa3d-26.2.6-release-mingw.7z");
        Path partPath = archivePath.resolveSibling(archivePath.getFileName().toString() + ".part");

        boolean needDownload = true;
        if (Files.isRegularFile(archivePath)) {
            if (MESA_ARCHIVE_SHA256.equalsIgnoreCase(sha256Hex(archivePath))) {
                needDownload = false;
            } else {
                Files.deleteIfExists(archivePath);
            }
        }

        if (needDownload) {
            HttpClient client = site.kpeclub.launcher.util.FileDownloader.http();

            HttpRequest req = HttpRequest.newBuilder(URI.create(MESA_ARCHIVE_URL))
                    .header("User-Agent", "KPEClubLauncher/" + site.kpeclub.launcher.download.LauncherUpdater.CURRENT_VERSION)
                    .timeout(Duration.ofMinutes(5))
                    .GET()
                    .build();

            Safe.requireHttps(MESA_ARCHIVE_URL);
            if (Files.isSymbolicLink(partPath) || Files.isSymbolicLink(archivePath)) {
                throw new SecurityException("Refusing symbolic link in Mesa3D staging path.");
            }
            HttpResponse<InputStream> resp = client.send(req, HttpResponse.BodyHandlers.ofInputStream());
            Safe.requireHttps(resp.uri().toString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new IOException("HTTP " + resp.statusCode() + " while downloading Mesa3D from " + MESA_ARCHIVE_URL);
            }

            long totalBytes = resp.headers().firstValueAsLong("Content-Length").orElse(55_800_000L);
            long downloaded = 0;
            long lastEmit = 0;

            try (InputStream in = site.kpeclub.launcher.util.FileDownloader.withIdleTimeout(resp.body(), 45_000L);
                 OutputStream out = Files.newOutputStream(partPath)) {
                byte[] buf = new byte[32 * 1024];
                int n;
                while ((n = in.read(buf)) >= 0) {
                    if (cancelled != null && cancelled.getAsBoolean()) {
                        throw new CancellationException("Download cancelled.");
                    }
                    out.write(buf, 0, n);
                    downloaded += n;
                    if (downloaded > 128L * 1024L * 1024L) {
                        throw new SecurityException("Mesa3D archive download exceeded 128 MB limit.");
                    }
                    long now = System.currentTimeMillis();
                    if (progress != null && (now - lastEmit > 100 || downloaded == totalBytes)) {
                        lastEmit = now;
                        progress.accept(new DownloadProgress(downloaded, Math.max(downloaded, totalBytes), "opengl32.dll"));
                    }
                }
            }

            String gotHash = sha256Hex(partPath);
            if (!MESA_ARCHIVE_SHA256.equalsIgnoreCase(gotHash)) {
                Files.deleteIfExists(partPath);
                throw new SecurityException("Mesa3D archive SHA-256 verification failed (expected "
                        + MESA_ARCHIVE_SHA256 + ", got " + gotHash + ").");
            }
            Files.move(partPath, archivePath, StandardCopyOption.REPLACE_EXISTING);
        }

        extractSevenZipArchive(archivePath, targetDir, arch);
        saveMesaDllHashes(targetDir, arch);

        if (!isMesaInstalled(arch)) {
            throw new IOException("Downloaded Mesa3D archive, but could not extract opengl32.dll.");
        }
        Files.deleteIfExists(archivePath);
    }

    /**
     * Prepares an isolated JRE shim in %APPDATA%\.kpelauncher\mesa\jre-shim-<arch>\ and stages
     * Mesa3D DLLs into nativesDir without modifying the user's own system JDK bin folder.
     */
    public static Path prepareJavaForDriverBypass(Path javaBinaryPath, Path nativesDir, Arch arch) {
        if (javaBinaryPath == null || !isMesaInstalled(arch) || !verifyMesaManifest(mesaDir(arch), arch)) return javaBinaryPath;

        Path activeMesaDir = mesaDir(arch);
        copyMesaDllsToDir(activeMesaDir, nativesDir, arch);

        Path shimmed = createWritableJreShim(javaBinaryPath, activeMesaDir, arch);
        return shimmed != null ? shimmed : javaBinaryPath;
    }

    private static boolean copyMesaDllsToDir(Path activeMesaDir, Path destDir, Arch arch) {
        if (destDir == null) return false;
        try {
            Files.createDirectories(destDir);
            for (Path p : walkFilesSafely(activeMesaDir, 1)) {
                if (p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".dll")
                        && matchesPeArch(p, arch)) {
                    Path out = destDir.resolve(p.getFileName().toString());
                    if (!Files.exists(out) || Files.size(out) != Files.size(p)) {
                        Files.copy(p, out, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            return isValidMesaDll(destDir.resolve("opengl32.dll"), arch);
        } catch (Throwable e) {
            return isValidMesaDll(destDir.resolve("opengl32.dll"), arch);
        }
    }

    private static Path createWritableJreShim(Path originalJavaExe, Path activeMesaDir, Arch arch) {
        try {
            Path origBin = originalJavaExe.toAbsolutePath().normalize().getParent();
            if (origBin == null) return null;
            Path origHome = origBin.getParent();
            if (origHome == null || !Files.isDirectory(origHome)) return null;

            String tag = Integer.toHexString(origHome.toString().toLowerCase(Locale.ROOT).hashCode());
            Path shimHome = LauncherConfig.ROOT_DIR.resolve("mesa")
                    .resolve("jre-shim-" + (arch == Arch.X86 ? "x86-" : "x64-") + tag);
            Path shimBin = shimHome.resolve("bin");
            Files.createDirectories(shimBin);

            try (var stream = Files.newDirectoryStream(origBin)) {
                for (Path p : stream) {
                    String fn = p.getFileName().toString();
                    Path dest = shimBin.resolve(fn);
                    if (Files.isRegularFile(p)) {
                        if (!Files.exists(dest) || Files.size(dest) != Files.size(p)) {
                            Files.copy(p, dest, StandardCopyOption.REPLACE_EXISTING);
                        }
                    } else if (Files.isDirectory(p) && !Files.exists(dest)) {
                        createJunction(dest, p);
                    }
                }
            }

            try (var stream = Files.newDirectoryStream(origHome)) {
                for (Path p : stream) {
                    String fn = p.getFileName().toString();
                    if (fn.equalsIgnoreCase("bin")) continue;
                    Path linkOrCopy = shimHome.resolve(fn);
                    if (Files.isRegularFile(p)) {
                        if (!Files.exists(linkOrCopy)) {
                            Files.copy(p, linkOrCopy, StandardCopyOption.REPLACE_EXISTING);
                        }
                    } else if (Files.isDirectory(p) && !Files.exists(linkOrCopy)) {
                        createJunction(linkOrCopy, p);
                    }
                }
            }

            copyMesaDllsToDir(activeMesaDir, shimBin, arch);
            Path shimExe = shimBin.resolve(originalJavaExe.getFileName().toString());
            if (Files.isRegularFile(shimExe)
                    && isValidMesaDll(shimBin.resolve("opengl32.dll"), arch)
                    && JavaProbe.probe(shimExe) != null) {
                return shimExe;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static void createJunction(Path link, Path target) {
        try {
            ProcessBuilder pb = new ProcessBuilder(
                    Safe.systemExe("WindowsPowerShell\\v1.0\\powershell.exe"),
                    "-NoProfile", "-NonInteractive", "-Command",
                    "New-Item -ItemType Junction -Path $env:KPE_JUNC_LINK -Target $env:KPE_JUNC_TARGET -Force | Out-Null"
            );
            pb.environment().put("KPE_JUNC_LINK", link.toAbsolutePath().toString());
            pb.environment().put("KPE_JUNC_TARGET", target.toAbsolutePath().toString());
            Safe.runProcessWithTimeout(pb, 5, TimeUnit.SECONDS);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Generates a tiny Java 5 (classfile version 49.0) javaagent JAR at
     * %APPDATA%\.kpelauncher\mesa\kpe-mesa-agent.jar that calls System.load(agentArgs)
     * inside premain() before Minecraft/LWJGL/GLFW loads any native libraries.
     */
    private static Path ensureMesaAgentJar() {
        Path jarPath = LauncherConfig.ROOT_DIR.resolve("mesa").resolve("kpe-mesa-agent.jar");
        try {
            if (Files.isSymbolicLink(jarPath)) {
                Files.deleteIfExists(jarPath);
            }
            // Always write the tiny deterministic agent JAR freshly so a modified file on disk is never trusted
            Files.createDirectories(jarPath.getParent());
            byte[] classBytes = buildMesaAgentClassBytes();
            String manifest = "Manifest-Version: 1.0\r\n"
                    + "Premain-Class: site.kpeclub.launcher.launch.KpeMesaAgent\r\n\r\n";
            try (OutputStream fos = Files.newOutputStream(jarPath);
                 ZipOutputStream zos = new ZipOutputStream(fos)) {
                ZipEntry mf = new ZipEntry("META-INF/MANIFEST.MF");
                zos.putNextEntry(mf);
                zos.write(manifest.getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();

                ZipEntry cls = new ZipEntry("site/kpeclub/launcher/launch/KpeMesaAgent.class");
                zos.putNextEntry(cls);
                zos.write(classBytes);
                zos.closeEntry();
            }
            return jarPath;
        } catch (Throwable e) {
            return null;
        }
    }

    private static byte[] buildMesaAgentClassBytes() throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(baos)) {
            out.writeInt(0xCAFEBABE);
            out.writeShort(0);  // minor
            out.writeShort(49); // major 49 (Java 5 — runs on Java 8, 16, 17, 21+ without StackMapTable)
            out.writeShort(15); // constant_pool_count = 14 entries + 1
            out.writeByte(1); out.writeUTF("site/kpeclub/launcher/launch/KpeMesaAgent"); // #1
            out.writeByte(7); out.writeShort(1);                                          // #2 Class #1
            out.writeByte(1); out.writeUTF("java/lang/Object");                           // #3
            out.writeByte(7); out.writeShort(3);                                          // #4 Class #3
            out.writeByte(1); out.writeUTF("premain");                                    // #5
            out.writeByte(1); out.writeUTF("(Ljava/lang/String;)V");                      // #6
            out.writeByte(1); out.writeUTF("Code");                                       // #7
            out.writeByte(1); out.writeUTF("java/lang/System");                           // #8
            out.writeByte(7); out.writeShort(8);                                          // #9 Class #8
            out.writeByte(1); out.writeUTF("load");                                       // #10
            out.writeByte(12); out.writeShort(10); out.writeShort(6);                     // #11 NameAndType #10:#6
            out.writeByte(10); out.writeShort(9); out.writeShort(11);                     // #12 Methodref #9.#11
            out.writeByte(1); out.writeUTF("java/lang/Throwable");                        // #13
            out.writeByte(7); out.writeShort(13);                                         // #14 Class #13

            out.writeShort(0x0021); // ACC_PUBLIC | ACC_SUPER
            out.writeShort(2);      // this_class
            out.writeShort(4);      // super_class
            out.writeShort(0);      // interfaces_count
            out.writeShort(0);      // fields_count
            out.writeShort(1);      // methods_count = 1

            out.writeShort(0x0009); // ACC_PUBLIC | ACC_STATIC
            out.writeShort(5);      // "premain"
            out.writeShort(6);      // "(Ljava/lang/String;)V"
            out.writeShort(1);      // attributes_count = 1 (Code)

            out.writeShort(7);      // "Code"
            out.writeInt(27);       // attribute_length
            out.writeShort(1);      // max_stack = 1
            out.writeShort(2);      // max_locals = 2
            out.writeInt(7);        // code_length = 7
            out.write(new byte[]{0x2a, (byte) 0xb8, 0x00, 0x0c, (byte) 0xb1, 0x4c, (byte) 0xb1});
            out.writeShort(1);      // exception_table_length = 1
            out.writeShort(0);      // start_pc = 0
            out.writeShort(4);      // end_pc = 4
            out.writeShort(5);      // handler_pc = 5
            out.writeShort(14);     // catch_type = #14 (Throwable)
            out.writeShort(0);      // code attributes_count = 0

            out.writeShort(0);      // class attributes_count = 0
        }
        return baos.toByteArray();
    }

    /**
     * Returns JVM flags for Old PC GPU driver bypass, including the premain Java agent and
     * LWJGL explicit OpenGL library path when Mesa3D is installed.
     */
    public static List<String> driverBypassJvmFlags(Path javaBinaryPath, Path nativesDir, Arch arch, int requiredJavaMajor) {
        List<String> flags = new ArrayList<>();
        flags.add("-Dsodium.checks.issue2561=false");
        flags.add("-Dsodium.checks.issue1486=false");
        flags.add("-Dsodium.checks.win32.intel=false");
        flags.add("-Diris.allowUnsupportedGpu=true");

        if (isMesaInstalled(arch)) {
            Path activeMesaDir = mesaDir(arch).toAbsolutePath().normalize();
            Path mesaGl = activeMesaDir.resolve("opengl32.dll");
            flags.add("-Dorg.lwjgl.opengl.libname=" + mesaGl);

            Path agentJar = ensureMesaAgentJar();
            if (agentJar != null && Files.isRegularFile(agentJar)) {
                String agentPath = agentJar.toAbsolutePath().normalize().toString();
                for (String companion : COMPANION_DLL_ORDER) {
                    Path compPath = activeMesaDir.resolve(companion);
                    if (Files.isRegularFile(compPath) && matchesPeArch(compPath, arch)) {
                        flags.add("-javaagent:" + agentPath + "=" + compPath.toAbsolutePath().normalize());
                    }
                }
                flags.add("-javaagent:" + agentPath + "=" + mesaGl);
            }
        }
        return flags;
    }

    /**
     * Populates environment variables for Mesa3D LLVMPipe software rendering across all Minecraft versions.
     * Sets MESA_GL_VERSION_OVERRIDE=3.3 ONLY on Minecraft 1.17+ (requiredJavaMajor >= 16) while preserving
     * Compatibility Profile on Minecraft 1.16.5 and older.
     */
    public static void applyDriverBypassEnv(Map<String, String> env, Path nativesDir, Arch arch, int requiredJavaMajor) {
        if (env == null) return;
        env.put("GALLIUM_DRIVER", "llvmpipe");
        env.put("LIBGL_ALWAYS_SOFTWARE", "1");
        env.put("MESA_NO_ERROR", "1");
        // Faster CPU software rasterization for Minecraft's pixel-art textures (skips slow CPU bilinear/mipmap filtering)
        env.put("LP_PERF", "no_mipmap,no_linear,no_rho_approx");
        env.put("LP_NUM_THREADS", String.valueOf(Math.max(1, Runtime.getRuntime().availableProcessors())));

        if (requiredJavaMajor >= 16) {
            env.put("MESA_GL_VERSION_OVERRIDE", "3.3");
            env.put("MESA_GLSL_VERSION_OVERRIDE", "330");
        } else {
            env.remove("MESA_GL_VERSION_OVERRIDE");
            env.remove("MESA_GLSL_VERSION_OVERRIDE");
        }

        // Prepend activeMesaDir and nativesDir to PATH (handling Windows case-insensitive Path key)
        String pathKey = "PATH";
        for (String k : env.keySet()) {
            if (k.equalsIgnoreCase("PATH")) {
                pathKey = k;
                break;
            }
        }
        String existingPath = env.getOrDefault(pathKey, "");
        StringBuilder newPath = new StringBuilder();
        if (isMesaInstalled(arch)) {
            newPath.append(mesaDir(arch).toAbsolutePath().normalize()).append(File.pathSeparator);
        }
        if (nativesDir != null) {
            newPath.append(nativesDir.toAbsolutePath().normalize()).append(File.pathSeparator);
        }
        newPath.append(existingPath);
        env.put(pathKey, newPath.toString());
    }

    /**
     * Removes staged Mesa3D DLL copies from nativesDir, GAME_DIR, runtimes, and JRE shim folders
     * when the user turns OFF "Bypass unsupported GPU driver" (while keeping .kpelauncher/mesa/<arch>/).
     */
    /**
     * Removes any staged Mesa3D DLLs from a specific natives directory so 1.16.5 and older
     * run purely on the original javaw.exe and native OpenGL 2.1 driver.
     */
    public static void removeMesaFromDir(Path dir) {
        if (dir == null || !Files.isDirectory(dir)) return;
        try {
            for (Path f : walkFilesSafely(dir, 1)) {
                String fn = f.getFileName().toString().toLowerCase(Locale.ROOT);
                if (isMesaRelatedDllName(fn)) {
                    try { Files.deleteIfExists(f); } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {}
    }

    public static void cleanupStagedMesaDlls() {
        try {
            for (String dll : new String[]{"opengl32.dll", "libgallium_wgl.dll", "libglapi.dll"}) {
                try {
                    Files.deleteIfExists(LauncherConfig.GAME_DIR.resolve(dll));
                } catch (Throwable ignored) {}
            }
            for (Path base : List.of(LauncherConfig.ROOT_DIR.resolve("runtimes"), LauncherConfig.VERSIONS_DIR)) {
                for (Path f : walkFilesSafely(base, 4)) {
                    String fn = f.getFileName().toString().toLowerCase(Locale.ROOT);
                    if (isMesaRelatedDllName(fn)) {
                        try {
                            Files.deleteIfExists(f);
                        } catch (Throwable ignored) {}
                    }
                }
            }
            Path mesaRoot = LauncherConfig.ROOT_DIR.resolve("mesa");
            if (Files.isDirectory(mesaRoot)) {
                try (var stream = Files.newDirectoryStream(mesaRoot, "jre-shim-*")) {
                    for (Path shimDir : stream) {
                        deleteDirectoryQuietly(shimDir);
                    }
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {
        }
    }

    private static void deleteDirectoryQuietly(Path dir) {
        if (dir == null || !Files.exists(dir)) return;
        try {
            Files.walkFileTree(dir, EnumSet.noneOf(FileVisitOption.class), 6,
                    new SimpleFileVisitor<>() {
                        @Override
                        public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes attrs) {
                            if (!d.equals(dir) && (attrs.isSymbolicLink() || attrs.isOther())) {
                                try { Files.deleteIfExists(d); } catch (Throwable ignored) {}
                                return FileVisitResult.SKIP_SUBTREE;
                            }
                            return FileVisitResult.CONTINUE;
                        }

                        @Override
                        public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                            try { Files.deleteIfExists(file); } catch (Throwable ignored) {}
                            return FileVisitResult.CONTINUE;
                        }

                        @Override
                        public FileVisitResult postVisitDirectory(Path d, IOException exc) {
                            try { Files.deleteIfExists(d); } catch (Throwable ignored) {}
                            return FileVisitResult.CONTINUE;
                        }

                        @Override
                        public FileVisitResult visitFileFailed(Path file, IOException exc) {
                            return FileVisitResult.CONTINUE;
                        }
                    });
        } catch (Throwable ignored) {}
    }

    /**
     * JVM flags for smooth gameplay.
     * Deliberately omits -XX:+DisableExplicitGC so mods/Netty can reclaim direct ByteBuffers.
     */
    public static List<String> jvmFlags(boolean java64) {
        return jvmFlags(java64, 4096, false);
    }

    public static List<String> jvmFlags(boolean java64, int ramMb) {
        return jvmFlags(java64, ramMb, false);
    }

    /**
     * RAM-aware JVM flags for higher, smoother FPS on both 64-bit and 32-bit Java.
     * KPE Client uses a tighter GC pause target for steadier frame pacing.
     * Deliberately omits -XX:+DisableExplicitGC so mods/Netty can reclaim direct ByteBuffers.
     */
    public static List<String> jvmFlags(boolean java64, int ramMb, boolean kpeClientMode) {
        List<String> flags = new ArrayList<>();
        int safeRam = Math.max(512, ramMb);
        int xmsMb = Math.min(safeRam, Math.max(512, safeRam / 2));
        flags.add("-Xms" + xmsMb + "M");
        flags.add("-Dsun.java2d.noddraw=true");

        // Prevent Sodium / Embeddium from falling back to the vanilla renderer on
        // false-positive GPU/driver checks. Safe on all GPUs; GameLauncher deduplicates.
        flags.add("-Dsodium.checks.issue2561=false");
        flags.add("-Dsodium.checks.issue1486=false");
        flags.add("-Dsodium.checks.win32.intel=false");
        flags.add("-Diris.allowUnsupportedGpu=true");

        if (!java64) {
            // Lightweight GC pacing for older 32-bit Java runtimes
            flags.add("-XX:+UseG1GC");
            flags.add("-XX:+ParallelRefProcEnabled");
            flags.add("-XX:MaxGCPauseMillis=50");
            return List.copyOf(flags);
        }

        int cores = Math.max(1, Runtime.getRuntime().availableProcessors());
        boolean lowCoreCpu = cores <= 2;
        String regionSize = safeRam >= 10240 ? "16M" : (safeRam >= 4096 ? "8M" : "4M");
        flags.add("-XX:+UnlockExperimentalVMOptions");
        // Keep JIT hotness counters from decaying so hot render/chunk-loop methods stay compiled.
        // Requires -XX:+UnlockDiagnosticVMOptions; supported on Java 17 and 21.
        flags.add("-XX:+UnlockDiagnosticVMOptions");
        flags.add("-XX:-UseCounterDecay");
        flags.add("-XX:+UseG1GC");
        flags.add("-XX:+TieredCompilation");
        flags.add("-XX:+UseCompressedOops");
        flags.add("-XX:+ParallelRefProcEnabled");
        flags.add("-XX:MaxGCPauseMillis=" + (kpeClientMode ? 30 : 50));
        // Cap GC worker threads on high-core CPUs: by default G1 spawns one thread per core
        // plus concurrent workers, which steals CPU time from Minecraft's render thread.
        flags.add("-XX:ParallelGCThreads=" + Math.max(1, Math.min(cores, 8)));
        flags.add("-XX:ConcGCThreads=" + (lowCoreCpu ? 1 : Math.max(1, Math.min(4, cores / 4))));
        flags.add("-XX:G1NewSizePercent=30");
        flags.add("-XX:G1MaxNewSizePercent=40");
        flags.add("-XX:G1HeapRegionSize=" + regionSize);
        flags.add("-XX:G1ReservePercent=20");
        flags.add("-XX:G1HeapWastePercent=5");
        flags.add("-XX:G1MixedGCCountTarget=4");
        flags.add("-XX:InitiatingHeapOccupancyPercent=15");
        flags.add("-XX:G1MixedGCLiveThresholdPercent=90");
        flags.add("-XX:SurvivorRatio=32");
        flags.add("-XX:MaxTenuringThreshold=1");
        flags.add("-XX:+PerfDisableSharedMem");
        if (!lowCoreCpu) {
            // Skip extra background string-dedup thread on 1-2 core CPUs
            flags.add("-XX:+UseStringDeduplication");
        }
        if (safeRam >= 4096 && !lowCoreCpu) {
            flags.add("-XX:+AlwaysPreTouch");
        }
        return List.copyOf(flags);
    }

    /**
     * Makes Windows give the game CPU time first. Uses PowerShell directly because wmic.exe is
     * deprecated/removed on modern Windows 10/11 and often blocked by endpoint security tools.
     */
    public static void setHighPriority(long pid) {
        Thread t = new Thread(() -> {
            try {
                Safe.runProcessWithTimeout(new ProcessBuilder(
                        Safe.systemExe("WindowsPowerShell\\v1.0\\powershell.exe"),
                        "-NoProfile", "-NonInteractive", "-Command",
                        "try { (Get-Process -Id " + pid + " -ErrorAction Stop).PriorityClass = 'High' } catch {}"
                ), 4, TimeUnit.SECONDS);
            } catch (Exception ignored) {
            }
        }, "kpe-priority");
        t.setDaemon(true);
        t.start();
    }

    /** Metadata for a KPE Client Fabric mod JAR bundled inside the launcher resources. */
    private record BundledKpeMod(String resourcePath, String filename, String sha256) {}

    /** Ordered whitelist of Minecraft versions supported by KPE Client mode (newest first). */
    public static final List<String> KPE_CLIENT_SUPPORTED_VERSIONS_ORDERED = List.of(
            "1.21.11",
            "1.16.5"
    );

    /** Set view of whitelisted Minecraft versions supported by KPE Client mode. */
    public static final Set<String> KPE_CLIENT_SUPPORTED_VERSIONS = Set.copyOf(KPE_CLIENT_SUPPORTED_VERSIONS_ORDERED);

    /** Bundled KPE Client mod JARs indexed by exact Minecraft version. */
    private static final Map<String, BundledKpeMod> BUNDLED_KPE_CLIENT_MODS = Map.of(
            "1.16.5", new BundledKpeMod(
                    "/mods/kpeclient-1.16.5-1.2.98.jar",
                    "kpeclient-1.16.5-1.2.98.jar",
                    "8c359818a4cc8d65e78612e79592b359ddb69c31fd539e4f9d0c2c74c6ad31e6"
            ),
            "1.21.11", new BundledKpeMod(
                    "/mods/kpeclient-1.21.11-1.2.99.jar",
                    "kpeclient-1.21.11-1.2.99.jar",
                    "19aa7c696fa1f11b953ccbabc8e694f95cb4fcbc51f6b9fdfafc71056aa9f956"
            )
    );

    /** Old, version-less KPE Client JAR filenames (pre 1.2.x layout) cleaned up so they never collide. */
    private static final List<String> LEGACY_KPE_CLIENT_FILENAMES = List.of(
            "kpeclient-1.2.96.jar",
            "kpeclient-1.2.97.jar",
            "kpeclient-1.2.98.jar",
            "kpeclient-1.0.0.jar",
            "kpeclient-1.1.0.jar",
            "kpeclient-1.2.4.jar",
            "kpeclient-1.2.11.jar",
            "kpeclient-1.2.30.jar",
            "kpeclient-1.2.44.jar",
            "kpeclient-1.2.58.jar",
            "kpeclient-1.2.66.jar",
            "kpeclient-1.2.69.jar",
            "kpeclient-1.2.76.jar",
            "kpeclient-1.2.77.jar",
            "kpeclient-1.2.80.jar",
            "kpeclient-1.2.83.jar",
            "kpeclient-1.2.86.jar",
            "kpeclient-1.2.87.jar",
            "kpeclient-1.2.89.jar",
            "kpeclient-1.2.96.jar"
    );

    /** True for the bundled, currently-shipped KPE Client JAR filename. */
    private static boolean isCurrentBundledKpeFilename(String fileName) {
        for (BundledKpeMod m : BUNDLED_KPE_CLIENT_MODS.values()) {
            if (m.filename().equalsIgnoreCase(fileName)) return true;
        }
        return false;
    }

    /**
     * Lists the KPE Client JAR(s) installed in {@code modsDir} for {@code minecraftVersion}:
     * the bundled filename plus any older {@code kpeclient-<mc>-*.jar} build of the same version.
     */
    private static List<Path> installedKpeJarsFor(String minecraftVersion, Path modsDir) {
        List<Path> jars = new ArrayList<>();
        if (minecraftVersion == null || minecraftVersion.isBlank() || modsDir == null || !Files.isDirectory(modsDir)) {
            return jars;
        }
        BundledKpeMod mod = BUNDLED_KPE_CLIENT_MODS.get(minecraftVersion);
        if (mod != null) {
            Path bundled = Safe.resolveInside(modsDir, mod.filename());
            if (Files.isRegularFile(bundled)) jars.add(bundled);
        }
        String prefix = "kpeclient-" + minecraftVersion.toLowerCase(Locale.ROOT) + "-";
        try (var stream = Files.list(modsDir)) {
            stream.filter(Files::isRegularFile).forEach(p -> {
                String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
                if (n.startsWith(prefix) && n.endsWith(".jar") && !jars.contains(p)) {
                    jars.add(p);
                }
            });
        } catch (IOException ignored) {
        }
        return jars;
    }

    /** Returns {@code true} if {@code minecraftVersion} is whitelisted for KPE Client mode. */
    public static boolean isKpeClientSupportedVersion(String minecraftVersion) {
        return minecraftVersion != null && KPE_CLIENT_SUPPORTED_VERSIONS.contains(minecraftVersion);
    }

    /** Returns {@code true} if a bundled KPE Client JAR is shipped for {@code minecraftVersion}. */
    /**
     * Extracts the bundled KPE Client JAR for {@code minecraftVersion} into a private launcher cache
     * directory ({@code .kpelauncher/kpe-client-mods/}) and verifies its SHA-256 hash. Used with
     * {@code -Dfabric.addMods=} when the player configures a custom mods folder so their folder stays clean.
     */
    public static Path extractBundledKpeClientModToCache(String minecraftVersion) throws IOException {
        BundledKpeMod mod = minecraftVersion != null ? BUNDLED_KPE_CLIENT_MODS.get(minecraftVersion) : null;
        if (mod == null) return null;
        Path cacheDir = LauncherConfig.ROOT_DIR.resolve("kpe-client-mods");
        Files.createDirectories(cacheDir);
        Path target = Safe.resolveInside(cacheDir, mod.filename());
        if (Files.isRegularFile(target) && mod.sha256().equalsIgnoreCase(sha256Hex(target))) {
            return target;
        }
        try (InputStream in = FpsBoost.class.getResourceAsStream(mod.resourcePath())) {
            if (in == null) {
                throw new IOException("Bundled KPE Client mod resource not found: " + mod.resourcePath());
            }
            Path tmp = Files.createTempFile(cacheDir, "kpeclient-", ".tmp");
            try {
                Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
                String actualHash = sha256Hex(tmp);
                if (!mod.sha256().equalsIgnoreCase(actualHash)) {
                    throw new IOException("Bundled KPE Client mod SHA-256 mismatch: expected "
                            + mod.sha256() + ", got " + actualHash);
                }
                try {
                    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (IOException atomicEx) {
                    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(tmp);
            }
        }
        return target;
    }

    /**
     * Fabric API for a KPE Client launch with a custom mods folder, kept in a private cache so neither the
     * chosen folder nor the default one is touched. Returns nothing if the folder already provides it.
     */
    public static List<Path> fabricApiForCustomFolder(String mc, Path customDir) throws IOException {
        if (folderHasFabricApi(customDir)) return List.of();
        Path cache = LauncherConfig.ROOT_DIR.resolve("kpe-client-mods").resolve("api")
                .resolve(mc.replaceAll("[^A-Za-z0-9._-]", "_"));
        Exception failure = null;
        try {
            site.kpeclub.launcher.download.ModInstaller.inFolder(cache,
                    () -> new site.kpeclub.launcher.download.ModInstaller().install("fabric-api", mc, "fabric"));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Cancelled while downloading Fabric API", e);
        } catch (Exception e) {
            failure = e; // offline: a cached copy is still fine
        }
        if (Files.isDirectory(cache)) {
            try (var files = Files.list(cache)) {
                List<Path> jars = files.filter(p -> p.getFileName().toString().endsWith(".jar")).toList();
                if (!jars.isEmpty()) return jars;
            }
        }
        throw new IOException("KPE Client needs Fabric API and it could not be downloaded. Check your internet, "
                + "or put Fabric API for Minecraft " + mc + " in your custom mods folder.", failure);
    }

    static boolean folderHasFabricApi(Path dir) {
        if (dir == null || !Files.isDirectory(dir)) return false;
        try (var files = Files.list(dir)) {
            return files.filter(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar"))
                    .anyMatch(jar -> {
                        try (var zip = new java.util.zip.ZipFile(jar.toFile())) {
                            var entry = zip.getEntry("fabric.mod.json");
                            if (entry == null) return false;
                            try (var in = zip.getInputStream(entry)) {
                                String id = com.google.gson.JsonParser
                                        .parseString(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8))
                                        .getAsJsonObject().get("id").getAsString();
                                return id.equals("fabric-api") || id.equals("fabric");
                            }
                        } catch (Exception e) {
                            return false;
                        }
                    });
        } catch (IOException e) {
            return false;
        }
    }

    public static boolean hasBundledKpeClientMod(String minecraftVersion) {
        return minecraftVersion != null && BUNDLED_KPE_CLIENT_MODS.containsKey(minecraftVersion);
    }

    /**
     * Installs the bundled KPE Client mod JAR into {@code gameDir/mods/} for a supported
     * Minecraft version in KPE Client mode. Only KPE Client files for that same Minecraft
     * version are replaced/cleaned; JARs for other Minecraft versions are left alone (Fabric
     * ignores them), and nothing is deleted when no bundled JAR exists for this version.
     *
     * @return {@code true} if the bundled JAR was extracted or replaced, {@code false} if
     *         no bundled JAR exists for this version or the matching file is already present.
     */
    public static boolean installBundledKpeClientMod(String minecraftVersion, Path gameDir) throws IOException {
        Path root = gameDir != null ? gameDir : LauncherConfig.GAME_DIR;
        Path modsDir = Safe.resolveInside(root, "mods");
        BundledKpeMod mod = minecraftVersion != null ? BUNDLED_KPE_CLIENT_MODS.get(minecraftVersion) : null;
        if (mod == null) {
            return false;
        }

        // Remove version-less legacy names and older builds of THIS Minecraft version so Fabric
        // never loads two kpeclient mods at once. Other Minecraft versions' JARs are left untouched.
        if (Files.isDirectory(modsDir)) {
            for (String legacyName : LEGACY_KPE_CLIENT_FILENAMES) {
                Files.deleteIfExists(Safe.resolveInside(modsDir, legacyName));
            }
            for (Path old : installedKpeJarsFor(minecraftVersion, modsDir)) {
                String name = old.getFileName().toString();
                if (!name.equalsIgnoreCase(mod.filename()) && !isCurrentBundledKpeFilename(name)) {
                    Files.deleteIfExists(old);
                }
            }
        }

        Files.createDirectories(modsDir);
        Path target = Safe.resolveInside(modsDir, mod.filename());

        if (Files.isRegularFile(target)) {
            String existingHash = sha256Hex(target);
            if (mod.sha256().equalsIgnoreCase(existingHash)) {
                if (root.toAbsolutePath().normalize().equals(LauncherConfig.GAME_DIR.toAbsolutePath().normalize())) {
                    LauncherConfig.markKpeClientInstalled(minecraftVersion);
                }
                return false;
            }
        }

        try (InputStream in = FpsBoost.class.getResourceAsStream(mod.resourcePath())) {
            if (in == null) {
                throw new IOException("Bundled KPE Client mod resource not found: " + mod.resourcePath());
            }
            Path tmp = Files.createTempFile(modsDir, "kpeclient-", ".tmp");
            try {
                Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
                String actualHash = sha256Hex(tmp);
                if (!mod.sha256().equalsIgnoreCase(actualHash)) {
                    throw new IOException("Bundled KPE Client mod SHA-256 mismatch: expected "
                            + mod.sha256() + ", got " + actualHash);
                }
                try {
                    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (IOException atomicEx) {
                    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(tmp);
            }
        }
        if (root.toAbsolutePath().normalize().equals(LauncherConfig.GAME_DIR.toAbsolutePath().normalize())) {
            LauncherConfig.markKpeClientInstalled(minecraftVersion);
        }
        return true;
    }

    /**
     * Detects supported Minecraft versions that currently have a KPE Client mod JAR in
     * {@code gameDir/mods/} (either the bundled filename or a {@code kpeclient-<mc>-*.jar} match).
     */
    public static Set<String> detectInstalledKpeClientModVersions(Path gameDir) {
        Set<String> found = new java.util.LinkedHashSet<>();
        Path root = gameDir != null ? gameDir : LauncherConfig.GAME_DIR;
        Path modsDir = Safe.resolveInside(root, "mods");
        if (!Files.isDirectory(modsDir)) {
            return found;
        }
        for (var entry : BUNDLED_KPE_CLIENT_MODS.entrySet()) {
            Path p = Safe.resolveInside(modsDir, entry.getValue().filename());
            if (Files.isRegularFile(p)) {
                found.add(entry.getKey());
            }
        }
        try (var stream = Files.list(modsDir)) {
            stream.filter(Files::isRegularFile).forEach(p -> {
                String name = p.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
                if (!name.startsWith("kpeclient-") || !name.endsWith(".jar")) return;
                for (String mcVer : KPE_CLIENT_SUPPORTED_VERSIONS_ORDERED) {
                    if (name.startsWith("kpeclient-" + mcVer.toLowerCase(java.util.Locale.ROOT) + "-")) {
                        found.add(mcVer);
                    }
                }
            });
        } catch (IOException ignored) {
        }
        return found;
    }

    /**
     * KPE Client JARs installed in the default game directory for {@code minecraftVersion}
     * (bundled filename plus any older {@code kpeclient-<mc>-*.jar} builds).
     */
    public static List<Path> getInstalledKpeClientModFiles(String minecraftVersion, Path gameDir) {
        Path root = gameDir != null ? gameDir : LauncherConfig.GAME_DIR;
        return installedKpeJarsFor(minecraftVersion, Safe.resolveInside(root, "mods"));
    }

    /** Returns the on-disk size in bytes of the installed KPE Client JAR(s) for {@code minecraftVersion}, or 0 if not present. */
    public static long getInstalledKpeClientModSizeBytes(String minecraftVersion, Path gameDir) {
        long total = 0L;
        for (Path jar : getInstalledKpeClientModFiles(minecraftVersion, gameDir)) {
            try {
                total += Files.size(jar);
            } catch (IOException ignored) {
            }
        }
        return total;
    }

    /** Removes bundled or version-matched KPE Client mod JAR(s) for a specific Minecraft version from {@code gameDir/mods/}. */
    public static int removeBundledKpeClientModForVersion(String minecraftVersion, Path gameDir) throws IOException {
        if (minecraftVersion == null || minecraftVersion.isBlank()) return 0;
        Path root = gameDir != null ? gameDir : LauncherConfig.GAME_DIR;
        Path modsDir = Safe.resolveInside(root, "mods");
        if (!Files.isDirectory(modsDir)) return 0;
        int removed = 0;
        BundledKpeMod mod = BUNDLED_KPE_CLIENT_MODS.get(minecraftVersion);
        if (mod != null) {
            Path target = Safe.resolveInside(modsDir, mod.filename());
            if (Files.isRegularFile(target) && Files.deleteIfExists(target)) {
                removed++;
            }
        }
        String prefix = "kpeclient-" + minecraftVersion.toLowerCase(java.util.Locale.ROOT) + "-";
        try (var stream = Files.list(modsDir)) {
            List<Path> matches = stream.filter(Files::isRegularFile)
                    .filter(p -> {
                        String n = p.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
                        return n.startsWith(prefix) && n.endsWith(".jar");
                    })
                    .toList();
            for (Path p : matches) {
                if (Files.deleteIfExists(p)) {
                    removed++;
                }
            }
        }
        return removed;
    }

    /**
     * Removes the KPE Client mod JARs that the launcher placed in {@code gameDir/mods/}
     * (the currently bundled filenames plus version-less legacy names) so launching with
     * Vanilla, Fabric, Forge, NeoForge, OptiFine, or Quilt never loads {@code kpeclient}.
     * KPE Client JARs for other Minecraft versions are kept: Fabric ignores mods that target
     * a different Minecraft version, and the user may still want them for a later KPE launch.
     *
     * @return number of KPE Client JARs removed.
     */
    public static int removeBundledKpeClientMods(Path gameDir) throws IOException {
        Path root = gameDir != null ? gameDir : LauncherConfig.GAME_DIR;
        Path modsDir = Safe.resolveInside(root, "mods");
        if (!Files.isDirectory(modsDir)) {
            return 0;
        }
        int removed = 0;
        for (String legacyName : LEGACY_KPE_CLIENT_FILENAMES) {
            Path legacy = Safe.resolveInside(modsDir, legacyName);
            if (Files.isRegularFile(legacy) && Files.deleteIfExists(legacy)) {
                removed++;
            }
        }
        for (BundledKpeMod mod : BUNDLED_KPE_CLIENT_MODS.values()) {
            Path target = Safe.resolveInside(modsDir, mod.filename());
            if (Files.isRegularFile(target) && Files.deleteIfExists(target)) {
                removed++;
            }
        }
        return removed;
    }

    /** Downloads the FPS mods (and their required dependencies like Fabric API) for this Minecraft
     *  version into the mods folder and registers them in ModInstaller. */
    public static List<String> installFpsMods(String minecraftVersion) throws IOException, InterruptedException {
        ModInstaller installer = new ModInstaller();
        List<String> installed = new ArrayList<>();
        IOException lastError = null;
        for (String slug : FPS_MODS) {
            if ("modernfix".equals(slug)
                    && ModInstaller.isInstalledFor("modernfix-mvus", minecraftVersion, "fabric")) {
                continue;
            }
            if ("modernfix-mvus".equals(slug)
                    && (installed.contains("modernfix") || ModInstaller.isInstalledFor("modernfix", minecraftVersion, "fabric"))) {
                continue;
            }
            // Skip the Modrinth API round-trip when the mod is already installed for this version.
            // Saves 13+ network requests on every KPE Client launch while keeping the same result.
            if (ModInstaller.isInstalledFor(slug, minecraftVersion, "fabric")) {
                installed.add(slug);
                continue;
            }
            try {
                List<String> files = installer.install(slug, minecraftVersion);
                if (!files.isEmpty() || ModInstaller.isInstalledFor(slug, minecraftVersion, "fabric")) {
                    installed.add(slug);
                }
            } catch (IOException e) {
                if (e.getMessage() == null || !e.getMessage().startsWith("This mod has no")) {
                    lastError = e;
                }
            }
        }
        if (installed.isEmpty() && lastError != null) {
            throw lastError;
        }
        return installed;
    }

    private static final com.google.gson.Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().create();

    /**
     * Unlocks the frame-rate cap in options.txt so FPS Boost / KPE Client can actually reach high
     * FPS. VSync and a 60 FPS cap are Minecraft defaults and silently throttle every other boost.
     * Preserves a higher maxFps the player set themselves; writes only when something changes.
     */
    public static void applyFpsOptions(Path gameDir) {
        applyFpsOptions(gameDir, false);
    }

    /**
     * Unlocks the frame-rate cap in options.txt so FPS Boost / KPE Client can actually reach high
     * FPS. VSync and a 60 FPS cap are Minecraft defaults and silently throttle every other boost.
     * Preserves a higher maxFps the player set themselves; writes only when something changes.
     *
     * In KPE Client mode, also caps simulationDistance at 6 once (one-time marker so a player who
     * raises it later in-game is not fought on every launch). Simulation distance controls how far
     * entities/blocks tick in singleplayer; 12 chunks costs ~4x the tick area of 6 with almost no
     * visible difference, while multiplayer uses the server's simulation distance anyway.
     */
    public static void applyFpsOptions(Path gameDir, boolean kpeClientMode) {
        try {
            Path root = gameDir != null ? gameDir : LauncherConfig.GAME_DIR;
            Path file = Safe.resolveInside(root, "options.txt");
            List<String> lines = Files.isRegularFile(file)
                    ? new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8)) : new ArrayList<>();
            boolean changed = false;
            int vsyncIdx = -1, maxFpsIdx = -1, simDistIdx = -1;
            for (int i = 0; i < lines.size(); i++) {
                if (vsyncIdx < 0 && lines.get(i).startsWith("enableVsync:")) vsyncIdx = i;
                if (maxFpsIdx < 0 && lines.get(i).startsWith("maxFps:")) maxFpsIdx = i;
                if (simDistIdx < 0 && lines.get(i).startsWith("simulationDistance:")) simDistIdx = i;
            }
            if (vsyncIdx >= 0) {
                if (!"false".equals(lines.get(vsyncIdx).substring("enableVsync:".length()).trim())) {
                    lines.set(vsyncIdx, "enableVsync:false");
                    changed = true;
                }
            } else {
                lines.add("enableVsync:false");
                changed = true;
            }
            if (maxFpsIdx >= 0) {
                String v = lines.get(maxFpsIdx).substring("maxFps:".length()).trim();
                int current;
                try {
                    current = Integer.parseInt(v);
                } catch (NumberFormatException e) {
                    current = -1;
                }
                if (current < 260) {
                    lines.set(maxFpsIdx, "maxFps:260");
                    changed = true;
                }
            } else {
                lines.add("maxFps:260");
                changed = true;
            }
            if (kpeClientMode) {
                Path simMarker = Safe.resolveInside(root, "config/.kpe-simdist-v1.done");
                if (!Files.exists(simMarker)) {
                    if (simDistIdx >= 0) {
                        String v = lines.get(simDistIdx).substring("simulationDistance:".length()).trim();
                        int current;
                        try {
                            current = Integer.parseInt(v);
                        } catch (NumberFormatException e) {
                            current = -1;
                        }
                        if (current > 6) {
                            lines.set(simDistIdx, "simulationDistance:6");
                            changed = true;
                        }
                    } else {
                        lines.add("simulationDistance:6");
                        changed = true;
                    }
                    Files.createDirectories(simMarker.getParent());
                    Files.writeString(simMarker, "");
                }
            }
            if (changed) {
                Files.createDirectories(file.getParent());
                Files.write(file, lines, StandardCharsets.UTF_8);
            }
        } catch (Exception ignored) {
        }
    }

    /**
     * Ensures the legacy Unicode glyph font is enabled in 1.16.5's options.txt so Khmer/Unicode
     * hologram text from modern servers renders properly instead of "????". Newer Minecraft
     * versions load Unicode glyphs automatically.
     *
     * <p>Re-applied on every 1.16.5 KPE Client launch (not once): another game session that is
     * still open or exits a moment after the write re-saves its own options.txt with
     * {@code forceUnicodeFont:false}, so a one-shot marker would leave the value stale. The
     * bundled 1.16.5 mod additionally enforces the option in-game, which closes the race fully.
     */
    public static void enableUnicodeFont(Path gameDir) {
        try {
            Path root = gameDir != null ? gameDir : LauncherConfig.GAME_DIR;
            Path file = Safe.resolveInside(root, "options.txt");
            List<String> lines = Files.isRegularFile(file)
                    ? new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8)) : new ArrayList<>();
            int idx = -1;
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).startsWith("forceUnicodeFont:")) {
                    idx = i;
                    break;
                }
            }
            boolean changed = false;
            if (idx >= 0) {
                if (!"true".equals(lines.get(idx).substring("forceUnicodeFont:".length()).trim())) {
                    lines.set(idx, "forceUnicodeFont:true");
                    changed = true;
                }
            } else {
                lines.add("forceUnicodeFont:true");
                changed = true;
            }
            if (changed) {
                Files.createDirectories(file.getParent());
                Files.write(file, lines, StandardCharsets.UTF_8);
            }
        } catch (Exception ignored) {
        }
    }

    /** KPE Client FPS toggles guaranteed on launch; visual-heavy toggles stay opt-in in the mod menu. */
    private static final Map<String, Boolean> KPE_FPS_DEFAULTS = Map.ofEntries(
            Map.entry("fpsBoost", true),
            Map.entry("fpsBoostNoClouds", true),
            Map.entry("fpsBoostMinimalParticles", true),
            Map.entry("fpsBoostNoEntityShadows", true),
            Map.entry("fpsBoostBiomeBlend", true),
            Map.entry("fpsBoostIdleCap", true),
            Map.entry("fpsBoostDynamicRd", true),
            Map.entry("fpsBoostSmartAnim", true),
            Map.entry("fpsBoostNoWeather", true),
            Map.entry("fpsBoostFastLeaves", true),
            Map.entry("fpsBoostFastGraphics", true),
            Map.entry("fpsBoostFastLight", true),       // AO off — ships false in the mod
            Map.entry("fpsBoostEntityTickCull", true),
            Map.entry("fpsBoostNoEffects", true),
            Map.entry("fpsBoostSmartSound", true),
            Map.entry("fpsBoostNoSky", false),
            Map.entry("fpsBoostCloserFog", false)
    );

    /**
     * Auto-tunes Sodium, Sodium Extra, MoreCulling and ImmediatelyFast configs for maximum FPS
     * and smooth frame pacing, and additionally tunes KPE Client's own config in KPE mode.
     * Existing configs are upgraded in place without discarding the player's other choices.
     */
    public static void applyOptimizedModConfigs(Path gameDir) {
        applyOptimizedModConfigs(gameDir, false, false);
    }

    public static void applyOptimizedModConfigs(Path gameDir, boolean forceOverwrite) {
        applyOptimizedModConfigs(gameDir, forceOverwrite, false);
    }

    public static void applyOptimizedModConfigs(Path gameDir, boolean forceOverwrite, boolean kpeClientMode) {
        Path root = gameDir != null ? gameDir : LauncherConfig.GAME_DIR;
        Path configDir = Safe.resolveInside(root, "config");
        try {
            Files.createDirectories(configDir);
            tuneSodiumConfig(Safe.resolveInside(configDir, "sodium-options.json"), forceOverwrite);
            tuneSodiumExtraConfig(Safe.resolveInside(configDir, "sodium-extra-options.json"), forceOverwrite);
            tuneMoreCullingConfig(Safe.resolveInside(configDir, "moreculling.toml"), forceOverwrite);
            tuneImmediatelyFastConfig(Safe.resolveInside(configDir, "immediatelyfast.json"));
            // Previously only missing config files were tuned, so existing installations never
            // received performance fixes. Idempotently upgrade existing files in place as well.
            ensureSodiumPerfKeys(Safe.resolveInside(configDir, "sodium-options.json"));
            ensureSodiumExtraPerfKeys(Safe.resolveInside(configDir, "sodium-extra-options.json"));
            ensureMoreCullingPerfKeys(Safe.resolveInside(configDir, "moreculling.toml"));
            ensureImmediatelyFastPerfKeys(Safe.resolveInside(configDir, "immediatelyfast.json"));
            if (kpeClientMode || forceOverwrite) {
                tuneKpeClientConfig(Safe.resolveInside(configDir, "kpeclient.json"), forceOverwrite);
                tuneModernFixConfig(Safe.resolveInside(configDir, "modernfix-mixins.properties"), forceOverwrite);
                tuneBadOptimizationsConfig(Safe.resolveInside(configDir, "badoptimizations.txt"), forceOverwrite);
            }
        } catch (Exception ignored) {
        }
    }

    private static JsonObject readJsonObject(Path file) {
        try {
            if (!Files.isRegularFile(file)) return new JsonObject();
            JsonElement parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
            return parsed != null && parsed.isJsonObject() ? parsed.getAsJsonObject() : new JsonObject();
        } catch (Exception e) {
            return new JsonObject();
        }
    }

    private static boolean setBool(JsonObject obj, String key, boolean value) {
        if (obj.has(key) && obj.get(key).isJsonPrimitive()) {
            JsonElement cur = obj.get(key);
            if (cur.getAsJsonPrimitive().isBoolean() && cur.getAsBoolean() == value) return false;
        }
        obj.addProperty(key, value);
        return true;
    }

    private static boolean setInt(JsonObject obj, String key, int value) {
        if (obj.has(key) && obj.get(key).isJsonPrimitive()
                && obj.get(key).getAsJsonPrimitive().isNumber()
                && obj.get(key).getAsInt() == value) return false;
        obj.addProperty(key, value);
        return true;
    }

    private static int intOr(JsonObject obj, String key, int fallback) {
        try {
            if (obj.has(key) && obj.get(key).isJsonPrimitive() && obj.get(key).getAsJsonPrimitive().isNumber()) {
                return obj.get(key).getAsInt();
            }
        } catch (Exception ignored) {}
        return fallback;
    }

    private static void writeJsonIfChanged(Path file, JsonObject root, boolean changed) {
        try {
            if (changed) Files.writeString(file, PRETTY_GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    /** Upgrades an existing sodium-options.json with FPS-critical keys while preserving the rest. */
    private static void ensureSodiumPerfKeys(Path sodiumFile) {
        try {
            if (!Files.isRegularFile(sodiumFile)) return;
            JsonObject root = readJsonObject(sodiumFile);
            boolean changed = false;
            JsonObject quality = getOrCreateObj(root, "quality");
            changed |= setBool(quality, "enable_vignette", false);
            JsonObject perf = getOrCreateObj(root, "performance");
            int cores = Math.max(1, Runtime.getRuntime().availableProcessors());
            int chunkThreads = cores <= 2 ? 1 : Math.min(cores - 1, 6);
            // Sodium's 0 = auto = cores-1, which spawns too many chunk builders on high-core CPUs.
            int currentThreads = intOr(perf, "chunk_builder_threads", -1);
            if (currentThreads < 0 || currentThreads == 0 || currentThreads > 6) {
                changed |= setInt(perf, "chunk_builder_threads", chunkThreads);
            }
            changed |= setBool(perf, "always_defer_chunk_updates_v2", true);
            changed |= setBool(perf, "animate_only_visible_textures", true);
            changed |= setBool(perf, "use_entity_culling", true);
            changed |= setBool(perf, "use_fog_occlusion", true);
            changed |= setBool(perf, "use_block_face_culling", true);
            changed |= setBool(perf, "use_compact_vertex_format", true);
            JsonObject adv = getOrCreateObj(root, "advanced");
            changed |= setInt(adv, "cpu_render_ahead_limit", cores <= 2 ? 2 : 3);
            writeJsonIfChanged(sodiumFile, root, changed);
        } catch (Exception ignored) {
        }
    }

    private static void tuneSodiumConfig(Path sodiumFile, boolean forceOverwrite) {
        try {
            if (!forceOverwrite && Files.isRegularFile(sodiumFile)) return;
            JsonObject root = readJsonObject(sodiumFile);
            JsonObject quality = getOrCreateObj(root, "quality");
            quality.addProperty("leaves_quality", "FAST");
            quality.addProperty("weather_quality", "FAST");
            quality.addProperty("enable_vignette", false);

            JsonObject perf = getOrCreateObj(root, "performance");
            int cores = Math.max(1, Runtime.getRuntime().availableProcessors());
            perf.addProperty("chunk_builder_threads", cores <= 2 ? 1 : Math.min(cores - 1, 6));
            perf.addProperty("always_defer_chunk_updates_v2", true);
            perf.addProperty("animate_only_visible_textures", true);
            perf.addProperty("use_entity_culling", true);
            perf.addProperty("use_fog_occlusion", true);
            perf.addProperty("use_block_face_culling", true);
            perf.addProperty("use_compact_vertex_format", true);

            JsonObject adv = getOrCreateObj(root, "advanced");
            adv.addProperty("cpu_render_ahead_limit", cores <= 2 ? 2 : 3);

            writeJsonIfChanged(sodiumFile, root, true);
        } catch (Exception ignored) {
        }
    }

    /** One-time repair of values that earlier launcher versions wrote into existing configs. */
    private static void migrateOnce(Path file, String id, java.util.function.Consumer<JsonObject> change) {
        try {
            Path marker = file.resolveSibling("." + id + ".done");
            if (Files.exists(marker) || !Files.isRegularFile(file)) return;
            JsonObject root = readJsonObject(file);
            change.accept(root);
            writeJsonIfChanged(file, root, true);
            Files.writeString(marker, "");
        } catch (Exception ignored) {
        }
    }

    private static void tuneSodiumExtraConfig(Path extraFile, boolean forceOverwrite) {
        try {
            if (!forceOverwrite && Files.isRegularFile(extraFile)) {
                migrateOnce(extraFile, "kpe-sky-restore", root -> {
                    JsonObject d = getOrCreateObj(root, "detail_settings");
                    // Both off together is what older launcher versions wrote.
                    if (d.has("sky") && !d.get("sky").getAsBoolean()
                            && d.has("sun_moon") && !d.get("sun_moon").getAsBoolean()) {
                        d.addProperty("sky", true);
                        d.addProperty("sun_moon", true);
                    }
                });
                return;
            }
            JsonObject root = readJsonObject(extraFile);
            JsonObject anim = getOrCreateObj(root, "animation_settings");
            anim.addProperty("animation", true);
            // Keep essential animations visible on normal launch; disable only in Low Graphics / Potato mode
            anim.addProperty("water", !forceOverwrite);
            anim.addProperty("lava", !forceOverwrite);
            anim.addProperty("fire", !forceOverwrite);
            anim.addProperty("portal", !forceOverwrite);
            anim.addProperty("block_animations", !forceOverwrite);
            anim.addProperty("sculk_sensor", false);

            JsonObject detail = getOrCreateObj(root, "detail_settings");
            detail.addProperty("sky", !forceOverwrite);
            detail.addProperty("stars", false);
            detail.addProperty("sun_moon", !forceOverwrite);
            detail.addProperty("rain_snow", false);
            detail.addProperty("biome_colors", !forceOverwrite);
            detail.addProperty("sky_colors", !forceOverwrite);

            JsonObject render = getOrCreateObj(root, "render_settings");
            render.addProperty("fog", true); // Keep fog ON so Sodium fog occlusion culls distant chunks!
            render.addProperty("light_updates", true);
            render.addProperty("piston", true); // Never hide moving pistons
            render.addProperty("item_frame", true);
            render.addProperty("armor_stand", true);
            render.addProperty("painting", true);

            JsonObject extra = getOrCreateObj(root, "extra_settings");
            extra.addProperty("reduce_resolution_on_mac", true);
            extra.addProperty("use_adaptive_sync", false);

            writeJsonIfChanged(extraFile, root, true);
        } catch (Exception ignored) {
        }
    }

    /** Upgrades an existing sodium-extra-options.json without touching the player's visual choices. */
    private static void ensureSodiumExtraPerfKeys(Path extraFile) {
        try {
            if (!Files.isRegularFile(extraFile)) return;
            JsonObject root = readJsonObject(extraFile);
            boolean changed = false;
            JsonObject anim = getOrCreateObj(root, "animation_settings");
            changed |= setBool(anim, "sculk_sensor", false);
            JsonObject render = getOrCreateObj(root, "render_settings");
            changed |= setBool(render, "fog", true); // Fog ON lets Sodium's fog occlusion cull distant chunks
            changed |= setBool(render, "light_updates", true);
            changed |= setBool(render, "piston", true);
            JsonObject extra = getOrCreateObj(root, "extra_settings");
            changed |= setBool(extra, "use_adaptive_sync", false);
            writeJsonIfChanged(extraFile, root, changed);
        } catch (Exception ignored) {
        }
    }

    /** Configure MoreCulling for hollow low-detail distant trees (DEPTH=1) & aggressive decoration culling. */
    private static final String MORECULLING_TUNED_TOML =
            "enableSodiumMenu = true\n" +
            "useBlockStateCulling = true\n" +
            "useCustomItemFrameRenderer = true\n" +
            "itemFrameMapCulling = true\n" +
            "useItemFrameLOD = true\n" +
            "itemFrameLODRange = 16\n" +
            "useItemFrame3FaceCulling = true\n" +
            "itemFrame3FaceCullingRange = 12.0\n" +
            "leavesCullingMode = \"DEPTH\"\n" +
            "leavesCullingAmount = 1\n" +
            "includeMangroveRoots = true\n" +
            "endGatewayCulling = true\n" +
            "beaconBeamCulling = true\n" +
            "useOnModdedBlocksByDefault = true\n" +
            "cloudCulling = true\n" +
            "signTextCulling = true\n" +
            "rainCulling = true\n" +
            "paintingCulling = true\n";

    private static void tuneMoreCullingConfig(Path mcFile, boolean forceOverwrite) {
        try {
            if (!forceOverwrite && Files.isRegularFile(mcFile)) return;
            Files.writeString(mcFile, MORECULLING_TUNED_TOML, StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    /** Adds any missing MoreCulling performance keys to an existing TOML without overwriting values. */
    private static void ensureMoreCullingPerfKeys(Path mcFile) {
        try {
            if (!Files.isRegularFile(mcFile)) return;
            List<String> lines = new ArrayList<>(Files.readAllLines(mcFile, StandardCharsets.UTF_8));
            Set<String> present = new HashSet<>();
            for (String line : lines) {
                int eq = line.indexOf('=');
                if (eq > 0) present.add(line.substring(0, eq).trim());
            }
            boolean changed = false;
            for (String line : MORECULLING_TUNED_TOML.split("\\R")) {
                int eq = line.indexOf('=');
                if (eq <= 0) continue;
                if (present.add(line.substring(0, eq).trim())) {
                    lines.add(line);
                    changed = true;
                }
            }
            if (changed) Files.write(mcFile, lines, StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    private static void tuneImmediatelyFastConfig(Path ifFile) {
        try {
            if (Files.isRegularFile(ifFile)) {
                migrateOnce(ifFile, "kpe-screen-batching",
                        root -> root.addProperty("experimental_screen_batching", false));
                // Otherwise only seed defaults when missing, so user customizations are preserved
                return;
            }
            JsonObject root = new JsonObject();
            root.addProperty("font_atlas_resizing", true);
            root.addProperty("map_atlas_generation", true);
            root.addProperty("hud_batching", true);
            root.addProperty("fast_text_lookup", true);
            root.addProperty("experimental_screen_batching", false);
            writeJsonIfChanged(ifFile, root, true);
        } catch (Exception ignored) {
        }
    }

    private static void ensureImmediatelyFastPerfKeys(Path ifFile) {
        try {
            if (!Files.isRegularFile(ifFile)) return;
            JsonObject root = readJsonObject(ifFile);
            boolean changed = false;
            changed |= setBool(root, "font_atlas_resizing", true);
            changed |= setBool(root, "map_atlas_generation", true);
            changed |= setBool(root, "hud_batching", true);
            changed |= setBool(root, "fast_text_lookup", true);
            writeJsonIfChanged(ifFile, root, changed);
        } catch (Exception ignored) {
        }
    }

    /**
     * Seeds / upgrades KPE Client's own config/kpeclient.json for maximum FPS. The mod's Gson
     * loader leaves any absent boolean field false, so older configs silently lose newer FPS
     * toggles. A one-time marker ensures we flip the mod's disabled-by-default AO toggle once
     * without fighting a player who later turns it off in the in-game menu.
     */
    private static void tuneKpeClientConfig(Path kpeFile, boolean forceOverwrite) {
        try {
            JsonObject root = readJsonObject(kpeFile);
            boolean changed = false;
            Path marker = kpeFile.resolveSibling(".kpe-client-fps-v1.done");
            boolean upgrade = forceOverwrite || !Files.exists(marker);
            for (var e : KPE_FPS_DEFAULTS.entrySet()) {
                String key = e.getKey();
                boolean value = e.getValue();
                if (forceOverwrite && (value || (!key.equals("fpsBoostNoSky") && !key.equals("fpsBoostCloserFog")))) {
                    changed |= setBool(root, key, true);
                } else if (upgrade && (key.equals("fpsBoost") || key.equals("fpsBoostFastLight"))) {
                    changed |= setBool(root, key, true);
                } else if (!root.has(key)) {
                    root.addProperty(key, value);
                    changed = true;
                }
            }
            writeJsonIfChanged(kpeFile, root, changed);
            if (upgrade) Files.writeString(marker, "");
        } catch (Exception ignored) {
        }
    }

    /**
     * Opt-in ModernFix performance mixins that are off by default but safe for KPE Client:
     * free Fabric mapping tables after startup, deduplicate Identifiers, accelerate item rendering,
     * speed up tree/explosion searches, and reuse datapacks across reloads. All names were verified
     * against both installed ModernFix builds (5.18.0 for 1.16.5 and 5.26.3 for 1.21.11).
     * Existing user overrides (including explicit =false) are preserved unless forceOverwrite.
     */
    private static final List<String> MODERNFIX_PERF_MIXINS = List.of(
            "mixin.perf.clear_fabric_mapping_tables",
            "mixin.perf.deduplicate_location",
            "mixin.perf.faster_item_rendering",
            "mixin.perf.blast_search_trees",
            "mixin.perf.reuse_datapacks"
    );

    private static void tuneModernFixConfig(Path file, boolean forceOverwrite) {
        try {
            List<String> lines = Files.isRegularFile(file)
                    ? new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8)) : new ArrayList<>();
            Set<String> present = new HashSet<>();
            boolean changed = false;
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                int eq = trimmed.indexOf('=');
                if (eq <= 0) continue;
                String key = trimmed.substring(0, eq).trim();
                if (MODERNFIX_PERF_MIXINS.contains(key)) {
                    present.add(key);
                    if (forceOverwrite && !"true".equalsIgnoreCase(trimmed.substring(eq + 1).trim())) {
                        lines.set(i, key + "=true");
                        changed = true;
                    }
                }
            }
            if (present.isEmpty() && lines.isEmpty()) {
                lines.add("# KPE Client performance overrides");
            }
            for (String key : MODERNFIX_PERF_MIXINS) {
                if (present.add(key)) {
                    lines.add(key + "=true");
                    changed = true;
                }
            }
            if (changed) {
                Files.createDirectories(file.getParent());
                Files.write(file, lines, StandardCharsets.UTF_8);
            }
        } catch (Exception ignored) {
        }
    }

    /** Raises BadOptimizations' conservative lightmap/sky-color recalculation intervals for KPE FPS. */
    private static void tuneBadOptimizationsConfig(Path file, boolean forceOverwrite) {
        try {
            if (!Files.isRegularFile(file)) return;
            Map<String, Integer> wanted = Map.of(
                    "lightmap_time_change_needed_for_update", 160,
                    "skycolor_time_change_needed_for_update", 10
            );
            List<String> lines = new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8));
            Set<String> present = new HashSet<>();
            boolean changed = false;
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                int colon = trimmed.indexOf(':');
                if (colon <= 0) continue;
                String key = trimmed.substring(0, colon).trim();
                Integer target = wanted.get(key);
                if (target == null) continue;
                present.add(key);
                int current;
                try {
                    current = Integer.parseInt(trimmed.substring(colon + 1).trim());
                } catch (NumberFormatException e) {
                    current = -1;
                }
                if (current < target || forceOverwrite) {
                    lines.set(i, key + ": " + target);
                    changed = true;
                }
            }
            for (var e : wanted.entrySet()) {
                if (present.add(e.getKey())) {
                    lines.add(e.getKey() + ": " + e.getValue());
                    changed = true;
                }
            }
            if (changed) Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    private static JsonObject getOrCreateObj(JsonObject parent, String key) {
        JsonElement el = parent.get(key);
        if (el != null && el.isJsonObject()) {
            return el.getAsJsonObject();
        }
        JsonObject obj = new JsonObject();
        parent.add(key, obj);
        return obj;
    }

    public static void applyLowGraphics() throws IOException {
        Path file = LauncherConfig.GAME_DIR.resolve("options.txt");
        Map<String, String> wanted = new LinkedHashMap<>();
        wanted.put("renderDistance", "8");
        wanted.put("simulationDistance", "5");
        wanted.put("graphicsMode", "0");        // 1.16+: 0 = Fast
        wanted.put("fancyGraphics", "false");   // older versions
        wanted.put("cutoutLeaves", "false");    // 1.21.11 Fast Leaves
        wanted.put("ao", "false");              // Smooth Lighting OFF
        wanted.put("renderClouds", "false");
        wanted.put("particles", "2");           // minimal
        wanted.put("entityShadows", "false");
        wanted.put("entityDistanceScaling", "0.5");
        wanted.put("enableVsync", "false");
        wanted.put("maxFps", "260");            // unlimited
        wanted.put("biomeBlendRadius", "0");
        wanted.put("mipmapLevels", "0");
        wanted.put("screenEffectScale", "0.0");
        wanted.put("fovEffectScale", "0.0");
        wanted.put("darknessEffectScale", "0.0");
        wanted.put("glintStrength", "0.0");
        wanted.put("glintSpeed", "0.0");
        wanted.put("bobView", "false");

        List<String> lines = Files.exists(file) ? new ArrayList<>(Files.readAllLines(file)) : new ArrayList<>();
        Set<String> done = new HashSet<>();
        for (int i = 0; i < lines.size(); i++) {
            int c = lines.get(i).indexOf(':');
            if (c <= 0) continue;
            String key = lines.get(i).substring(0, c);
            if (wanted.containsKey(key)) {
                String val = wanted.get(key);
                if ("ao".equals(key)) {
                    String existingVal = lines.get(i).substring(c + 1).trim();
                    if ("0".equals(existingVal) || "1".equals(existingVal) || "2".equals(existingVal)) {
                        val = "0"; // 1.16.5 numeric AO format (0 = OFF)
                    }
                }
                lines.set(i, key + ":" + val);
                done.add(key);
            }
        }
        for (var e : wanted.entrySet()) {
            if (!done.contains(e.getKey())) lines.add(e.getKey() + ":" + e.getValue());
        }
        Files.createDirectories(file.getParent());
        Files.write(file, lines);
        applyOptimizedModConfigs(LauncherConfig.GAME_DIR, true);
    }
}
