package site.kpeclub.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeConfig;

/**
 * Optional Sky Dome / Sun / Moon / Stars culling for maximum GPU FPS on low-end PCs.
 */
@Mixin(LevelRenderer.class)
public class SkyCullMixin {
    @Inject(method = "renderSky", at = @At("HEAD"), cancellable = true)
    private void kpeclient$cullSky(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
        KpeConfig cfg = KpeClient.config;
        if (cfg != null && cfg.fpsBoost && cfg.fpsBoostNoSky) {
            ci.cancel();
        }
    }
}
