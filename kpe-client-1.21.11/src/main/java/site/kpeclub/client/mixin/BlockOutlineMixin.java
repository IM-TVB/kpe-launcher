package site.kpeclub.client.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import site.kpeclub.client.KpeClient;

@Mixin(LevelRenderer.class)
public class BlockOutlineMixin {
    @ModifyArg(
        method = "renderHitOutline",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ShapeRenderer;renderShape(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/phys/shapes/VoxelShape;DDDIF)V"
        ),
        index = 6,
        require = 0
    )
    private int kpeclient$colorBlockOutline(int originalColor) {
        if (KpeClient.config == null || !KpeClient.config.customBlockOutline) return originalColor;
        return KpeClient.getBlockOutlineArgb();
    }
}
