package site.kpeclub.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;

@Mixin(ItemInHandRenderer.class)
public class OldAnimationsMixin {
    @Shadow private ItemStack mainHandItem;
    @Shadow private ItemStack offHandItem;
    @Shadow private float mainHandHeight;
    @Shadow private float oMainHandHeight;
    @Shadow private float offHandHeight;
    @Shadow private float oOffHandHeight;

    @Inject(method = "tick", at = @At("TAIL"))
    private void kpeclient$old17SwingHeight(CallbackInfo ci) {
        if (KpeClient.config == null || !KpeClient.config.visuals17) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        // Always sync rendered held items immediately so hotbar switches, offhand swaps,
        // and finishing food/potions never freeze on a stale ghost item
        this.mainHandItem = player.getMainHandItem();
        this.offHandItem = player.getOffhandItem();

        // Keep vanilla hand-hide behavior while rowing boats
        if (player.isHandsBusy()) return;

        // Classic 1.7 PvP visual: keep both hands raised with no 1.9+ attack-cooldown drop
        this.mainHandHeight = 1.0f;
        this.oMainHandHeight = 1.0f;
        this.offHandHeight = 1.0f;
        this.oOffHandHeight = 1.0f;
    }

    @Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
    private void kpeclient$old17NoUseReset(InteractionHand hand, CallbackInfo ci) {
        if (KpeClient.config != null && KpeClient.config.visuals17) {
            // Prevent hand from dipping downward when eating, placing, or right-clicking
            ci.cancel();
        }
    }
}
