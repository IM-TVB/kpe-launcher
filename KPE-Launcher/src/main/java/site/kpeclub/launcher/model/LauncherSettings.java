package site.kpeclub.launcher.model;

/**
 * Persisted launcher settings.
 */
public class LauncherSettings {
    private int gameWidth = 1280;
    private int gameHeight = 720;
    private String lastTestModeUsername = null;
    private String lastPremiumUsername = null;
    private String accountMode = "CRACKED"; // "PREMIUM" or "CRACKED"
    private java.util.List<String> savedCrackedUsernames = new java.util.ArrayList<>();
    private boolean keepLauncherOpenWhileGameRunning = true;
    private String lastSelectedVersion = null;
    private String lastSelectedModLoader = null; // "Vanilla" or "Fabric"
    private String lastSelectedFabricLoaderVersion = null;
    private String customWallpaperPath = null; // absolute path to a copy stored in %APPDATA%\.kpelauncher\wallpaper\
    private String theme = "Dark"; // "Dark" (default), "Light", or "System"
    private String sidebarMode = "EXPANDED"; // "EXPANDED", "COMPACT", or "HIDDEN"
    private String headerColor = "#2563EB"; // custom hex color for the top window header
    private String headerStyle = "Gradient Accent"; // "Gradient Accent", "Glass Dark", "Solid Custom", "Cyber Neon"
    private String windowButtonStyle = "Modern Windows 11"; // "Modern Windows 11", "Mac Traffic Lights", "Cyber Glow"
    private double bannerBrightness = 0.65; // 0.0 = fully darkened overlay, 1.0 = no overlay at all
    private String uninstallDataPreference = null; // null = ask on uninstall; "Keep" or "Delete" = pre-decided

    private boolean fpsBoost = true; // faster Java settings + high priority
    private boolean oldGpuBypass = false; // off by default so good GPUs use hardware OpenGL; auto-enabled on GL crash
    private int ramMb = 0; // 0 = automatic (picked from this PC's RAM and 32/64-bit Java)
    private String javaPath = null; // optional custom java.exe / javaw.exe; null = Mojang's own runtime
    private String extraJvmArgs = ""; // optional extra JVM flags
    private boolean showSnapshots = false;
    private boolean showOldVersions = false; // old_beta / old_alpha (legacy) versions
    private java.util.Map<String, String> customModsFolders = new java.util.LinkedHashMap<>(); // profileKey -> custom mods folder path

    public boolean isFpsBoost() { return fpsBoost; }
    public void setFpsBoost(boolean v) { this.fpsBoost = v; }

    public boolean isBypassDriverCheck() { return oldGpuBypass; }
    public void setBypassDriverCheck(boolean oldGpuBypass) { this.oldGpuBypass = oldGpuBypass; }

    public int getRamMb() { return ramMb; }
    public void setRamMb(int ramMb) { this.ramMb = ramMb; }

    public String getJavaPath() { return javaPath; }
    public void setJavaPath(String javaPath) { this.javaPath = (javaPath == null || javaPath.isBlank()) ? null : javaPath.trim(); }

    public String getExtraJvmArgs() { return extraJvmArgs == null ? "" : extraJvmArgs; }
    public void setExtraJvmArgs(String extraJvmArgs) { this.extraJvmArgs = extraJvmArgs; }

    public boolean isShowSnapshots() { return showSnapshots; }
    public void setShowSnapshots(boolean showSnapshots) { this.showSnapshots = showSnapshots; }

    public boolean isShowOldVersions() { return showOldVersions; }
    public void setShowOldVersions(boolean showOldVersions) { this.showOldVersions = showOldVersions; }

    public int getGameWidth() { return gameWidth; }
    public void setGameWidth(int gameWidth) { this.gameWidth = gameWidth; }

    public int getGameHeight() { return gameHeight; }
    public void setGameHeight(int gameHeight) { this.gameHeight = gameHeight; }

    public String getLastTestModeUsername() {
        return (lastTestModeUsername != null && site.kpeclub.launcher.util.Safe.isValidUsername(lastTestModeUsername.trim()))
                ? lastTestModeUsername.trim() : null;
    }
    public void setLastTestModeUsername(String lastTestModeUsername) {
        this.lastTestModeUsername = (lastTestModeUsername != null && site.kpeclub.launcher.util.Safe.isValidUsername(lastTestModeUsername.trim()))
                ? lastTestModeUsername.trim() : null;
    }

    public String getLastPremiumUsername() {
        return (lastPremiumUsername != null && site.kpeclub.launcher.util.Safe.isValidUsername(lastPremiumUsername.trim()))
                ? lastPremiumUsername.trim() : null;
    }
    public void setLastPremiumUsername(String lastPremiumUsername) {
        this.lastPremiumUsername = (lastPremiumUsername != null && site.kpeclub.launcher.util.Safe.isValidUsername(lastPremiumUsername.trim()))
                ? lastPremiumUsername.trim() : null;
    }

