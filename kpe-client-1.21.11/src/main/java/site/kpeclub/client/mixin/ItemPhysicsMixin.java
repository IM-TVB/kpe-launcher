package site.kpeclub.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import org.joml.Quaternionfc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;

import java.util.Map;
import java.util.WeakHashMap;

@Mixin(ItemEntityRenderer.class)
public class ItemPhysicsMixin {
    private static final String SUBMIT_METHOD =
            "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V";

    @Unique
    private static final Map<ItemEntityRenderState, int[]> kpeclient$itemState = new WeakHashMap<>();

    @Inject(
        method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V",
        at = @At("TAIL")
    )
    private void kpeclient$captureItemPhysics(ItemEntity entity, ItemEntityRenderState state, float partialTick, CallbackInfo ci) {
        if (KpeClient.config == null || (!KpeClient.config.itemPhysics && !KpeClient.config.items2D)) {
            kpeclient$itemState.remove(state);
            return;
        }
        int onGround = entity.onGround() ? 1 : 0;
        int restAngle = (entity.getId() * 57) % 360;
        kpeclient$itemState.put(state, new int[] { onGround, restAngle });
    }

    @Redirect(
        method = SUBMIT_METHOD,
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal = 0),
        require = 0
    )
    private void kpeclient$stopBobTranslate(PoseStack poseStack, float x, float y, float z,
                                            ItemEntityRenderState state, PoseStack unusedPose,
                                            SubmitNodeCollector collector, CameraRenderState camera) {
        int[] meta = kpeclient$itemState.get(state);
        boolean onGround = meta != null && meta[0] == 1;
        if (KpeClient.config != null && KpeClient.config.itemPhysics && !KpeClient.config.items2D && onGround) {
            poseStack.translate(0.0F, 0.025F, 0.0F);
        } else {
            poseStack.translate(x, y, z);
        }
    }

    @Redirect(
        method = SUBMIT_METHOD,
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionfc;)V", ordinal = 0),
        require = 0
    )
    private void kpeclient$itemOrientation(PoseStack poseStack, Quaternionfc rotation,
                                           ItemEntityRenderState state, PoseStack unusedPose,
                                           SubmitNodeCollector collector, CameraRenderState camera) {
        int[] meta = kpeclient$itemState.get(state);
        boolean onGround = meta != null && meta[0] == 1;
        int restAngle = meta != null ? meta[1] : 0;
        if (KpeClient.config != null && KpeClient.config.items2D && camera != null) {
            poseStack.mulPose(camera.orientation);
            poseStack.scale(1.0F, 1.0F, 0.01F);
        } else if (KpeClient.config != null && KpeClient.config.itemPhysics && onGround) {
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees((float) restAngle));
        } else {
            poseStack.mulPose(rotation);
        }
    }
}
