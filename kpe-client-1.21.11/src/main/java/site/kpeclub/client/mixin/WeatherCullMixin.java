package site.kpeclub.client.mixin;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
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
@Mixin(WeatherEffectRenderer.class)
public class WeatherCullMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void kpeclient$cullWeather(MultiBufferSource bufferSource, Vec3 cameraPosition, WeatherRenderState renderState, CallbackInfo ci) {
        KpeConfig cfg = KpeClient.config;
        if (cfg != null && cfg.fpsBoost && cfg.fpsBoostNoWeather) {
            ci.cancel();
        }
    }
}
