package site.kpeclub.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeConfig;

/**
 * Smart Animations: throttles animated block/item texture atlas GPU uploads
 * (water, lava, fire, portals, prismarine, etc.) to eliminate per-tick CPU->GPU stalls
 * in survival, PvP, and far-chunk rendering.
 */
@Mixin(TextureAtlas.class)
public class TextureAtlasMixin {
    @Unique
    private int kpeclient$animTick = 0;

    @Inject(method = "cycleAnimationFrames", at = @At("HEAD"), cancellable = true)
    private void kpeclient$throttleAtlasAnimations(CallbackInfo ci) {
        KpeConfig cfg = KpeClient.config;
        if (cfg == null || !cfg.fpsBoost || !cfg.fpsBoostSmartAnim) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc != null && (mc.level == null || !mc.isWindowActive() || mc.isPaused())) {
            ci.cancel();
            return;
        }

        int tier = KpeClient.perfTier;
        int stride = tier >= 3 ? 12 : (tier == 2 ? 6 : (tier == 1 ? 3 : 2));
        if ((++kpeclient$animTick % stride) != 0) {
            ci.cancel();
        }
    }
}
