package site.kpeclub.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;

@Mixin(ItemEntityRenderer.class)
public class UhcOverlayMixin {
    @Inject(
        method = "render(Lnet/minecraft/world/entity/item/ItemEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", ordinal = 0, shift = At.Shift.AFTER)
    )
    private void kpeclient$applyUhcScale(ItemEntity entity, float yaw, float partialTicks,
                                         PoseStack poseStack, MultiBufferSource buffer, int light, CallbackInfo ci) {
        if (KpeClient.config == null || !KpeClient.config.uhcOverlay) return;
        float scale = KpeClient.getUhcItemScale(entity.getItem());
        if (scale > 1.0F) {
            boolean flatOnGround = KpeClient.config != null && KpeClient.config.itemPhysics
                    && !KpeClient.config.items2D && entity.isOnGround();
            if (!flatOnGround) {
                poseStack.translate(0.0D, (scale - 1.0F) * 0.12D, 0.0D);
            }
            poseStack.scale(scale, scale, scale);
        }
    }
}
