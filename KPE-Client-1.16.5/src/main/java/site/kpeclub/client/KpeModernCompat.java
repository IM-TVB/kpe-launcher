package site.kpeclub.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Registry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * Client-side backport of modern (1.20.5 - 1.21.11) entity attributes for Minecraft 1.16.5.
 *
 * <p>Modern SMP servers (e.g. ViaVersion-backed 1.21.x servers) send entity attribute updates
 * using IDs such as {@code minecraft:scale} that do not exist in 1.16.5's attribute registry.
 * Vanilla logs {@code Entity ... does not have attribute null} and renders every player, mob and
 * hologram at 1.0x. Registering the modern IDs (plus the legacy {@code generic.*} aliases used by
 * ViaVersion) lets the 1.16.5 client decode those packets and apply the scale value at render time.
 */
public final class KpeModernCompat {
    public static final ResourceLocation SCALE_ID = new ResourceLocation("minecraft", "scale");
    public static final ResourceLocation LEGACY_SCALE_ID = new ResourceLocation("minecraft", "generic.scale");
    /**
     * Custom plugin channel that carries entity scales to 1.16.5 clients. ViaBackwards strips
     * {@code minecraft:scale} from attribute packets (no pre-1.20.5 equivalent exists), so this
     * is the only way a modern server can forward scale data to a 1.16.5 client.
     * Payload: repeated {@code VarInt entityId, Float scale}.
     */
    public static final ResourceLocation SCALE_CHANNEL = new ResourceLocation("kpe", "scale");

    private static final Map<Integer, Float> ENTITY_SCALES = new ConcurrentHashMap<>();
    private static final Set<Attribute> SCALE_ATTRIBUTES = new CopyOnWriteArraySet<>();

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
                ENTITY_SCALES.put(entity.getId(), (float) Math.max(0.0625, Math.min(16.0, value)));
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Applies entity scales received through the {@code kpe:scale} plugin channel.
     * The packet data may carry one or more {@code VarInt entityId, Float scale} pairs.
     */
    public static void applyPluginScale(FriendlyByteBuf data) {
        if (data == null) return;
        try {
            while (data.isReadable()) {
                int entityId = data.readVarInt();
                float scale = data.readFloat();
                if (scale > 0.0f && Float.isFinite(scale)) {
                    ENTITY_SCALES.put(entityId, Math.max(0.0625f, Math.min(16.0f, scale)));
                } else {
                    ENTITY_SCALES.remove(entityId);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static void removeEntities(int[] entityIds) {
        if (entityIds == null) return;
        for (int id : entityIds) ENTITY_SCALES.remove(id);
    }

    /** Returns the visual scale multiplier for an entity, or 1.0 when no modern scale was sent. */
    public static float getScale(Entity entity) {
        if (entity == null) return 1.0f;
        Float s = ENTITY_SCALES.get(entity.getId());
        return s != null ? s : 1.0f;
    }

    /** True when this entity is a modern hologram translated to a named ArmorStand by ViaVersion. */
    public static boolean isHologram(Entity entity) {
        return entity instanceof net.minecraft.world.entity.decoration.ArmorStand
                && ((net.minecraft.world.entity.decoration.ArmorStand) entity).hasCustomName();
    }

    public static void clear() {
        ENTITY_SCALES.clear();
    }
}
