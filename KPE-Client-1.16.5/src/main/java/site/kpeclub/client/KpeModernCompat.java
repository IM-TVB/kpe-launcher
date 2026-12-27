package site.kpeclub.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Registry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Client-side backport of modern (1.20.5 - 1.21.11) entity attributes and scale for Minecraft 1.16.5.
 *
 * <p>Modern servers' {@code minecraft:scale} attribute is stripped by ViaBackwards before it can
 * reach a 1.16.5 client (there is no pre-1.20.5 equivalent), so this class also supports:
 * <ul>
 *   <li>{@code kpe:scale} plugin messages (if the server sends them),</li>
 *   <li>vanilla {@code /attribute ... minecraft:scale base set <value>} chat feedback,</li>
 *   <li>client-only {@code /kpe-scale} overrides stored in {@code config/kpeclient-scale.properties}.</li>
 * </ul>
 * All of these feed the same {@link #getScale(Entity)} lookup used by {@code EntityScaleRenderMixin}.
 */
public final class KpeModernCompat {
    public static final ResourceLocation SCALE_ID = new ResourceLocation("minecraft", "scale");
    public static final ResourceLocation LEGACY_SCALE_ID = new ResourceLocation("minecraft", "generic.scale");
    /**
     * Custom plugin channel that carries entity scales to 1.16.5 clients. ViaBackwards strips
     * {@code minecraft:scale} from attribute packets (no pre-1.20.5 equivalent exists), so this
     * is the only way a modern server can forward scale data to a 1.16.5 client via packets.
     * Payload: repeated {@code VarInt entityId, Float scale}.
     */
    public static final ResourceLocation SCALE_CHANNEL = new ResourceLocation("kpe", "scale");

    private static final Pattern BASE_SET_PATTERN = Pattern.compile(
            "Base value for attribute attribute\\.name\\.(?:generic\\.)?scale for entity ([A-Za-z0-9_]+) set to ([0-9]+(?:\\.[0-9]+)?)",
            Pattern.CASE_INSENSITIVE);

    private static final Map<Integer, Float> ENTITY_SCALES = new ConcurrentHashMap<>();
    private static final Set<Attribute> SCALE_ATTRIBUTES = new CopyOnWriteArraySet<>();
    private static final Map<String, Float> CLIENT_PLAYER_SCALES = new ConcurrentHashMap<>();
    private static final Map<String, Float> CLIENT_TYPE_SCALES = new ConcurrentHashMap<>();
    private static final Set<String> LOGGED_PAYLOAD_CHANNELS = new CopyOnWriteArraySet<>();
    private static float clientHologramScale = 1.0f;
    private static boolean debugPayloads = false;
    private static Path configFile;

    private KpeModernCompat() {}

    /** Registers modern attribute IDs before the client registry is frozen. Safe to call more than once. */
    public static void registerModernAttributes() {
        // 1.21.2+ IDs (no generic. prefix) and 1.16-style generic.* aliases emitted by ViaVersion
        register("scale", 1.0, 0.0625, 16.0);
        register("generic.scale", 1.0, 0.0625, 16.0);

        register("gravity", 0.08, -1.0, 10.0);
        register("generic.gravity", 0.08, -1.0, 10.0);
        register("step_height", 0.5, 0.0, 10.0);
        register("generic.step_height", 0.5, 0.0, 10.0);
        register("jump_strength", 0.42, 0.0, 10.0);
        register("generic.jump_strength", 0.42, 0.0, 10.0);
        register("fall_damage_multiplier", 1.0, 0.0, 100.0);
        register("generic.fall_damage_multiplier", 1.0, 0.0, 100.0);
        register("attack_knockback", 0.0, 0.0, 100.0);
        register("generic.attack_knockback", 0.0, 0.0, 100.0);
        register("safe_fall_distance", 3.0, 0.0, 100.0);
        register("generic.safe_fall_distance", 3.0, 0.0, 100.0);
        register("block_interaction_range", 4.5, 0.0, 64.0);
        register("generic.block_interaction_range", 4.5, 0.0, 64.0);
        register("entity_interaction_range", 3.0, 0.0, 64.0);
        register("generic.entity_interaction_range", 3.0, 0.0, 64.0);
        register("max_absorption", 0.0, 0.0, 1024.0);
        register("generic.max_absorption", 0.0, 0.0, 1024.0);
        register("burning_time", 1.0, 0.0, 100.0);
        register("generic.burning_time", 1.0, 0.0, 100.0);
        register("oxygen_bonus", 0.0, -1024.0, 1024.0);
        register("generic.oxygen_bonus", 0.0, -1024.0, 1024.0);
        register("flying_speed", 0.05, 0.0, 10.0);
        register("generic.flying_speed", 0.05, 0.0, 10.0);

        SCALE_ATTRIBUTES.clear();
        Attribute scale = Registry.ATTRIBUTE.get(SCALE_ID);
        if (scale != null) SCALE_ATTRIBUTES.add(scale);
        Attribute legacy = Registry.ATTRIBUTE.get(LEGACY_SCALE_ID);
        if (legacy != null) SCALE_ATTRIBUTES.add(legacy);
    }

    private static void register(String path, double defaultValue, double min, double max) {
        try {
            if (Registry.ATTRIBUTE.get(new ResourceLocation("minecraft", path)) != null) return;
            RangedAttribute attr = new RangedAttribute("attribute.name." + path, defaultValue, min, max);
            attr.setSyncable(true);
            Registry.register(Registry.ATTRIBUTE, path, attr);
        } catch (Throwable ignored) {
            // Already registered or the registry is frozen: rendering still works via the packet hook.
        }
    }

    /** Captures the server-provided scale value after vanilla has applied attribute modifiers. */
    public static void onAttributesUpdated(ClientboundUpdateAttributesPacket packet) {
        if (SCALE_ATTRIBUTES.isEmpty() || packet == null) return;
        Attribute matched = null;
        for (ClientboundUpdateAttributesPacket.AttributeSnapshot snapshot : packet.getValues()) {
            if (SCALE_ATTRIBUTES.contains(snapshot.getAttribute())) {
                matched = snapshot.getAttribute();
                break;
            }
        }
        if (matched == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) return;
        Entity entity = mc.level.getEntity(packet.getEntityId());
        if (!(entity instanceof LivingEntity)) return;
        try {
            double value = ((LivingEntity) entity).getAttributeValue(matched);
            if (value > 0.0 && value < 64.0) {
                ENTITY_SCALES.put(entity.getId(), clampScale((float) value));
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Reads plugin messages. Applies {@code kpe:scale} payloads and, when debugging is enabled,
     * logs every channel once so unused server-provided scale channels can be discovered.
     */
    public static void onCustomPayload(ResourceLocation channel, FriendlyByteBuf data) {
        if (channel == null) return;
        if (SCALE_CHANNEL.equals(channel)) {
            applyPluginScale(data);
            return;
        }
        if (debugPayloads && LOGGED_PAYLOAD_CHANNELS.add(channel.toString())) {
            int len = data != null ? data.readableBytes() : 0;
            System.out.println("[KPE Payload] channel=" + channel + " len=" + len);
        }
    }

    /** Applies entity scales received through the {@code kpe:scale} plugin channel. */
    public static void applyPluginScale(FriendlyByteBuf data) {
        if (data == null) return;
        try {
            while (data.isReadable()) {
                int entityId = data.readVarInt();
                float scale = data.readFloat();
                if (scale > 0.0f && Float.isFinite(scale)) {
                    ENTITY_SCALES.put(entityId, clampScale(scale));
                } else {
                    ENTITY_SCALES.remove(entityId);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Client-only fallback: parses vanilla {@code /attribute} command feedback so that running
     * {@code /attribute @s minecraft:scale base set 2.0} on a server scales the named player
     * locally on a 1.16.5 client even though ViaBackwards removed the attribute from the packet.
     */
    public static void onChatMessage(Component message) {
        if (message == null) return;
        String text;
        try {
            text = message.getString();
        } catch (Throwable ignored) {
            return;
        }
        Matcher m = BASE_SET_PATTERN.matcher(text);
        if (!m.find()) return;
        String name = m.group(1);
        float scale;
        try {
            scale = Float.parseFloat(m.group(2));
        } catch (NumberFormatException ignored) {
            return;
        }
        if (scale <= 0.0f || !Float.isFinite(scale)) return;
        CLIENT_PLAYER_SCALES.put(name.toLowerCase(Locale.ROOT), clampScale(scale));
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.level != null) {
            for (Entity e : mc.level.players()) {
                if (name.equalsIgnoreCase(e.getName().getString())) {
                    ENTITY_SCALES.put(e.getId(), clampScale(scale));
                }
            }
        }
    }

    /**
     * Handles the client-only {@code /kpe-scale} command, returning true when the message was
     * consumed locally and must not be sent to the server.
     *
     * <pre>
     * /kpe-scale help
     * /kpe-scale player &lt;name&gt; &lt;scale&gt;
     * /kpe-scale entity &lt;minecraft:type&gt; &lt;scale&gt;
     * /kpe-scale hologram &lt;scale&gt;
     * /kpe-scale debug
     * /kpe-scale reset
     * </pre>
     */
    public static boolean handleScaleCommand(String message) {
        if (message == null || !message.trim().toLowerCase(Locale.ROOT).startsWith("/kpe-scale")) return false;
        Minecraft mc = Minecraft.getInstance();
        String[] parts = message.trim().split("\\s+");
        if (parts.length == 1 || (parts.length == 2 && parts[1].equalsIgnoreCase("help"))) {
            clientMessage(mc, "KPE Client scale (client-only): /kpe-scale player <name> <size> | entity <type> <size> | hologram <size> | debug | reset");
            return true;
        }
        try {
            String cmd = parts[1].toLowerCase(Locale.ROOT);
            if (cmd.equals("debug") && parts.length == 2) {
                debugPayloads = !debugPayloads;
                LOGGED_PAYLOAD_CHANNELS.clear();
                clientMessage(mc, "KPE Client: payload channel logging " + (debugPayloads ? "ON" : "OFF"));
                saveClientScaleConfig();
                return true;
            }
            if (cmd.equals("reset") && parts.length == 2) {
                CLIENT_PLAYER_SCALES.clear();
                CLIENT_TYPE_SCALES.clear();
                ENTITY_SCALES.clear();
                clientHologramScale = 1.0f;
                saveClientScaleConfig();
                clientMessage(mc, "KPE Client: all client-side scale overrides cleared");
                return true;
            }
            if (cmd.equals("hologram") && parts.length == 3) {
                clientHologramScale = clampScale(Float.parseFloat(parts[2]));
                clientMessage(mc, "KPE Client: hologram scale = " + clientHologramScale);
                saveClientScaleConfig();
                return true;
            }
            if (parts.length != 4) {
                clientMessage(mc, "Usage: /kpe-scale player <name> <size> | entity <type> <size> | hologram <size>");
                return true;
            }
            float scale = clampScale(Float.parseFloat(parts[3]));
            switch (cmd) {
                case "player":
                    CLIENT_PLAYER_SCALES.put(parts[2].toLowerCase(Locale.ROOT), scale);
                    clientMessage(mc, "KPE Client: " + parts[2] + " scale = " + scale);
                    break;
                case "entity":
                    String type = parts[2].toLowerCase(Locale.ROOT);
                    if (!type.contains(":")) type = "minecraft:" + type;
                    CLIENT_TYPE_SCALES.put(type, scale);
                    clientMessage(mc, "KPE Client: " + type + " scale = " + scale);
                    break;
                default:
                    clientMessage(mc, "Unknown target: " + parts[1]);
                    return true;
            }
            saveClientScaleConfig();
        } catch (Exception e) {
            clientMessage(mc, "Invalid scale value. Use a number between 0.0625 and 16.");
        }
        return true;
    }

    private static void clientMessage(Minecraft mc, String text) {
        if (mc != null && mc.player != null) {
            mc.player.displayClientMessage(new TextComponent(text), false);
        } else {
            System.out.println("[KPE Client] " + text);
        }
    }

    /** Loads client-only scale overrides from {@code config/kpeclient-scale.properties}. */
    public static void loadClientScaleConfig() {
        try {
            Minecraft mc = Minecraft.getInstance();
            Path gameDir = mc != null && mc.gameDirectory != null ? mc.gameDirectory.toPath() : null;
            if (gameDir == null) return;
            configFile = gameDir.resolve("config").resolve("kpeclient-scale.properties");
            if (!Files.isRegularFile(configFile)) return;
            CLIENT_PLAYER_SCALES.clear();
            CLIENT_TYPE_SCALES.clear();
            clientHologramScale = 1.0f;
            debugPayloads = false;
            for (String raw : Files.readAllLines(configFile, StandardCharsets.UTF_8)) {
                String line = raw.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                int eq = line.indexOf('=');
                if (eq < 1) continue;
                String key = line.substring(0, eq).trim();
                String value = line.substring(eq + 1).trim();
                try {
                    if (key.equalsIgnoreCase("hologram")) {
                        clientHologramScale = clampScale(Float.parseFloat(value));
                    } else if (key.equalsIgnoreCase("debugPayloads")) {
                        debugPayloads = Boolean.parseBoolean(value);
                    } else if (key.toLowerCase(Locale.ROOT).startsWith("player.")) {
                        CLIENT_PLAYER_SCALES.put(key.substring(7).toLowerCase(Locale.ROOT), clampScale(Float.parseFloat(value)));
                    } else if (key.toLowerCase(Locale.ROOT).startsWith("entity.")) {
                        CLIENT_TYPE_SCALES.put(key.substring(7).toLowerCase(Locale.ROOT), clampScale(Float.parseFloat(value)));
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /** Persists the current client-only scale overrides. */
    public static void saveClientScaleConfig() {
        try {
            if (configFile == null) {
                Minecraft mc = Minecraft.getInstance();
            Path gameDir = mc != null && mc.gameDirectory != null ? mc.gameDirectory.toPath() : null;
                if (gameDir == null) return;
                configFile = gameDir.resolve("config").resolve("kpeclient-scale.properties");
            }
            List<String> lines = new ArrayList<>();
            lines.add("# KPE Client 1.16.5 client-only scale overrides (no server plugin required)");
            lines.add("# /kpe-scale player <name> <size> | entity <type> <size> | hologram <size> | debug | reset");
            lines.add("hologram=" + clientHologramScale);
            lines.add("debugPayloads=" + debugPayloads);
            for (Map.Entry<String, Float> e : CLIENT_PLAYER_SCALES.entrySet()) {
                lines.add("player." + e.getKey() + "=" + e.getValue());
            }
            for (Map.Entry<String, Float> e : CLIENT_TYPE_SCALES.entrySet()) {
                lines.add("entity." + e.getKey() + "=" + e.getValue());
            }
            Files.createDirectories(configFile.getParent());
            Files.write(configFile, lines, StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
        }
    }

    public static void removeEntities(int[] entityIds) {
        if (entityIds == null) return;
        for (int id : entityIds) ENTITY_SCALES.remove(id);
    }

    /** Returns the visual scale multiplier for an entity, or 1.0 when no scale was sent/configured. */
    public static float getScale(Entity entity) {
        if (entity == null) return 1.0f;
        Float explicit = ENTITY_SCALES.get(entity.getId());
        if (explicit != null) return explicit;
        Float byName = CLIENT_PLAYER_SCALES.get(entity.getName().getString().toLowerCase(Locale.ROOT));
        if (byName != null) return byName;
        if (isHologram(entity) && clientHologramScale != 1.0f) return clientHologramScale;
        try {
            Float byType = CLIENT_TYPE_SCALES.get(Registry.ENTITY_TYPE.getKey(entity.getType()).toString().toLowerCase(Locale.ROOT));
            if (byType != null) return byType;
        } catch (Throwable ignored) {
        }
        return 1.0f;
    }

    /** True when this entity is a modern hologram translated to a named ArmorStand by ViaVersion. */
    public static boolean isHologram(Entity entity) {
        return entity instanceof net.minecraft.world.entity.decoration.ArmorStand
                && ((net.minecraft.world.entity.decoration.ArmorStand) entity).hasCustomName();
    }

    public static void clear() {
        ENTITY_SCALES.clear();
    }

    private static float clampScale(float scale) {
        return Math.max(0.0625f, Math.min(16.0f, scale));
    }
}