    public String getAccountMode() {
        return "PREMIUM".equalsIgnoreCase(accountMode) ? "PREMIUM" : "CRACKED";
    }
    public void setAccountMode(String accountMode) {
        this.accountMode = "PREMIUM".equalsIgnoreCase(accountMode) ? "PREMIUM" : "CRACKED";
    }

    public java.util.List<String> getSavedCrackedUsernames() {
        if (savedCrackedUsernames == null) savedCrackedUsernames = new java.util.ArrayList<>();
        savedCrackedUsernames.removeIf(u -> u == null || !site.kpeclub.launcher.util.Safe.isValidUsername(u.trim()));
        return savedCrackedUsernames;
    }
    public void addSavedCrackedUsername(String name) {
        if (name == null || !site.kpeclub.launcher.util.Safe.isValidUsername(name.trim())) return;
        String trimmed = name.trim();
        if (savedCrackedUsernames == null) savedCrackedUsernames = new java.util.ArrayList<>();
        savedCrackedUsernames.removeIf(u -> u.equalsIgnoreCase(trimmed));
        savedCrackedUsernames.add(0, trimmed);
        while (savedCrackedUsernames.size() > 6) {
            savedCrackedUsernames.remove(savedCrackedUsernames.size() - 1);
        }
    }
    public void removeSavedCrackedUsername(String name) {
        if (name == null || savedCrackedUsernames == null) return;
        savedCrackedUsernames.removeIf(u -> u.equalsIgnoreCase(name.trim()));
    }

    public boolean isKeepLauncherOpenWhileGameRunning() { return keepLauncherOpenWhileGameRunning; }
    public void setKeepLauncherOpenWhileGameRunning(boolean value) { this.keepLauncherOpenWhileGameRunning = value; }

    public String getLastSelectedVersion() { return lastSelectedVersion; }
    public void setLastSelectedVersion(String lastSelectedVersion) { this.lastSelectedVersion = lastSelectedVersion; }

    public String getLastSelectedModLoader() { return lastSelectedModLoader; }
    public void setLastSelectedModLoader(String lastSelectedModLoader) { this.lastSelectedModLoader = lastSelectedModLoader; }

    public String getLastSelectedFabricLoaderVersion() { return lastSelectedFabricLoaderVersion; }
    public void setLastSelectedFabricLoaderVersion(String v) { this.lastSelectedFabricLoaderVersion = v; }

    public String getCustomWallpaperPath() { return customWallpaperPath; }
    public void setCustomWallpaperPath(String customWallpaperPath) { this.customWallpaperPath = customWallpaperPath; }

    public String getTheme() {
        if (theme == null || (!"Dark".equalsIgnoreCase(theme)
                && !"Light".equalsIgnoreCase(theme) && !"System".equalsIgnoreCase(theme))) {
            return "Dark";
        }
        return theme;
    }
    public void setTheme(String theme) { this.theme = theme; }

    public String getSidebarMode() { return sidebarMode == null ? "EXPANDED" : sidebarMode; }
    public void setSidebarMode(String sidebarMode) { this.sidebarMode = sidebarMode; }

    public String getHeaderColor() { return (headerColor == null || headerColor.isBlank()) ? "#2563EB" : headerColor; }
    public void setHeaderColor(String headerColor) { this.headerColor = headerColor; }

    public String getHeaderStyle() { return (headerStyle == null || headerStyle.isBlank()) ? "Gradient Accent" : headerStyle; }
    public void setHeaderStyle(String headerStyle) { this.headerStyle = headerStyle; }

    public String getWindowButtonStyle() { return (windowButtonStyle == null || windowButtonStyle.isBlank()) ? "Modern Windows 11" : windowButtonStyle; }
    public void setWindowButtonStyle(String windowButtonStyle) { this.windowButtonStyle = windowButtonStyle; }

    public double getBannerBrightness() { return bannerBrightness; }
    public void setBannerBrightness(double bannerBrightness) { this.bannerBrightness = bannerBrightness; }

    public String getUninstallDataPreference() { return uninstallDataPreference; }
    public void setUninstallDataPreference(String uninstallDataPreference) { this.uninstallDataPreference = uninstallDataPreference; }

    public java.util.Map<String, String> getCustomModsFolders() {
        if (customModsFolders == null) {
            customModsFolders = new java.util.LinkedHashMap<>();
        }
        return customModsFolders;
    }

