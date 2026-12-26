package site.kpeclub.client.mixin;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import site.kpeclub.client.KpeCapeManager;

@Mixin(AbstractClientPlayer.class)
public class CapeMixin {
    @Unique private PlayerSkin kpeclient$lastOrigSkin;
    @Unique private ClientAsset.Texture kpeclient$lastCapeAsset;
    @Unique private PlayerSkin kpeclient$cachedSkin;

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void kpeclient$overrideCapeSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        ClientAsset.Texture cape = KpeCapeManager.getCapeAsset((AbstractClientPlayer) (Object) this);
        if (cape == null) return;
        PlayerSkin orig = cir.getReturnValue();
        if (orig == null) return;
        if (orig == kpeclient$lastOrigSkin && cape == kpeclient$lastCapeAsset && kpeclient$cachedSkin != null) {
            cir.setReturnValue(kpeclient$cachedSkin);
            return;
        }
        PlayerSkin wrapped = new PlayerSkin(orig.body(), cape, cape, orig.model(), orig.secure());
        kpeclient$lastOrigSkin = orig;
        kpeclient$lastCapeAsset = cape;
        kpeclient$cachedSkin = wrapped;
        cir.setReturnValue(wrapped);
    }
}
