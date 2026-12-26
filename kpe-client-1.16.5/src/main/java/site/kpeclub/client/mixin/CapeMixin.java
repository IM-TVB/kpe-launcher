package site.kpeclub.client.mixin;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import site.kpeclub.client.KpeCapeManager;

@Mixin(AbstractClientPlayer.class)
public class CapeMixin {
    @Inject(method = "isCapeLoaded", at = @At("HEAD"), cancellable = true)
    private void kpeclient$hasCustomCape(CallbackInfoReturnable<Boolean> cir) {
        if (KpeCapeManager.getCapeTexture((AbstractClientPlayer) (Object) this) != null) {
            cir.setReturnValue(Boolean.TRUE);
        }
    }

    @Inject(method = "getCloakTextureLocation", at = @At("HEAD"), cancellable = true)
    private void kpeclient$customCloakTexture(CallbackInfoReturnable<ResourceLocation> cir) {
        ResourceLocation tex = KpeCapeManager.getCapeTexture((AbstractClientPlayer) (Object) this);
        if (tex != null) {
            cir.setReturnValue(tex);
        }
    }

    @Inject(method = "getElytraTextureLocation", at = @At("HEAD"), cancellable = true)
    private void kpeclient$customElytraTexture(CallbackInfoReturnable<ResourceLocation> cir) {
        ResourceLocation tex = KpeCapeManager.getCapeTexture((AbstractClientPlayer) (Object) this);
        if (tex != null) {
            cir.setReturnValue(tex);
        }
    }
}
