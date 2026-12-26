package site.kpeclub.client.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeConfig;

/**
 * No Weather: skips rain/snow quad overdraw during storms for higher survival & PvP FPS
 * and cleaner combat visibility.
 */
@Mixin(LevelRenderer.class)
public class WeatherCullMixin {
    @Inject(method = "renderSnowAndRain", at = @At("HEAD"), cancellable = true)
    private void kpeclient$cullWeather(LightTexture lightTexture, float partialTicks, double camX, double camY, double camZ, CallbackInfo ci) {
        KpeConfig cfg = KpeClient.config;
        if (cfg != null && cfg.fpsBoost && cfg.fpsBoostNoWeather) {
            ci.cancel();
        }
    }
}
