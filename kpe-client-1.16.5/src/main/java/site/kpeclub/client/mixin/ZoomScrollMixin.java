package site.kpeclub.client.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;

@Mixin(MouseHandler.class)
public class ZoomScrollMixin {
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void kpeclient$scrollZoom(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (KpeClient.onZoomScroll(vertical)) {
            ci.cancel();
        }
    }
}
