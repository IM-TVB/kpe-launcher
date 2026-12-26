package site.kpeclub.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;

import java.util.Queue;
import java.util.concurrent.ThreadLocalRandom;

@Mixin(MultiPlayerGameMode.class)
public class ParticleMultiplierMixin {
    @Inject(method = "attack", at = @At("HEAD"))
    private void kpeclient$onAttack(Player player, Entity target, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (KpeClient.config == null || player == null || player != client.player) return;
        if (player.isSpectator() || !(target instanceof LivingEntity) || target == player) return;
        if (!target.isAlive() || !target.isAttackable()) return;

        LivingEntity living = (LivingEntity) target;
        // Skip rapid click-spam right after a hit while still allowing Combo PvP servers
        if (living.hurtTime > 7) return;

        // Update combo counter on valid hit
        KpeClient.registerHit(player, living);

        if (!KpeClient.config.particleMultiplier || client.particleEngine == null) return;

        int count = Math.max(1, Math.min(6, KpeClient.config.particleMultiplierCount));

        // Match vanilla critical-hit rules (cooldown > 90%, falling, not sprinting/blind/riding/in water/climbing)
        boolean fullCharge = player.getAttackStrengthScale(0.5F) > 0.9F;
        boolean isCrit = fullCharge
                && player.fallDistance > 0.0F
                && !player.isOnGround()
                && !player.onClimbable()
                && !player.isInWater()
                && !player.hasEffect(MobEffects.BLINDNESS)
                && !player.isPassenger()
                && !player.isSprinting();

        boolean showSharp = KpeClient.config.particleAlwaysSharp || player.getMainHandItem().isEnchanted();
        if (!isCrit && !showSharp) return;

        // Spawn directly via ParticleEngineAccessor so Sodium Extra, other particle-culling mods,
        // and vanilla Minimal particle settings cannot cancel KPE Client's PvP hit particles.
        if (isCrit) {
            kpeclient$spawnForcedBurst(client.particleEngine, target, ParticleTypes.CRIT, count);
        }
        if (showSharp) {
            kpeclient$spawnForcedBurst(client.particleEngine, target, ParticleTypes.ENCHANTED_HIT, count);
        }
    }

    private static void kpeclient$spawnForcedBurst(ParticleEngine engine, Entity target, ParticleOptions type, int multiplier) {
        try {
            ParticleEngineAccessor accessor = (ParticleEngineAccessor) engine;
            Queue<Particle> queue = accessor.kpeclient$getParticlesToAdd();
            if (queue == null) return;
            ThreadLocalRandom rand = ThreadLocalRandom.current();
            double halfW = Math.max(0.35, target.getBbWidth() * 0.5);
            double halfH = Math.max(0.5, target.getBbHeight() * 0.5);
            double cx = target.getX();
            double cy = target.getY() + halfH;
            double cz = target.getZ();
            int total = multiplier * 10;
            for (int i = 0; i < total; i++) {
                double rx = rand.nextDouble() * 2.0 - 1.0;
                double ry = rand.nextDouble() * 2.0 - 1.0;
                double rz = rand.nextDouble() * 2.0 - 1.0;
                double lenSq = rx * rx + ry * ry + rz * rz;
                if (lenSq > 1.0) {
                    double inv = 1.0 / Math.sqrt(lenSq);
                    rx *= inv;
                    ry *= inv;
                    rz *= inv;
                }
                double px = cx + rx * halfW;
                double py = cy + ry * halfH;
                double pz = cz + rz * halfW;
                Particle p = accessor.kpeclient$makeParticle(type, px, py, pz, rx, ry + 0.2, rz);
                if (p != null) {
                    queue.add(p);
                }
            }
        } catch (Throwable ignored) {
            for (int i = 0; i < multiplier; i++) {
                engine.createTrackingEmitter(target, type);
            }
        }
    }
}
