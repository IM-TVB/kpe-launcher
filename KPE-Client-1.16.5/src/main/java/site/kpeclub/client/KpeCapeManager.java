package site.kpeclub.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Loads official built-in KPE Launcher capes only (4 animated + 6 static, no external imports).
 * Supports live hot-reload from cape.json, in-game switching, and client-to-client multiplayer sync
 * via the lightweight KPE Cape Sync API (no Minecraft server plugin required).
 */
public final class KpeCapeManager {
    private static final class OfficialCape {
        final String id;
        final String shortName;
        final ResourceLocation[] frames;
        final int delayMs;

        OfficialCape(String id, String shortName, ResourceLocation single) {
            this.id = id;
            this.shortName = shortName;
            this.frames = new ResourceLocation[] { single };
            this.delayMs = 0;
        }

        OfficialCape(String id, String shortName, ResourceLocation[] frames, int delayMs) {
            this.id = id;
            this.shortName = shortName;
            this.frames = frames;
            this.delayMs = delayMs;
        }

        ResourceLocation currentTexture() {
            if (frames.length == 1 || delayMs <= 0) return frames[0];
            int idx = (int) ((System.currentTimeMillis() / delayMs) % frames.length);
            return frames[idx];
        }
    }

    private static final class RemoteEntry {
        final OfficialCape cape;
        final long fetchedAt;

        RemoteEntry(OfficialCape cape, long fetchedAt) {
            this.cape = cape;
            this.fetchedAt = fetchedAt;
        }
    }

    private static final String DEFAULT_CAPE_API = "https://kpelauncher.vercel.app/api/capes";
    private static final String CAPE_API_URL = resolveApiUrl();
    private static final long REMOTE_CACHE_TTL_MS = 60_000L;
    private static final long HEARTBEAT_MS = 240_000L;
    private static final long ERROR_BACKOFF_MS = 30_000L;

    private static final Map<String, OfficialCape> OFFICIAL_CAPES = new LinkedHashMap<String, OfficialCape>();
    private static final String[] CAPE_ORDER = {
            null,
            "kpe_anim_rgb", "kpe_anim_flame", "kpe_anim_cyber", "kpe_anim_galaxy",
            "kpe_royal", "kpe_cyber", "kpe_crimson", "kpe_gold", "kpe_galaxy", "kpe_sakura"
    };
    private static final Pattern ENABLED_PATTERN = Pattern.compile("\"enabled\"\\s*:\\s*(true|false)");
    private static final Pattern SELECTED_PATTERN = Pattern.compile("\"selectedId\"\\s*:\\s*\"([a-z0-9_]+)\"");
    private static final Pattern PAIR_PATTERN = Pattern.compile("\"([a-z0-9_]{3,16})\"\\s*:\\s*\"([a-z0-9_]*)\"");
    private static final File CAPE_CONFIG_FILE = resolveCapeConfigFile();

