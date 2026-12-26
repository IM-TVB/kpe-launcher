package site.kpeclub.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeConfig;

@Mixin(EntityRenderer.class)
public class NameTagCullMixin<T extends Entity> {
    @Unique private static int kpeclient$lastFrameId = -1;
    @Unique private static int kpeclient$farTagsInFrame = 0;

    @Inject(method = "renderNameTag", at = @At("HEAD"), cancellable = true)
    private void kpeclient$cullDistantNameTags(
            T entity, Component displayName, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        KpeConfig cfg = KpeClient.config;
        if (cfg == null || !cfg.fpsBoost || entity == null || KpeClient.isSmartZoomActive()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) return;
        if (entity == mc.player || entity == mc.crosshairPickEntity) return;

        int frameId = KpeClient.renderFrameId;
        if (frameId != kpeclient$lastFrameId) {
            kpeclient$lastFrameId = frameId;
            kpeclient$farTagsInFrame = 0;
        }

        double distSq = entity.distanceToSqr(mc.player);
        int tier = KpeClient.perfTier;
        double safeSq = tier >= 3 ? 100.0 : (tier == 2 ? 196.0 : (tier == 1 ? 400.0 : 784.0)); // 10b / 14b / 20b / 28b
        if (distSq <= safeSq) return;

        double maxSq = tier >= 3 ? 324.0 : (tier == 2 ? 676.0 : (tier == 1 ? 1296.0 : 2304.0)); // 18b / 26b / 36b / 48b
        int maxFarTags = tier >= 3 ? 3 : (tier == 2 ? 6 : (tier == 1 ? 10 : 16));
        if (distSq > maxSq || ++kpeclient$farTagsInFrame > maxFarTags) {
            ci.cancel();
        }
    }
}