    public String getCustomModsFolder(String profileKey) {
        if (profileKey == null || profileKey.isBlank()) return null;
        String val = getCustomModsFolders().get(profileKey.trim());
        return (val == null || val.isBlank()) ? null : val.trim();
    }

    public void setCustomModsFolder(String profileKey, String folderPath) {
        if (profileKey == null || profileKey.isBlank()) return;
        String key = profileKey.trim();
        if (folderPath == null || folderPath.isBlank()) {
            getCustomModsFolders().remove(key);
        } else {
            getCustomModsFolders().put(key, folderPath.trim());
        }
        // A "loader:version" save or reset applies to the whole profile: it replaces (or, on reset,
        // removes) every per-build choice for the same loader and version.
        if (key.indexOf(':') >= 0 && !key.startsWith("kpe-client:")) {
            getCustomModsFolders().keySet().removeIf(k -> matchesProfile(k, key));
        }
    }

    /**
     * Resolves a custom mods folder for a launched versionId/loader.
     * Checks in priority order:
     *   1) KPE Client key ("kpe-client:<mcVer>") when kpeClientMode is true
     *   2) Exact versionId (e.g. "fabric-loader-0.20.1-1.16.5", "1.20.1-forge-47.2.0")
     *   3) Loader + MC version key ("<loader>:<mcVer>", e.g. "fabric:1.16.5", "forge:1.20.1")
     */
    public java.nio.file.Path resolveCustomModsFolder(String versionId, boolean kpeClientMode) {
        if (versionId == null || versionId.isBlank()) return null;
        String mcVer = mcVersionOf(versionId);
        if (kpeClientMode) {
            if (mcVer != null) {
                String kpeVal = getCustomModsFolder("kpe-client:" + mcVer);
                if (kpeVal != null) return java.nio.file.Path.of(kpeVal);
            }
            return null;
        }
        String exact = getCustomModsFolder(versionId);
        if (exact != null) return java.nio.file.Path.of(exact);
        String loader = detectLoaderSlug(versionId);
        if (loader != null && mcVer != null) {
            String byLoader = getCustomModsFolder(loader + ":" + mcVer);
            if (byLoader != null) return java.nio.file.Path.of(byLoader);
        }
        return null;
    }

    /** The folder the Mods tab should use for a "loader:version" profile; same priority as a launch. */
    public java.nio.file.Path resolveBrowseModsFolder(String profileKey) {
        if (profileKey == null) return null;
        if (!profileKey.startsWith("kpe-client:")) {
            java.util.Set<String> perBuild = new java.util.LinkedHashSet<>();
            getCustomModsFolders().forEach((k, v) -> {
                if (matchesProfile(k, profileKey) && v != null && !v.isBlank()) perBuild.add(v.trim());
            });
            if (perBuild.size() == 1) return java.nio.file.Path.of(perBuild.iterator().next());
        }
        String own = getCustomModsFolder(profileKey);
        return own == null ? null : java.nio.file.Path.of(own);
    }

    private static boolean matchesProfile(String versionKey, String profileKey) {
        return versionKey.indexOf(':') < 0
                && profileKey.equals(detectLoaderSlug(versionKey) + ":" + mcVersionOf(versionKey));
    }

    /** Minecraft version of an installed profile; NeoForge ids do not contain it, their JSON does. */
    public static String mcVersionOf(String versionId) {
        if (versionId == null || versionId.isBlank()) return null;
        try {
            java.nio.file.Path json = site.kpeclub.launcher.util.LauncherConfig.VERSIONS_DIR
                    .resolve(versionId).resolve(versionId + ".json");
            if (java.nio.file.Files.isRegularFile(json)) {
                com.google.gson.JsonObject o = com.google.gson.JsonParser
                        .parseString(java.nio.file.Files.readString(json)).getAsJsonObject();
                if (o.has("inheritsFrom")) return o.get("inheritsFrom").getAsString();
            }
        } catch (Exception ignored) {
            // unreadable profile: fall back to the id
        }
        return extractMcVersionFromId(versionId);
    }

    public static String extractMcVersionFromId(String versionId) {
        if (versionId == null || versionId.isBlank()) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?:^|[-_])(1\\.\\d+(?:\\.\\d+)?)(?:$|[-_])")
                .matcher(versionId);
        String found = null;
        while (m.find()) {
            found = m.group(1);
        }
        return found;
    }

    public static String detectLoaderSlug(String versionId) {
        if (versionId == null || versionId.isBlank()) return null;
        String low = versionId.toLowerCase(java.util.Locale.ROOT);
        if (low.contains("fabric")) return "fabric";
        if (low.contains("quilt")) return "quilt";
        if (low.contains("neoforge")) return "neoforge";
        if (low.contains("forge")) return "forge";
        if (low.contains("optifine")) return "optifine";
        return null;
    }
}
