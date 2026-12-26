package site.kpeclub.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeHudRenderer;

@Mixin(Gui.class)
public class CrosshairMixin {
    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void kpeclient$renderCustomCrosshair(PoseStack matrices, CallbackInfo ci) {
        if (KpeClient.config != null && KpeClient.config.customCrosshair) {
            KpeHudRenderer.renderCrosshair(matrices);
            ci.cancel();
        }
    }
}
