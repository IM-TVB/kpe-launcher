package site.kpeclub.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;

import java.util.Map;
import java.util.WeakHashMap;

@Mixin(ItemEntityRenderer.class)
public class UhcOverlayMixin {
    @Unique
    private static final Map<ItemEntityRenderState, Float> kpeclient$uhcScales = new WeakHashMap<>();

    @Inject(
        method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V",
        at = @At("TAIL")
    )
    private void kpeclient$captureUhcScale(ItemEntity entity, ItemEntityRenderState state, float partialTick, CallbackInfo ci) {
        if (KpeClient.config == null || !KpeClient.config.uhcOverlay) return;
        float scale = KpeClient.getUhcItemScale(entity.getItem());
        if (scale > 1.0F) {
            kpeclient$uhcScales.put(state, scale);
        } else {
            kpeclient$uhcScales.remove(state);
        }
    }

    @Inject(
        method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", ordinal = 0, shift = At.Shift.AFTER)
    )
    private void kpeclient$applyUhcScale(ItemEntityRenderState state, PoseStack poseStack,
                                         SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        if (KpeClient.config == null || !KpeClient.config.uhcOverlay || kpeclient$uhcScales.isEmpty()) return;
        Float scale = kpeclient$uhcScales.get(state);
        if (scale != null && scale > 1.0F) {
            poseStack.translate(0.0F, (scale - 1.0F) * 0.12F, 0.0F);
            poseStack.scale(scale, scale, scale);
        }
    }
}
