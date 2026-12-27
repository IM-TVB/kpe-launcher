package site.kpeclub.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeConfig;

/**
 * Throttles client-side entity ticking for distant non-player entities to cut main-thread CPU
 * load on older dual-core CPUs (e.g. Core 2 Duo) in survival, SMP, and far-chunk worlds.
 * Player position, perf tier, and active state are hoisted once per tick so a world with hundreds
 * of entities does not repeat singleton lookups and zoom checks for every entity.
 */
@Mixin(ClientLevel.class)
public class EntityTickCullMixin {
    @Unique private static int kpeclient$lastTickId = -1;
    @Unique private static boolean kpeclient$active = false;
    @Unique private static boolean kpeclient$smartZoom = false;
    @Unique private static Entity kpeclient$localPlayer = null;
    @Unique private static double kpeclient$px = 0.0;
    @Unique private static double kpeclient$py = 0.0;
    @Unique private static double kpeclient$pz = 0.0;
    @Unique private static int kpeclient$tickTier = 0;

    @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
    private void kpeclient$throttleDistantEntityTick(Entity entity, CallbackInfo ci) {
        int tickId = KpeClient.clientTickId;
        if (tickId != kpeclient$lastTickId) {
            kpeclient$lastTickId = tickId;
            KpeConfig cfg = KpeClient.config;
            kpeclient$active = cfg != null && cfg.fpsBoost && cfg.fpsBoostEntityTickCull;
            kpeclient$smartZoom = KpeClient.isSmartZoomActive();
            kpeclient$tickTier = KpeClient.perfTier;
            Minecraft mc = kpeclient$active ? Minecraft.getInstance() : null;
            kpeclient$localPlayer = mc != null ? mc.player : null;
            if (kpeclient$localPlayer != null) {
                kpeclient$px = kpeclient$localPlayer.getX();
                kpeclient$py = kpeclient$localPlayer.getY();
                kpeclient$pz = kpeclient$localPlayer.getZ();
            }
        }
        if (!kpeclient$active || kpeclient$smartZoom || entity == null || entity == kpeclient$localPlayer) return;

        // Never throttle players, projectiles, TNT, bosses, or ridden vehicles
        if (entity instanceof Player
                || entity instanceof Projectile
                || entity instanceof PrimedTnt
                || entity instanceof EnderDragon
                || entity instanceof WitherBoss
                || entity.isVehicle()
                || entity.isPassenger()) {
            return;
        }
        if (kpeclient$localPlayer == null) return;

        double dx = entity.getX() - kpeclient$px;
        double dy = entity.getY() - kpeclient$py;
        double dz = entity.getZ() - kpeclient$pz;
        double distSq = dx * dx + dy * dy + dz * dz;

        int tier = kpeclient$tickTier;
        double safeDistSq = tier >= 3 ? 144.0 : (tier == 2 ? 256.0 : (tier == 1 ? 400.0 : 625.0));
        if (distSq <= safeDistSq) return;

        int stride = tier >= 3 ? 8 : (tier == 2 ? 4 : (tier == 1 ? 3 : 2));
        if (((tickId + entity.getId()) % stride) != 0) {
            ci.cancel();
        }
    }
}
