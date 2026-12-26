package site.kpeclub.client.mixin;

import net.minecraft.client.renderer.SkyRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeConfig;

/**
 * Optional Sky Dome culling for maximum GPU FPS on low-end PCs.
 */
@Mixin(SkyRenderer.class)
public class SkyCullMixin {
    @Inject(method = "renderSkyDisc", at = @At("HEAD"), cancellable = true)
    private void kpeclient$cullSkyDisc(int color, CallbackInfo ci) {
        KpeConfig cfg = KpeClient.config;
        if (cfg != null && cfg.fpsBoost && cfg.fpsBoostNoSky) {
            ci.cancel();
        }
    }
}
