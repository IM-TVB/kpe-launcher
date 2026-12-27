package site.kpeclub.client.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeConfig;
import site.kpeclub.client.KpeModernCompat;

import java.util.Arrays;

@Mixin(EntityRenderDispatcher.class)
public class EntityRenderCullMixin {
    @Unique private static boolean kpeclient$boostActive = false;
    @Unique private static boolean kpeclient$smartZoom = false;
    @Unique private static int kpeclient$frameTier = 0;
    @Unique private static Entity kpeclient$localPlayer = null;
    @Unique private static boolean kpeclient$hasLook = false;
    @Unique private static double kpeclient$lookX = 0.0;
    @Unique private static double kpeclient$lookY = 0.0;
    @Unique private static double kpeclient$lookZ = 1.0;
    @Unique private static int kpeclient$renderedTntCount = 0;
    @Unique private static int kpeclient$renderedItemCount = 0;
    @Unique private static int kpeclient$renderedFarPlayerCount = 0;
    @Unique private static int kpeclient$renderedOtherEntityCount = 0;

    // Zero-allocation spatial pile coalescer (128-slot open-addressed table for 2x2x2 block cells)
    @Unique private static final int CELL_MASK = 127;
    @Unique private static final long[] kpeclient$cellKeys = new long[128];
    @Unique private static final byte[] kpeclient$cellCounts = new byte[128];

    @Inject(method = "prepare", at = @At("HEAD"))
    private void kpeclient$resetFrameCounters(Level level, Camera camera, Entity crosshairPickEntity, CallbackInfo ci) {
        KpeClient.renderFrameId++;
        KpeConfig cfg = KpeClient.config;
        kpeclient$boostActive = cfg != null && cfg.fpsBoost;
        kpeclient$smartZoom = KpeClient.isSmartZoomActive();
        kpeclient$frameTier = KpeClient.perfTier;
        Minecraft mc = Minecraft.getInstance();
        kpeclient$localPlayer = mc != null ? mc.player : null;
        if (camera != null) {
            double yawRad = Math.toRadians(camera.getYRot());
            double pitchRad = Math.toRadians(camera.getXRot());
            double cosPitch = Math.cos(pitchRad);
            kpeclient$lookX = -Math.sin(yawRad) * cosPitch;
            kpeclient$lookY = -Math.sin(pitchRad);
            kpeclient$lookZ = Math.cos(yawRad) * cosPitch;
            kpeclient$hasLook = true;
        } else {
            kpeclient$hasLook = false;
        }
        kpeclient$renderedTntCount = 0;
        kpeclient$renderedItemCount = 0;
        kpeclient$renderedFarPlayerCount = 0;
        kpeclient$renderedOtherEntityCount = 0;
        Arrays.fill(kpeclient$cellCounts, (byte) 0);
    }

    @Unique
    private static boolean kpeclient$allowItemPileCell(double x, double y, double z, int maxPerCell) {
        long cx = ((long) Math.floor(x)) >> 1;
        long cy = ((long) Math.floor(y)) >> 1;
        long cz = ((long) Math.floor(z)) >> 1;
        long key = (cx & 0x3FFFFFL) | ((cz & 0x3FFFFFL) << 22) | ((cy & 0xFFFFFL) << 44);
        int slot = (int) ((key ^ (key >>> 32)) * 0x9E3779B97F4A7C15L >>> 57) & CELL_MASK;
        for (int probe = 0; probe < 4; probe++) {
            int idx = (slot + probe) & CELL_MASK;
            byte cnt = kpeclient$cellCounts[idx];
            if (cnt == 0) {
                kpeclient$cellKeys[idx] = key;
                kpeclient$cellCounts[idx] = 1;
                return true;
            }
            if (kpeclient$cellKeys[idx] == key) {
                if (cnt >= maxPerCell) return false;
                kpeclient$cellCounts[idx] = (byte) (cnt + 1);
                return true;
            }
        }
        return true;
    }