    private static final Map<String, RemoteEntry> REMOTE_CAPES = new ConcurrentHashMap<String, RemoteEntry>();
    private static final Set<String> PENDING_LOOKUPS = Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());
    private static final ExecutorService SYNC_EXEC = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "kpe-cape-sync");
            t.setDaemon(true);
            return t;
        }
    });

    static {
        registerAnimated("kpe_anim_rgb", "Chroma Wave", 8, 110);
        registerAnimated("kpe_anim_flame", "Inferno", 8, 100);
        registerAnimated("kpe_anim_cyber", "Cyber Pulse", 8, 120);
        registerAnimated("kpe_anim_galaxy", "Starlight", 8, 140);
        registerStatic("kpe_royal", "Royal");
        registerStatic("kpe_cyber", "Cyber");
        registerStatic("kpe_crimson", "Crimson");
        registerStatic("kpe_gold", "Gold Crown");
        registerStatic("kpe_galaxy", "Galaxy");
        registerStatic("kpe_sakura", "Sakura");
    }

    private static void registerStatic(String id, String shortName) {
        OFFICIAL_CAPES.put(id, new OfficialCape(id, shortName,
                new ResourceLocation(KpeClient.MOD_ID, "textures/capes/" + id + ".png")));
    }

    private static void registerAnimated(String id, String shortName, int frameCount, int delayMs) {
        ResourceLocation[] frames = new ResourceLocation[frameCount];
        for (int i = 0; i < frameCount; i++) {
            frames[i] = new ResourceLocation(KpeClient.MOD_ID, "textures/capes/anim/" + id + "_" + i + ".png");
        }
        OFFICIAL_CAPES.put(id, new OfficialCape(id, shortName, frames, delayMs));
    }

    private static int tickCounter = 0;
    private static long lastConfigMod = -1L;
    private static volatile OfficialCape activeLocalCape = null;
    private static volatile String lastPublishedName = "";
    private static volatile String lastPublishedCapeId = null;
    private static volatile long lastPublishAt = 0L;
    private static volatile long syncBackoffUntil = 0L;
    private static volatile boolean batchInFlight = false;

    static {
        String initId = System.getProperty("kpe.cape.id", "").trim();
        if (!initId.isEmpty()) {
            activeLocalCape = OFFICIAL_CAPES.get(initId);
        }
    }

    private KpeCapeManager() {}

    private static String resolveApiUrl() {
        String prop = System.getProperty("kpe.cape.api", "").trim();
        if ("off".equalsIgnoreCase(prop) || "none".equalsIgnoreCase(prop)) return "";
        return prop.isEmpty() ? DEFAULT_CAPE_API : prop;
    }

    private static File resolveCapeConfigFile() {
        String prop = System.getProperty("kpe.cape.config", "");
        if (prop != null && !prop.trim().isEmpty()) {
            return new File(prop.trim());
        }
        String appData = System.getenv("APPDATA");
        if (appData != null && !appData.trim().isEmpty()) {
            return new File(new File(appData, ".kpelauncher"), "cape.json");
        }
        return new File(new File(System.getProperty("user.home", "."), ".kpelauncher"), "cape.json");
    }

    private static String normalizePlayerName(AbstractClientPlayer player) {
        if (player == null) return null;
        String raw = player.getName().getString();
        if (raw == null) return null;
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        int len = lower.length();
        if (len < 3 || len > 16) return null;
        for (int i = 0; i < len; i++) {
            char c = lower.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_';
            if (!ok) return null;
        }
        return lower;
    }

    public static String getActiveCapeShortName() {
        OfficialCape cape = activeLocalCape;
        return cape != null ? cape.shortName : "None";
    }

    public static String getActiveCapeId() {
        OfficialCape cape = activeLocalCape;
        return cape != null ? cape.id : "";
    }

    public static String[] getOfficialCapeIds() {
        return new String[] {
                "kpe_anim_rgb", "kpe_anim_flame", "kpe_anim_cyber", "kpe_anim_galaxy",
                "kpe_royal", "kpe_cyber", "kpe_crimson", "kpe_gold", "kpe_galaxy", "kpe_sakura"
        };
    }

    public static String getCapeDisplayName(String id) {
        OfficialCape cape = id != null ? OFFICIAL_CAPES.get(id) : null;
        return cape != null ? cape.shortName : "None";
    }

    public static ResourceLocation getCapePreviewTexture(String id) {
        OfficialCape cape = id != null ? OFFICIAL_CAPES.get(id) : null;
        return cape != null ? cape.currentTexture() : null;
    }

    public static boolean isCapeAnimated(String id) {
        OfficialCape cape = id != null ? OFFICIAL_CAPES.get(id) : null;
        return cape != null && cape.frames.length > 1;
    }

    public static void toggleCape(String id) {
        OfficialCape cur = activeLocalCape;
        if (cur != null && cur.id.equals(id)) {
            equipCape(null);
        } else {
            equipCape(id);
        }
    }

    public static void cycleCape() {
        OfficialCape cur = activeLocalCape;
        String curId = cur != null ? cur.id : null;
        int idx = 0;
        for (int i = 0; i < CAPE_ORDER.length; i++) {
            if ((curId == null && CAPE_ORDER[i] == null) || (curId != null && curId.equals(CAPE_ORDER[i]))) {
                idx = i;
                break;
            }
        }
        String nextId = CAPE_ORDER[(idx + 1) % CAPE_ORDER.length];
        equipCape(nextId);
    }

    public static void equipCape(String id) {
        OfficialCape next = (id == null || id.isEmpty()) ? null : OFFICIAL_CAPES.get(id);
        activeLocalCape = next;
        saveCapeConfig(next != null ? next.id : null);
        lastPublishAt = 0L; // Trigger immediate sync on next tick
    }

    private static void saveCapeConfig(String id) {
        FileOutputStream out = null;
        try {
            File parent = CAPE_CONFIG_FILE.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            String json = id != null
                    ? "{\n  \"enabled\": true,\n  \"selectedId\": \"" + id + "\"\n}\n"
                    : "{\n  \"enabled\": false,\n  \"selectedId\": \"\"\n}\n";
            out = new FileOutputStream(CAPE_CONFIG_FILE);
            out.write(json.getBytes(StandardCharsets.UTF_8));
            out.flush();
            lastConfigMod = CAPE_CONFIG_FILE.lastModified();
        } catch (Throwable ignored) {
        } finally {
            if (out != null) {
                try { out.close(); } catch (Throwable ignored) {}
            }
        }
    }

    public static void tick(Minecraft client) {
        if (client == null) return;
        if (tickCounter++ % 40 != 0) return;

        reloadLocalConfig();

        if (CAPE_API_URL.isEmpty() || client.player == null) return;
        long now = System.currentTimeMillis();
        if (now < syncBackoffUntil) return;

        String localName = normalizePlayerName(client.player);
        String localCapeId = activeLocalCape != null ? activeLocalCape.id : "";
        if (localName != null) {
            boolean changed = !localName.equals(lastPublishedName) || !localCapeId.equals(lastPublishedCapeId);
            if (changed || (now - lastPublishAt) >= HEARTBEAT_MS) {
                lastPublishedName = localName;
                lastPublishedCapeId = localCapeId;
                lastPublishAt = now;
                publishCapeAsync(localName, localCapeId);
            }
        }

        if (!batchInFlight && !PENDING_LOOKUPS.isEmpty()) {
            flushRemoteLookupsAsync();
        }
    }

    private static void reloadLocalConfig() {
        if (!CAPE_CONFIG_FILE.isFile()) {
            lastConfigMod = -1L;
            String propId = System.getProperty("kpe.cape.id", "").trim();
            activeLocalCape = propId.isEmpty() ? null : OFFICIAL_CAPES.get(propId);
            return;
        }

        long mod = CAPE_CONFIG_FILE.lastModified();
        if (mod == lastConfigMod) return;
        lastConfigMod = mod;

        FileInputStream in = null;
        try {
            in = new FileInputStream(CAPE_CONFIG_FILE);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            int n;
            int total = 0;
            while ((n = in.read(buf)) != -1) {
                total += n;
                if (total > 16384) return;
                out.write(buf, 0, n);
            }
            String json = new String(out.toByteArray(), StandardCharsets.UTF_8);
            Matcher em = ENABLED_PATTERN.matcher(json);
            if (!em.find() || !"true".equals(em.group(1))) {
                activeLocalCape = null;
                return;
            }
            Matcher sm = SELECTED_PATTERN.matcher(json);
            if (sm.find()) {
                activeLocalCape = OFFICIAL_CAPES.get(sm.group(1));
            } else {
                activeLocalCape = null;
            }
        } catch (Throwable ignored) {
            activeLocalCape = null;
        } finally {
            if (in != null) {
                try { in.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static void publishCapeAsync(final String playerName, final String capeId) {
        SYNC_EXEC.execute(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                try {
                    URL url = new URL(CAPE_API_URL);
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("POST");
                    conn.setConnectTimeout(2500);
                    conn.setReadTimeout(2500);
                    conn.setDoOutput(true);
                    conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                    conn.setRequestProperty("User-Agent", "KPEClient/1.2.75");
                    byte[] payload = ("{\"name\":\"" + playerName + "\",\"cape\":\"" + capeId + "\"}")
                            .getBytes(StandardCharsets.UTF_8);
                    OutputStream os = conn.getOutputStream();
                    os.write(payload);
                    os.flush();
                    os.close();
                    int code = conn.getResponseCode();
                    if (code < 200 || code >= 300) {
                        syncBackoffUntil = System.currentTimeMillis() + ERROR_BACKOFF_MS;
                    }
                } catch (Throwable ignored) {
                    syncBackoffUntil = System.currentTimeMillis() + ERROR_BACKOFF_MS;
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }
        });
    }

    private static void flushRemoteLookupsAsync() {
        final List<String> batch = new ArrayList<String>(32);
        Iterator<String> it = PENDING_LOOKUPS.iterator();
        while (it.hasNext() && batch.size() < 32) {
            String name = it.next();
            it.remove();
            batch.add(name);
        }
        if (batch.isEmpty()) return;

        batchInFlight = true;
        SYNC_EXEC.execute(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                try {
                    StringBuilder qs = new StringBuilder();
                    for (int i = 0; i < batch.size(); i++) {
                        if (i > 0) qs.append(',');
                        qs.append(URLEncoder.encode(batch.get(i), "UTF-8"));
                    }
                    String sep = CAPE_API_URL.contains("?") ? "&" : "?";
                    URL url = new URL(CAPE_API_URL + sep + "players=" + qs.toString());
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("GET");
                    conn.setConnectTimeout(2500);
                    conn.setReadTimeout(2500);
                    conn.setRequestProperty("User-Agent", "KPEClient/1.2.75");
                    int code = conn.getResponseCode();
                    long now = System.currentTimeMillis();
                    if (code >= 200 && code < 300) {
                        InputStream is = conn.getInputStream();
                        ByteArrayOutputStream out = new ByteArrayOutputStream();
                        byte[] buf = new byte[1024];
                        int n;
                        int total = 0;
                        while ((n = is.read(buf)) != -1) {
                            total += n;
                            if (total > 32768) break;
                            out.write(buf, 0, n);
                        }
                        is.close();
                        String body = new String(out.toByteArray(), StandardCharsets.UTF_8);
                        // Default every queried player to null so non-KPE users stay cached for TTL
                        for (int i = 0; i < batch.size(); i++) {
                            REMOTE_CAPES.put(batch.get(i), new RemoteEntry(null, now));
                        }
                        Matcher m = PAIR_PATTERN.matcher(body);
                        while (m.find()) {
                            String pName = m.group(1);
                            String cId = m.group(2);
                            OfficialCape found = (cId == null || cId.isEmpty()) ? null : OFFICIAL_CAPES.get(cId);
                            REMOTE_CAPES.put(pName, new RemoteEntry(found, now));
                        }
                    } else {
                        syncBackoffUntil = now + ERROR_BACKOFF_MS;
                    }
                } catch (Throwable ignored) {
                    syncBackoffUntil = System.currentTimeMillis() + ERROR_BACKOFF_MS;
                } finally {
                    if (conn != null) conn.disconnect();
                    batchInFlight = false;
                }
            }
        });
    }

    public static ResourceLocation getCapeTexture(AbstractClientPlayer player) {
        if (player == null) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && player == mc.player) {
            OfficialCape local = activeLocalCape;
            return local != null ? local.currentTexture() : null;
        }
        if (CAPE_API_URL.isEmpty()) return null;

        String name = normalizePlayerName(player);
        if (name == null) return null;
        long now = System.currentTimeMillis();
        RemoteEntry entry = REMOTE_CAPES.get(name);
        if (entry != null) {
            if ((now - entry.fetchedAt) > REMOTE_CACHE_TTL_MS && now >= syncBackoffUntil && PENDING_LOOKUPS.size() < 64) {
                PENDING_LOOKUPS.add(name);
            }
            return entry.cape != null ? entry.cape.currentTexture() : null;
        }
        if (now >= syncBackoffUntil && PENDING_LOOKUPS.size() < 64) {
            PENDING_LOOKUPS.add(name);
        }
        return null;
    }
}
