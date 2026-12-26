package site.kpeclub.client.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.WaterFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;

@Mixin(WaterFogEnvironment.class)
public class ClearWaterMixin {
    @Inject(method = "setupFog", at = @At("TAIL"))
    private void kpeclient$clearWater(FogData fogData, Camera camera, ClientLevel level,
                                      float renderDistance, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (KpeClient.config != null && KpeClient.config.clearWater) {
            fogData.environmentalStart = renderDistance * 0.85F;
            fogData.environmentalEnd = renderDistance * 1.25F;
            fogData.renderDistanceStart = renderDistance * 0.85F;
            fogData.renderDistanceEnd = renderDistance * 1.25F;
        }
    }
}
