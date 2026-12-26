package site.kpeclub.client.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import site.kpeclub.client.KpeClient;

@Mixin(LevelRenderer.class)
public class BlockOutlineMixin {
    @ModifyArgs(
        method = "renderHitOutline",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;renderShape(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/phys/shapes/VoxelShape;DDDFFFF)V"
        )
    )
    private void kpeclient$colorBlockOutline(Args args) {
        if (KpeClient.config == null || !KpeClient.config.customBlockOutline) return;
        int col = KpeClient.getBlockOutlineArgb();
        float a = ((col >>> 24) & 0xFF) / 255.0f;
        float r = ((col >> 16) & 0xFF) / 255.0f;
        float g = ((col >> 8) & 0xFF) / 255.0f;
        float b = (col & 0xFF) / 255.0f;
        args.set(6, r);
        args.set(7, g);
        args.set(8, b);
        args.set(9, a);
    }
}
