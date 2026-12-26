package site.kpeclub.client.mixin;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeConfig;

/**
 * Skips the full-screen vignette overdraw pass every frame when No Vanilla FX is enabled.
 */
@Mixin(Gui.class)
public class NoEffectsMixin {
    @Inject(method = "renderVignette", at = @At("HEAD"), cancellable = true)
    private void kpeclient$skipVignette(GuiGraphics guiGraphics, Entity entity, CallbackInfo ci) {
        KpeConfig cfg = KpeClient.config;
        if (cfg != null && cfg.fpsBoost && cfg.fpsBoostNoEffects) {
            ci.cancel();
        }
    }
}
