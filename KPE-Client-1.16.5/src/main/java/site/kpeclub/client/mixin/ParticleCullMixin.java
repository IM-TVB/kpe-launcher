package site.kpeclub.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeConfig;

@Mixin(ParticleEngine.class)
public class ParticleCullMixin {
    @Unique private static int kpeclient$lastTickId = -1;
    @Unique private static boolean kpeclient$hasPlayer = false;
    @Unique private static double kpeclient$px = 0.0;
    @Unique private static double kpeclient$py = 0.0;
    @Unique private static double kpeclient$pz = 0.0;
    @Unique private static int kpeclient$tickTier = 0;
    @Unique private static int kpeclient$boomParticlesInTick = 0;
    @Unique private static int kpeclient$totalParticlesInTick = 0;

    @Inject(method = "makeParticle", at = @At("HEAD"), cancellable = true)
    private <T extends ParticleOptions> void kpeclient$cullDistantParticles(
            T particleData, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed,
            CallbackInfoReturnable<Particle> cir) {
        KpeConfig cfg = KpeClient.config;
        if (cfg == null || !cfg.fpsBoost) return;

        int tickId = KpeClient.clientTickId;
        if (tickId != kpeclient$lastTickId) {
            kpeclient$lastTickId = tickId;
            kpeclient$boomParticlesInTick = 0;
            kpeclient$totalParticlesInTick = 0;
            kpeclient$tickTier = KpeClient.perfTier;
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.player != null) {
                kpeclient$hasPlayer = true;
                kpeclient$px = mc.player.getX();
                kpeclient$py = mc.player.getY();
                kpeclient$pz = mc.player.getZ();
            } else {
                kpeclient$hasPlayer = false;
            }
        }
        if (!kpeclient$hasPlayer) return;

        double dx = x - kpeclient$px;
        double dy = y - kpeclient$py;
        double dz = z - kpeclient$pz;
        double distSq = dx * dx + dy * dy + dz * dz;

        if (cfg.fpsBoostNoEffects && particleData != null) {
            Object ptype = particleData.getType();
            if (ptype == ParticleTypes.RAIN
                    || ptype == ParticleTypes.DRIPPING_WATER
                    || ptype == ParticleTypes.FALLING_WATER
                    || ptype == ParticleTypes.DRIPPING_LAVA
                    || ptype == ParticleTypes.FALLING_LAVA
                    || ptype == ParticleTypes.BUBBLE
                    || ptype == ParticleTypes.UNDERWATER
                    || ptype == ParticleTypes.PORTAL
                    || ptype == ParticleTypes.ASH
                    || ptype == ParticleTypes.AMBIENT_ENTITY_EFFECT
                    || ptype == ParticleTypes.MYCELIUM
                    || ptype == ParticleTypes.CAMPFIRE_COSY_SMOKE
                    || ptype == ParticleTypes.CAMPFIRE_SIGNAL_SMOKE) {
                if (distSq > 36.0 || kpeclient$tickTier >= 1) {
                    cir.setReturnValue(null);
                    return;
                }
            }
        }
        int tier = kpeclient$tickTier;

        // TNT Boom & heavy smoke particle throttling (active even when Particle Multiplier is on)
        if (particleData == ParticleTypes.EXPLOSION_EMITTER
                || particleData == ParticleTypes.EXPLOSION
                || particleData == ParticleTypes.POOF
                || particleData == ParticleTypes.SMOKE
                || particleData == ParticleTypes.LARGE_SMOKE
                || particleData == ParticleTypes.CAMPFIRE_COSY_SMOKE
                || particleData == ParticleTypes.CAMPFIRE_SIGNAL_SMOKE) {
            int maxBoom = tier >= 3 ? 1 : (tier == 2 ? 2 : (tier == 1 ? 4 : 6));
            int maxFarBoom = tier == 2 ? 1 : 2;
            kpeclient$boomParticlesInTick++;
            if (kpeclient$boomParticlesInTick > maxBoom || (kpeclient$boomParticlesInTick > maxFarBoom && distSq > 256.0)) {
                cir.setReturnValue(null);
                return;
            }
        }

        if (cfg.particleMultiplier) return;

        // Ambient weather / nether / underwater particles culled aggressively under load
        if (tier >= 1 && distSq > 144.0
                && (particleData == ParticleTypes.RAIN
                || particleData == ParticleTypes.DRIPPING_WATER
                || particleData == ParticleTypes.UNDERWATER
                || particleData == ParticleTypes.ASH
                || particleData == ParticleTypes.WHITE_ASH
                || particleData == ParticleTypes.WARPED_SPORE
                || particleData == ParticleTypes.CRIMSON_SPORE
                || particleData == ParticleTypes.MYCELIUM)) {
            cir.setReturnValue(null);
            return;
        }

        // Smooth per-tick non-combat particle budget beyond 6 blocks (always preserves PvP/combat feedback)
        Object ctype = particleData != null ? particleData.getType() : null;
        boolean isCombat = ctype == ParticleTypes.CRIT
                || ctype == ParticleTypes.ENCHANTED_HIT
                || ctype == ParticleTypes.SWEEP_ATTACK
                || ctype == ParticleTypes.TOTEM_OF_UNDYING
                || ctype == ParticleTypes.DAMAGE_INDICATOR
                || ctype == ParticleTypes.HEART;
        // Skip distant particles (24b -> 18b -> 14b)
        double maxDistSq = tier >= 3 ? 100.0 : (tier == 2 ? 196.0 : (tier == 1 ? 324.0 : 576.0));
        if (!isCombat && distSq > maxDistSq) {
            cir.setReturnValue(null);
            return;
        }

        int maxBurst = tier >= 3 ? 5 : (tier == 2 ? 10 : (tier == 1 ? 16 : 28));
        if (!isCombat && ++kpeclient$totalParticlesInTick > maxBurst && distSq > 36.0) {
            cir.setReturnValue(null);
        }
    }
}
