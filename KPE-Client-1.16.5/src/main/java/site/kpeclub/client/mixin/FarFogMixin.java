package site.kpeclub.client.mixin;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeConfig;

/**
 * Closer Fog (Fog Occlusion Booster): pulls distant terrain fog closer (~65% of render distance,
 * or ~55% in Tier 3 lag) so Sodium's Fog Occlusion skips rendering distant chunks hidden in mist,
 * while Smart Zoom temporarily restores full 100% view distance when zooming.
 */
@Mixin(FogRenderer.class)
public class FarFogMixin {
    @Inject(method = "setupFog", at = @At("TAIL"))
    private static void kpeclient$applyCloserFog(Camera camera, FogRenderer.FogMode fogMode,
                                                 float farPlaneDistance, boolean thickFog, CallbackInfo ci) {
        KpeConfig cfg = KpeClient.config;
        if (cfg == null || !cfg.fpsBoost || !cfg.fpsBoostCloserFog) return;
        if (fogMode != FogRenderer.FogMode.FOG_TERRAIN || KpeClient.isSmartZoomActive()) return;
        if (camera == null || !camera.getFluidInCamera().isEmpty()) return;

        float startMult = KpeClient.perfTier >= 3 ? 0.25F : 0.35F;
        float endMult = KpeClient.perfTier >= 3 ? 0.55F : 0.65F;
        RenderSystem.fogMode(GlStateManager.FogMode.LINEAR);
        RenderSystem.fogStart(Math.max(16.0F, farPlaneDistance * startMult));
        RenderSystem.fogEnd(Math.max(32.0F, farPlaneDistance * endMult));
    }
}