    // Stage 1 (HEAD): Fast behind-camera cone, distance & vertical-plane rejection before vanilla Frustum AABB math
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void kpeclient$cullDistantEntities(
            E entity, Frustum frustum, double camX, double camY, double camZ,
            CallbackInfoReturnable<Boolean> cir) {
        if (!kpeclient$boostActive || entity == null) return;
        // Never cull modern holograms (TextDisplay -> named ArmorStand via ViaVersion).
        if (KpeModernCompat.isHologram(entity)) return;

        // Always allow players (distance-capped only on-screen), projectiles, and bosses
        if (entity instanceof Player
                || entity instanceof Projectile
                || entity instanceof EnderDragon
                || entity instanceof WitherBoss) {
            return;
        }

        double dx = entity.getX() - camX;
        double dy = entity.getY() - camY;
        double dz = entity.getZ() - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;

        // Fast behind-camera reject (3 multiplies vs 6 frustum-plane AABB tests)
        double behindMinSq = kpeclient$frameTier >= 3 ? 36.0 : 100.0;
        if (kpeclient$hasLook && distSq > behindMinSq) {
            double dot = dx * kpeclient$lookX + dy * kpeclient$lookY + dz * kpeclient$lookZ;
            if (dot < -6.0) {
                cir.setReturnValue(Boolean.FALSE);
                return;
            }
        }

        int tier = kpeclient$frameTier;

        // While Smart Zoom is active, keep forward entities visible for far scouting
        if (kpeclient$smartZoom) return;

        // Under FPS pressure, skip entities far above/below the player (caves/stacked farms)
        if (tier >= 1 && distSq > 256.0 && (dy > 24.0 || dy < -24.0)) {
            cir.setReturnValue(Boolean.FALSE);
            return;
        }

        if (entity instanceof PrimedTnt) {
            double maxSq = tier >= 3 ? 484.0 : (tier == 2 ? 900.0 : (tier == 1 ? 1225.0 : 1600.0));
            if (distSq > maxSq) cir.setReturnValue(Boolean.FALSE);
            return;
        }
        if (entity instanceof ItemEntity || entity instanceof ExperienceOrb) {
            double maxSq = tier >= 3 ? 100.0 : (tier == 2 ? 256.0 : (tier == 1 ? 361.0 : 484.0));
            if (distSq > maxSq) cir.setReturnValue(Boolean.FALSE);
            return;
        }
        if (entity instanceof ArmorStand
                || entity instanceof ItemFrame
                || entity instanceof Painting
                || entity instanceof AmbientCreature) {
            double maxSq = tier >= 3 ? 196.0 : (tier == 2 ? 400.0 : (tier == 1 ? 676.0 : 1024.0));
            if (distSq > maxSq) cir.setReturnValue(Boolean.FALSE);
            return;
        }
        double maxOtherSq = tier >= 3 ? 400.0 : (tier == 2 ? 1296.0 : (tier == 1 ? 1764.0 : 2304.0));
        if (distSq > maxOtherSq) {
            cir.setReturnValue(Boolean.FALSE);
        }
    }

    // Stage 2 (RETURN): Adaptive per-frame crowd caps & spatial pile coalescing for visible entities
    @Inject(method = "shouldRender", at = @At("RETURN"), cancellable = true)
    private <E extends Entity> void kpeclient$capVisibleCrowds(
            E entity, Frustum frustum, double camX, double camY, double camZ,
            CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || !kpeclient$boostActive || entity == null) return;
        if (KpeModernCompat.isHologram(entity)) return;

        if (entity instanceof Projectile
                || entity instanceof EnderDragon
                || entity instanceof WitherBoss) {
            return;
        }

        double dx = entity.getX() - camX;
        double dy = entity.getY() - camY;
        double dz = entity.getZ() - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;
        int tier = kpeclient$frameTier;

        // Mass-Player cap: never cull local player, Smart Zoom targets, or nearby PvP players (<= 16 blocks)
        if (entity instanceof Player) {
            if (kpeclient$smartZoom) return;
            if (entity == kpeclient$localPlayer || distSq <= 256.0) return;
            int maxFarPlayers = tier >= 3 ? 8 : (tier == 2 ? 12 : (tier == 1 ? 20 : 32));
            int maxVeryFar = tier >= 3 ? 4 : (tier == 2 ? 8 : (tier == 1 ? 14 : 20));
            if (++kpeclient$renderedFarPlayerCount > maxFarPlayers
                    || (kpeclient$renderedFarPlayerCount > maxVeryFar && distSq > 4096.0)) {
                cir.setReturnValue(Boolean.FALSE);
            }
            return;
        }

        // TNT Boom cap: always render lethal TNT (<= 6 blocks)
        if (entity instanceof PrimedTnt) {
            if (distSq <= 36.0) return;
            int maxTnt = tier >= 3 ? 5 : (tier == 2 ? 8 : (tier == 1 ? 14 : 24));
            if (++kpeclient$renderedTntCount > maxTnt) {
                cir.setReturnValue(Boolean.FALSE);
            }
            return;
        }

        // Dropped items & XP orbs: spatial pile coalescing (<=3 per 2x2x2 cell beyond 4b) + total cap
        if (entity instanceof ItemEntity || entity instanceof ExperienceOrb) {
            int maxPerPile = tier >= 3 ? 1 : (tier == 2 ? 2 : 3);
            if (distSq > 16.0 && !kpeclient$allowItemPileCell(entity.getX(), entity.getY(), entity.getZ(), maxPerPile)) {
                cir.setReturnValue(Boolean.FALSE);
                return;
            }
            int maxItems = tier >= 3 ? 6 : (tier == 2 ? 12 : (tier == 1 ? 20 : 32));
            if (++kpeclient$renderedItemCount > maxItems) {
                cir.setReturnValue(Boolean.FALSE);
            }
            return;
        }

        // Other mobs & decorations: always render within 8 blocks
        if (distSq <= 64.0) return;
        int maxOther = tier >= 3 ? 10 : (tier == 2 ? 18 : (tier == 1 ? 30 : 48));
        if (++kpeclient$renderedOtherEntityCount > maxOther) {
            cir.setReturnValue(Boolean.FALSE);
        }
    }
}
