package site.kpeclub.launcher.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/**
 * Manages official built-in KPE Launcher capes (4 animated + 6 static, no external imports).
 * Persists the selected built-in cape ID to {@code %APPDATA%/.kpelauncher/cape.json}
 * so KPE Client can load and live hot-reload it from its built-in cape assets.
 */
public final class CapeManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public record BuiltInCape(
            String id,
            String name,
            String subtitle,
            String resourcePath,
            boolean animated,
            int frameCount,
            int frameDelayMs
    ) {
        public String frameResourcePath(int frameIndex) {
            if (!animated || frameCount <= 1) return resourcePath;
            int idx = Math.floorMod(frameIndex, frameCount);
            return "/capes/anim/" + id + "_" + idx + ".png";
        }
    }

    public static final class CapeState {
        public boolean enabled = false;
        public String selectedId = "";
    }

    public static final List<BuiltInCape> BUILT_IN_CAPES = List.of(
            // 4 Animated Capes (GIF-style live frame animation)
            new BuiltInCape("kpe_anim_rgb", "KPE Chroma Wave", "Animated rainbow wave & white K", "/capes/anim/kpe_anim_rgb_0.png", true, 8, 110),
            new BuiltInCape("kpe_anim_flame", "KPE Inferno", "Animated rising flames & embers", "/capes/anim/kpe_anim_flame_0.png", true, 8, 100),
            new BuiltInCape("kpe_anim_cyber", "KPE Cyber Pulse", "Animated neon cyan scanline", "/capes/anim/kpe_anim_cyber_0.png", true, 8, 120),
            new BuiltInCape("kpe_anim_galaxy", "KPE Starlight", "Animated nebula & twinkling stars", "/capes/anim/kpe_anim_galaxy_0.png", true, 8, 140),
            // 6 Static Capes (PNG-style)
            new BuiltInCape("kpe_royal", "KPE Royal", "Royal blue & gold crest", "/capes/kpe_royal.png", false, 1, 0),
            new BuiltInCape("kpe_cyber", "KPE Cyber", "Obsidian & cyan circuit", "/capes/kpe_cyber.png", false, 1, 0),
            new BuiltInCape("kpe_crimson", "KPE Crimson", "Volcanic flame & white K", "/capes/kpe_crimson.png", false, 1, 0),
            new BuiltInCape("kpe_gold", "KPE Gold Crown", "Royal violet & gold crown", "/capes/kpe_gold.png", false, 1, 0),
            new BuiltInCape("kpe_galaxy", "KPE Galaxy", "Cosmic nebula & stars", "/capes/kpe_galaxy.png", false, 1, 0),
            new BuiltInCape("kpe_sakura", "KPE Sakura", "Cherry blossom & petals", "/capes/kpe_sakura.png", false, 1, 0)
    );

    private CapeManager() {}

    public static Path configFile() {
        return LauncherConfig.ROOT_DIR.resolve("cape.json");
    }

    public static CapeState loadState() {
        Path f = configFile();
        if (Files.isRegularFile(f)) {
            try {
                String json = Files.readString(f, StandardCharsets.UTF_8);
                JsonObject obj = JsonParser.parseString(json).getAsJsonObject();
                CapeState st = new CapeState();
                st.enabled = obj.has("enabled") && !obj.get("enabled").isJsonNull() && obj.get("enabled").getAsBoolean();
                st.selectedId = obj.has("selectedId") && !obj.get("selectedId").isJsonNull() ? obj.get("selectedId").getAsString() : "";
                if (st.selectedId == null || findBuiltIn(st.selectedId) == null) {
                    st.enabled = false;
                    st.selectedId = "";
                }
                return st;
            } catch (Exception ignored) {
            }
        }
        return new CapeState();
    }

    public static void saveState(CapeState state) {
        if (state == null) return;
        JsonObject obj = new JsonObject();
        obj.addProperty("enabled", state.enabled);
        obj.addProperty("selectedId", state.selectedId == null ? "" : state.selectedId);
        String payload = GSON.toJson(obj);
        try {
            Files.createDirectories(LauncherConfig.ROOT_DIR);
            Path tmp = configFile().resolveSibling("cape.json.tmp");
            Files.writeString(tmp, payload, StandardCharsets.UTF_8);
            try {
                Files.move(tmp, configFile(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicEx) {
                Files.move(tmp, configFile(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            try {
                Files.writeString(configFile(), payload, StandardCharsets.UTF_8);
            } catch (IOException ignored) {}
        }
    }

    public static BuiltInCape findBuiltIn(String id) {
        if (id == null || id.isBlank()) return null;
        for (BuiltInCape c : BUILT_IN_CAPES) {
            if (c.id().equals(id)) return c;
        }
        return null;
    }

    public static String getEquippedDisplayName(CapeState state) {
        if (state == null || !state.enabled || state.selectedId == null || state.selectedId.isBlank()) {
            return "None (Vanilla)";
        }
        BuiltInCape builtIn = findBuiltIn(state.selectedId);
        return builtIn != null ? builtIn.name() : "None (Vanilla)";
    }

    public static String getActiveCapeId() {
        CapeState st = loadState();
        if (!st.enabled || findBuiltIn(st.selectedId) == null) {
            return "";
        }
        return st.selectedId;
    }

    public static void equipCape(String capeId) {
        BuiltInCape builtIn = findBuiltIn(capeId);
        if (builtIn == null) return;
        CapeState st = new CapeState();
        st.enabled = true;
        st.selectedId = builtIn.id();
        saveState(st);
        cleanupLegacyExternalCapeFile();
    }

    public static void disableCape() {
        CapeState prev = loadState();
        CapeState st = new CapeState();
        st.enabled = false;
        st.selectedId = prev.selectedId != null && findBuiltIn(prev.selectedId) != null ? prev.selectedId : "";
        saveState(st);
        cleanupLegacyExternalCapeFile();
    }

    /** Toggles the given official cape: disables it if already equipped, otherwise equips it. Returns true if now enabled. */
    public static boolean toggleCape(String capeId) {
        BuiltInCape builtIn = findBuiltIn(capeId);
        if (builtIn == null) return false;
        CapeState cur = loadState();
        if (cur.enabled && builtIn.id().equals(cur.selectedId)) {
            disableCape();
            return false;
        }
        equipCape(builtIn.id());
        return true;
    }

    public static void cleanupLegacyExternalCapeFile() {
        try {
            Files.deleteIfExists(LauncherConfig.ROOT_DIR.resolve("active-cape.png"));
        } catch (IOException ignored) {}
    }

    public static Image renderCapeFrontPreview(Image rawCape, int targetW, int targetH) {
        if (rawCape == null || rawCape.isError() || rawCape.getWidth() < 10 || rawCape.getHeight() < 16) {
            return null;
        }
        int iw = (int) rawCape.getWidth();
        int ih = (int) rawCape.getHeight();
        PixelReader reader = rawCape.getPixelReader();
        if (reader == null) return null;

        int srcX = Math.max(0, iw / 64);
        int srcY = Math.max(0, ih / 32);
        int srcW = Math.max(1, (10 * iw) / 64);
        int srcH = Math.max(1, (16 * ih) / 32);

        WritableImage out = new WritableImage(targetW, targetH);
        PixelWriter writer = out.getPixelWriter();
        for (int y = 0; y < targetH; y++) {
            int sy = Math.min(ih - 1, srcY + (y * srcH) / targetH);
            for (int x = 0; x < targetW; x++) {
                int sx = Math.min(iw - 1, srcX + (x * srcW) / targetW);
                writer.setArgb(x, y, reader.getArgb(sx, sy));
            }
        }
        return out;
    }

    public static Image[] loadPreviewFrames(BuiltInCape cape, int targetW, int targetH) {
        int count = cape.animated() ? Math.max(1, cape.frameCount()) : 1;
        Image[] frames = new Image[count];
        for (int i = 0; i < count; i++) {
            try (InputStream in = CapeManager.class.getResourceAsStream(cape.frameResourcePath(i))) {
                if (in != null) {
                    frames[i] = renderCapeFrontPreview(new Image(in), targetW, targetH);
                }
            } catch (Exception ignored) {
            }
        }
        return frames;
    }
}
