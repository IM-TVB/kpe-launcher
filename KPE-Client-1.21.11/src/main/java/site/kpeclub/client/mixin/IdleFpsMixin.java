package site.kpeclub.client.mixin;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import site.kpeclub.client.KpeClient;

/**
 * Applies the KPE Client idle FPS cap at the real frame limiter (FramerateLimitTracker)
 * instead of rewriting the player's maxFps option. When the window loses focus the game is
 * clamped to the configured idle FPS so it stops hogging the CPU/GPU from other apps.
 * The player's own maxFps is never modified and takes effect again as soon as the window is focused.
 */
@Mixin(FramerateLimitTracker.class)
public class IdleFpsMixin {

    @Inject(method = "getFramerateLimit()I", at = @At("RETURN"), cancellable = true)
    private void kpeclient$clampIdleFps(CallbackInfoReturnable<Integer> cir) {
        int limit = cir.getReturnValue();
        int capped = KpeClient.clampFpsLimit(limit);
        if (capped != limit) {
            cir.setReturnValue(capped);
        }
    }
}
