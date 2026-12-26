package site.kpeclub.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import site.kpeclub.client.KpeClient;

@Mixin(ItemEntityRenderer.class)
public class ItemPhysicsMixin {
    private static final String RENDER_METHOD =
            "render(Lnet/minecraft/world/entity/item/ItemEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

    @Redirect(
        method = RENDER_METHOD,
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V", ordinal = 0)
    )
    private void kpeclient$stopBobTranslate(PoseStack poseStack, double x, double y, double z,
                                            ItemEntity entity, float yaw, float partialTicks,
                                            PoseStack unusedPose, MultiBufferSource buffer, int light) {
        if (KpeClient.config != null && KpeClient.config.itemPhysics && !KpeClient.config.items2D && entity.isOnGround()) {
            // Keep item resting flush on the block surface instead of bobbing or sliding sideways
            poseStack.translate(0.0D, 0.025D, 0.0D);
        } else {
            poseStack.translate(x, y, z);
        }
    }

    @Redirect(
        method = RENDER_METHOD,
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lcom/mojang/math/Quaternion;)V", ordinal = 0)
    )
    private void kpeclient$itemOrientation(PoseStack poseStack, Quaternion rotation,
                                           ItemEntity entity, float yaw, float partialTicks,
                                           PoseStack unusedPose, MultiBufferSource buffer, int light) {
        if (KpeClient.config != null && KpeClient.config.items2D) {
            // Classic 2D billboard item: always faces the camera with flattened Z depth
            poseStack.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            poseStack.scale(1.0F, 1.0F, 0.01F);
        } else if (KpeClient.config != null && KpeClient.config.itemPhysics && entity.isOnGround()) {
            // Rotate flat around X, then give each item a stable resting angle around Z (world Y after 90° X tilt)
            poseStack.mulPose(Vector3f.XP.rotationDegrees(90.0F));
            float restAngle = (entity.getId() * 57) % 360;
            poseStack.mulPose(Vector3f.ZP.rotationDegrees(restAngle));
        } else {
            poseStack.mulPose(rotation);
        }
    }
}
