package site.kpeclub.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class KpeConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_FILE = FabricLoader.getInstance().getConfigDir().resolve("kpeclient.json");

    public boolean showFps = true;
    public boolean showCps = true;
    public boolean showCoords = false;
    public boolean showDirection = false;
    public boolean showPing = true;
    public boolean showKeystrokes = false;
    public int keystrokesMode = 0; // 0 = Current, 1 = Full Keyboard
    public float keystrokesScale = 1.0f;
    public int keystrokesColor = 0xFF3B82F6;
    public boolean keystrokesRainbow = false;
    public boolean showArmorStatus = false;
    public boolean customCrosshair = false;
    public boolean motionBlur = false;
    public boolean visuals17 = false;
    public boolean uhcOverlay = false;
    public float uhcScale = 2.0f;
    public boolean uhcApplesHeads = true;
    public boolean uhcGoldDiamonds = true;
    public boolean uhcOresExtra = false;
    public boolean uhcPvpGear = false;
    public boolean uhcAllItems = false;
    public String uhcCustomItems = "";
    public boolean showScoreboard = true;
    public boolean showBossbar = true;
    public boolean customScoreboard = false;
    public boolean scoreboardHideNumbers = true;
    public int scoreboardX = -1;
    public int scoreboardY = -1;
    public boolean showPotions = false;
    public boolean particleMultiplier = false;
    public int particleMultiplierCount = 2;
    public boolean particleAlwaysSharp = false;
    public boolean items2D = false;
    public boolean customBlockOutline = false;
    public boolean blockOutlineRainbow = false;
    public float blockOutlineRainbowSpeed = 1.0f;
    public int blockOutlineColor = 0xFF3B82F6;
    public float blockOutlineAlpha = 0.90f;
    public boolean showCombo = false;
    public boolean showReach = false;
    public boolean showTargetHud = true;
    public boolean lowFire = true;
    public int reachX = 6;
    public int reachY = 146;
    public int targetHudX = -1;
    public int targetHudY = -1;
    public boolean noHurtCam = false;
    public boolean itemPhysics = false;
    public boolean showMemory = false;
    public boolean showServerIp = false;
    public boolean showBlockInfo = false;
    public boolean tntCountdown = false;
    public boolean zoomEnabled = true;
    public boolean unicodeFont = false; // OFF by default; enable in KPE settings for Khmer/Unicode hologram text
    public double zoomFactor = 0.25;
    public boolean smartZoom = true;
    public float motionBlurAmount = 0.65f;
    public int crosshairStyle = 1; // 0 = Cross, 1 = Cross+Dot, 2 = Dot, 3 = Circle, 4 = Square
    public int crosshairSize = 4;
    public int crosshairGap = 2;
    public int crosshairThickness = 1;
    public boolean crosshairOutline = true;
    public boolean crosshairTargetColor = true;
    public boolean crosshairDynamic = false;
    public int crosshairColor = 0xFFFFFFFF;
    public boolean fullbright = false;
    public boolean clearWater = false;
    public boolean clearLava = false;
    public boolean fpsBoost = true;
    public boolean fpsBoostFastGraphics = true;
    public boolean fpsBoostNoClouds = true;
    public boolean fpsBoostMinimalParticles = true;
    public boolean fpsBoostNoEntityShadows = true;
    public boolean fpsBoostBiomeBlend = true;
    public boolean fpsBoostIdleCap = true;
    public int idleFpsCap = 15; // FPS limit applied only while the Minecraft window is unfocused
    public boolean fpsBoostDynamicRd = true;
    public boolean fpsBoostSmartAnim = true;
    public boolean fpsBoostNoWeather = true;
    public boolean fpsBoostFastLight = false;
    public boolean fpsBoostEntityTickCull = true;
    public boolean fpsBoostNoEffects = true;
    public boolean fpsBoostNoSky = false;
    public boolean fpsBoostCloserFog = false;
    public boolean fpsBoostSmartSound = true;
    public int renderQuality = 0; // 0=Native(100%), 1=720p(75%), 2=480p(50%), 3=360p(35%), 4=240p(25%), 5=Auto(Smart)
    public boolean toggleSprint = true;
    public boolean sprintActive = true;
    public int fpsX = 6;
    public int fpsY = 6;
    public int cpsX = 6;
    public int cpsY = 26;
    public int coordsX = 6;
    public int coordsY = 86;
    public int pingX = 6;
    public int pingY = 46;
    public int sprintX = 6;
    public int sprintY = 66;
    public int comboX = 6;
    public int comboY = 106;
    public int memoryX = 6;
    public int memoryY = 126;
    public int serverIpX = 6;
    public int serverIpY = 166;
    public int blockInfoX = 6;
    public int blockInfoY = 186;
    public int tntX = 6;
    public int tntY = 206;
    public int keystrokesX = 6;
    public int keystrokesY = 92;
    public int armorX = 146;
    public int armorY = 6;
    public int potionsX = 146;
    public int potionsY = 88;
    public int directionX = -1;
    public int directionY = 6;
    public int bossbarX = -1;
    public int bossbarY = -1;
    public int accentColor = 0xFF3B82F6;
    public boolean hudBorderTop = true;
    public boolean hudBorderLeft = true;
    public boolean hudBorderRight = true;

    public String activeProfile = "Default";
    public static final String[] PROFILES = new String[] { "Default", "PvP", "FPS", "Custom" };
    private static final Path CUSTOM_PROFILE_FILE = FabricLoader.getInstance().getConfigDir().resolve("kpeclient-custom-profile.json");

    public static boolean isLobbyOnlyModule(String id) {
        return "uhc_overlay".equals(id)
                || "fullbright".equals(id)
                || "clear_water".equals(id)
                || "clear_lava".equals(id)
                || "visuals17".equals(id)
                || "no_hurt_cam".equals(id)
                || "item_physics".equals(id)
                || "items_2d".equals(id);
    }

    public String getActiveProfile() {
        return (activeProfile == null || activeProfile.isEmpty()) ? "Default" : activeProfile;
    }

    public String cycleProfile() {
        String cur = getActiveProfile();
        if ("Custom".equals(cur)) {
            saveCustomProfileSnapshot();
        }
        int idx = 0;
        for (int i = 0; i < PROFILES.length; i++) {
            if (PROFILES[i].equals(cur)) {
                idx = i;
                break;
            }
        }
        String next = PROFILES[(idx + 1) % PROFILES.length];
        applyProfile(next);
        return next;
    }

    public void applyProfile(String profileName) {
        if ("PvP".equals(profileName)) {
            this.activeProfile = "PvP";
            this.showFps = true;
            this.showCps = true;
            this.showPing = true;
            this.showCoords = false;
            this.showDirection = false;
            this.showKeystrokes = true;
            this.showArmorStatus = true;
            this.showPotions = true;
            this.showScoreboard = true;
            this.showBossbar = true;
            this.showMemory = false;
            this.showServerIp = false;
            this.showBlockInfo = false;
            this.tntCountdown = true;
            this.toggleSprint = true;
            this.sprintActive = true;
            this.showCombo = true;
            this.showReach = true;
            this.showTargetHud = true;
            this.lowFire = true;
            this.noHurtCam = true;
            this.particleMultiplier = false;
            this.customCrosshair = false;
            this.visuals17 = true;
            this.uhcOverlay = false;
            this.fpsBoost = true;
            this.fullbright = true;
            this.clearWater = false;
            this.clearLava = false;
            this.motionBlur = false;
            this.zoomEnabled = true;
            this.unicodeFont = false;
            this.items2D = false;
            this.itemPhysics = false;
            this.customBlockOutline = false;
        } else if ("FPS".equals(profileName)) {
            this.activeProfile = "FPS";
            this.showFps = true;
            this.showCps = false;
            this.showPing = true;
            this.showCoords = false;
            this.showDirection = false;
            this.showKeystrokes = false;
            this.showArmorStatus = false;
            this.showPotions = false;
            this.showScoreboard = true;
            this.showBossbar = true;
            this.showMemory = false;
            this.showServerIp = false;
            this.showBlockInfo = false;
            this.tntCountdown = false;
            this.toggleSprint = true;
            this.sprintActive = true;
            this.showCombo = false;
            this.showReach = false;
            this.showTargetHud = false;
            this.lowFire = true;
            this.noHurtCam = false;
            this.particleMultiplier = false;
            this.customCrosshair = false;
            this.visuals17 = false;
            this.uhcOverlay = false;
            this.fpsBoost = true;
            this.fullbright = false;
            this.clearWater = false;
            this.clearLava = false;
            this.motionBlur = false;
            this.zoomEnabled = true;
            this.unicodeFont = false;
            this.items2D = false;
            this.itemPhysics = false;
            this.customBlockOutline = false;
        } else if ("Custom".equals(profileName)) {
            this.activeProfile = "Custom";
            loadCustomProfileSnapshot();
        } else {
            this.activeProfile = "Default";
            this.showFps = true;
            this.showCps = true;
            this.showPing = true;
            this.showCoords = false;
            this.showDirection = false;
            this.showKeystrokes = false;
            this.showArmorStatus = false;
            this.showPotions = false;
            this.showScoreboard = true;
            this.showBossbar = true;
            this.showMemory = false;
            this.showServerIp = false;
            this.showBlockInfo = false;
            this.tntCountdown = false;
            this.toggleSprint = true;
            this.sprintActive = true;
            this.showCombo = false;
            this.showReach = false;
            this.showTargetHud = true;
            this.lowFire = true;
            this.noHurtCam = false;
            this.particleMultiplier = false;
            this.customCrosshair = false;
            this.visuals17 = false;
            this.uhcOverlay = false;
            this.fpsBoost = true;
            this.fullbright = false;
            this.clearWater = false;
            this.clearLava = false;
            this.motionBlur = false;
            this.zoomEnabled = true;
            this.unicodeFont = false;
            this.items2D = false;
            this.itemPhysics = false;
            this.customBlockOutline = false;
        }
        save();
    }

    public void saveCustomProfileSnapshot() {
        try {
            Files.createDirectories(CUSTOM_PROFILE_FILE.getParent());
            Files.write(CUSTOM_PROFILE_FILE, GSON.toJson(this).getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
        }
    }

    private void loadCustomProfileSnapshot() {
        try {
            if (Files.exists(CUSTOM_PROFILE_FILE)) {
                byte[] bytes = Files.readAllBytes(CUSTOM_PROFILE_FILE);
                KpeConfig snap = GSON.fromJson(new String(bytes, StandardCharsets.UTF_8), KpeConfig.class);
                if (snap != null) {
                    copyModuleFlagsFrom(snap);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void copyModuleFlagsFrom(KpeConfig o) {
        this.showFps = o.showFps;
        this.showCps = o.showCps;
        this.showCoords = o.showCoords;
        this.showDirection = o.showDirection;
        this.showPing = o.showPing;
        this.showKeystrokes = o.showKeystrokes;
        this.showArmorStatus = o.showArmorStatus;
        this.showPotions = o.showPotions;
        this.showScoreboard = o.showScoreboard;
        this.showBossbar = o.showBossbar;
        this.showMemory = o.showMemory;
        this.showServerIp = o.showServerIp;
        this.showBlockInfo = o.showBlockInfo;
        this.tntCountdown = o.tntCountdown;
        this.toggleSprint = o.toggleSprint;
        this.sprintActive = o.sprintActive;
        this.showCombo = o.showCombo;
        this.showReach = o.showReach;
        this.showTargetHud = o.showTargetHud;
        this.lowFire = o.lowFire;
        this.noHurtCam = o.noHurtCam;
        this.particleMultiplier = o.particleMultiplier;
        this.customCrosshair = o.customCrosshair;
        this.visuals17 = o.visuals17;
        this.uhcOverlay = o.uhcOverlay;
        this.fpsBoost = o.fpsBoost;
        this.fpsBoostFastGraphics = o.fpsBoostFastGraphics;
        this.fpsBoostNoClouds = o.fpsBoostNoClouds;
        this.fpsBoostMinimalParticles = o.fpsBoostMinimalParticles;
        this.fpsBoostNoEntityShadows = o.fpsBoostNoEntityShadows;
        this.fpsBoostBiomeBlend = o.fpsBoostBiomeBlend;
        this.fpsBoostIdleCap = o.fpsBoostIdleCap;
        this.idleFpsCap = o.idleFpsCap;
        this.fpsBoostDynamicRd = o.fpsBoostDynamicRd;
        this.fpsBoostSmartAnim = o.fpsBoostSmartAnim;
        this.fpsBoostNoWeather = o.fpsBoostNoWeather;
        this.fpsBoostFastLight = o.fpsBoostFastLight;
        this.fpsBoostEntityTickCull = o.fpsBoostEntityTickCull;
        this.fpsBoostNoEffects = o.fpsBoostNoEffects;
        this.fpsBoostNoSky = o.fpsBoostNoSky;
        this.fpsBoostCloserFog = o.fpsBoostCloserFog;
        this.fpsBoostSmartSound = o.fpsBoostSmartSound;
        this.fullbright = o.fullbright;
        this.clearWater = o.clearWater;
        this.clearLava = o.clearLava;
        this.motionBlur = o.motionBlur;
        this.zoomEnabled = o.zoomEnabled;
        this.items2D = o.items2D;
        this.itemPhysics = o.itemPhysics;
        this.customBlockOutline = o.customBlockOutline;
    }

    public static KpeConfig load() {
        try {
            if (Files.exists(CONFIG_FILE)) {
                byte[] bytes = Files.readAllBytes(CONFIG_FILE);
                String json = new String(bytes, StandardCharsets.UTF_8);
                KpeConfig loaded = GSON.fromJson(json, KpeConfig.class);
                if (loaded != null) return loaded;
            }
        } catch (Exception ignored) {
            // Fall back to defaults on corrupt config
        }
        KpeConfig defaults = new KpeConfig();
        defaults.save();
        return defaults;
    }

    public void save() {
        try {
            Files.createDirectories(CONFIG_FILE.getParent());
            Files.write(CONFIG_FILE, GSON.toJson(this).getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
        }
    }
}
