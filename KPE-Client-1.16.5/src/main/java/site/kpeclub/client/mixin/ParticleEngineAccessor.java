package site.kpeclub.client.mixin;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.Queue;

@Mixin(ParticleEngine.class)
public interface ParticleEngineAccessor {
    @Invoker("makeParticle")
    <T extends ParticleOptions> Particle kpeclient$makeParticle(
            T particleData, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed);

    @Accessor("particlesToAdd")
    Queue<Particle> kpeclient$getParticlesToAdd();
}
