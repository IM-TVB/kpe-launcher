package site.kpeclub.client.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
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
@Mixin(AtmosphericFogEnvironment.class)
public class FarFogMixin {
    @Inject(method = "setupFog", at = @At("TAIL"))
    private void kpeclient$applyCloserFog(FogData fogData, Camera camera, ClientLevel level,
                                          float renderDistance, DeltaTracker deltaTracker, CallbackInfo ci) {
        KpeConfig cfg = KpeClient.config;
        if (cfg == null || !cfg.fpsBoost || !cfg.fpsBoostCloserFog || fogData == null) return;
        if (KpeClient.isSmartZoomActive()) return;

        float startMult = KpeClient.perfTier >= 3 ? 0.25F : 0.35F;
        float endMult = KpeClient.perfTier >= 3 ? 0.55F : 0.65F;
        float targetStart = Math.max(16.0F, renderDistance * startMult);
        float targetEnd = Math.max(32.0F, renderDistance * endMult);

        fogData.environmentalStart = Math.min(fogData.environmentalStart, targetStart);
        fogData.environmentalEnd = Math.min(fogData.environmentalEnd, targetEnd);
        fogData.renderDistanceStart = Math.min(fogData.renderDistanceStart, targetStart);
        fogData.renderDistanceEnd = Math.min(fogData.renderDistanceEnd, targetEnd);
    }
}
