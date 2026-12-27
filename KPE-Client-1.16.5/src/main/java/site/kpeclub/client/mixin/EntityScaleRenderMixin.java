package site.kpeclub.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeModernCompat;

/**
 * Applies the modern minecraft:scale attribute at render time. The injection brackets
 * EntityRenderer.render() after the dispatcher has translated to the entity's world position,
 * so the entity's model, name tag (hologram text), and passenger offsets all scale uniformly
 * without shifting the entity's position.
 */
@Mixin(EntityRenderDispatcher.class)
public class EntityScaleRenderMixin {
    private static final String RENDER_CALL =
            "Lnet/minecraft/client/renderer/entity/EntityRenderer;render("
            + "Lnet/minecraft/world/entity/Entity;FF"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

    @Inject(method = "render", at = @At(value = "INVOKE", target = RENDER_CALL, shift = At.Shift.BEFORE))
    private <E extends Entity> void kpeclient$pushEntityScale(
            E entity, double x, double y, double z, float yaw, float partialTicks,
            PoseStack matrices, MultiBufferSource buffer, int light, CallbackInfo ci) {
        float scale = KpeModernCompat.getScale(entity);
        if (scale != 1.0f && Float.isFinite(scale)) {
            matrices.pushPose();
            matrices.scale(scale, scale, scale);
        }
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = RENDER_CALL, shift = At.Shift.AFTER))
    private <E extends Entity> void kpeclient$popEntityScale(
            E entity, double x, double y, double z, float yaw, float partialTicks,
            PoseStack matrices, MultiBufferSource buffer, int light, CallbackInfo ci) {
        float scale = KpeModernCompat.getScale(entity);
        if (scale != 1.0f && Float.isFinite(scale)) {
            matrices.popPose();
        }
    }
}
