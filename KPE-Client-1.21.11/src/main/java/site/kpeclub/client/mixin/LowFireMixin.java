package site.kpeclub.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;

@Mixin(ScreenEffectRenderer.class)
public class LowFireMixin {
    @Unique private static boolean kpeclient$pushedFire = false;

    @Inject(method = "renderFire", at = @At("HEAD"))
    private static void kpeclient$lowerFireStart(PoseStack poseStack, MultiBufferSource bufferSource, TextureAtlasSprite sprite, CallbackInfo ci) {
        if (KpeClient.config != null && KpeClient.config.lowFire && poseStack != null) {
            poseStack.pushPose();
            poseStack.translate(0.0F, -0.26F, 0.0F);
            kpeclient$pushedFire = true;
        } else {
            kpeclient$pushedFire = false;
        }
    }

    @Inject(method = "renderFire", at = @At("RETURN"))
    private static void kpeclient$lowerFireEnd(PoseStack poseStack, MultiBufferSource bufferSource, TextureAtlasSprite sprite, CallbackInfo ci) {
        if (kpeclient$pushedFire && poseStack != null) {
            poseStack.popPose();
            kpeclient$pushedFire = false;
        }
    }
}
