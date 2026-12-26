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
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeConfig;

/**
 * Throttles client-side entity ticking for distant non-player entities to cut main-thread CPU
 * load on older dual-core CPUs (e.g. Core 2 Duo) in survival, SMP, and far-chunk worlds.
 */
@Mixin(ClientLevel.class)
public class EntityTickCullMixin {
    @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
    private void kpeclient$throttleDistantEntityTick(Entity entity, CallbackInfo ci) {
        KpeConfig cfg = KpeClient.config;
        if (cfg == null || !cfg.fpsBoost || !cfg.fpsBoostEntityTickCull || entity == null) return;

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

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || entity == mc.player) return;

        double dx = entity.getX() - mc.player.getX();
        double dy = entity.getY() - mc.player.getY();
        double dz = entity.getZ() - mc.player.getZ();
        double distSq = dx * dx + dy * dy + dz * dz;

        // Zoomed-in players are looking right at distant mobs: tick them normally.
        if (KpeClient.isSmartZoomActive()) return;

        int tier = KpeClient.perfTier;
        double safeDistSq = tier >= 3 ? 144.0 : (tier == 2 ? 256.0 : (tier == 1 ? 400.0 : 625.0));
        if (distSq <= safeDistSq) return;

        int stride = tier >= 3 ? 8 : (tier == 2 ? 4 : (tier == 1 ? 3 : 2));
        if (((KpeClient.clientTickId + entity.getId()) % stride) != 0) {
            ci.cancel();
        }
    }
}
