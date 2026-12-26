package site.kpeclub.client.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeConfig;

/**
 * Culls behind-camera and distant block entities (chests, signs, banners, beds, hoppers, etc.)
 * before render-state extraction, smoothly boosting FPS with zero visible loss in front of the player.
 */
@Mixin(BlockEntityRenderDispatcher.class)
public class BlockEntityCullMixin {
    @Unique private static int kpeclient$lastFrameId = -1;
    @Unique private static boolean kpeclient$hasCam = false;
    @Unique private static double kpeclient$camX = 0.0;
    @Unique private static double kpeclient$camY = 0.0;
    @Unique private static double kpeclient$camZ = 0.0;
    @Unique private static double kpeclient$lookX = 0.0;
    @Unique private static double kpeclient$lookY = 0.0;
    @Unique private static double kpeclient$lookZ = 1.0;
    @Unique private static int kpeclient$frameTier = 0;
    @Unique private static int kpeclient$renderedDistantBeCount = 0;

    @Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
    private <E extends BlockEntity> void kpeclient$cullDistantBlockEntities(
            E blockEntity,
            float partialTicks,
            ModelFeatureRenderer.CrumblingOverlay breakProgress,
            CallbackInfoReturnable<BlockEntityRenderState> cir) {
        KpeConfig cfg = KpeClient.config;
        if (cfg == null || !cfg.fpsBoost || blockEntity == null) return;
        if (blockEntity instanceof BeaconBlockEntity || KpeClient.isSmartZoomActive()) return;

        int frameId = KpeClient.renderFrameId;
        if (frameId != kpeclient$lastFrameId) {
            kpeclient$lastFrameId = frameId;
            kpeclient$renderedDistantBeCount = 0;
            kpeclient$frameTier = KpeClient.perfTier;
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.player != null) {
                Camera camera = mc.gameRenderer != null ? mc.gameRenderer.getMainCamera() : null;
                if (camera != null) {
                    Vec3 camPos = camera.position();
                    kpeclient$camX = camPos.x;
                    kpeclient$camY = camPos.y;
                    kpeclient$camZ = camPos.z;
                } else {
                    kpeclient$camX = mc.player.getX();
                    kpeclient$camY = mc.player.getEyeY();
                    kpeclient$camZ = mc.player.getZ();
                }
                double yawDeg = camera != null ? camera.yRot() : mc.player.getYRot();
                double pitchDeg = camera != null ? camera.xRot() : mc.player.getXRot();
                double yawRad = Math.toRadians(yawDeg);
                double pitchRad = Math.toRadians(pitchDeg);
                double cosPitch = Math.cos(pitchRad);
                kpeclient$lookX = -Math.sin(yawRad) * cosPitch;
                kpeclient$lookY = -Math.sin(pitchRad);
                kpeclient$lookZ = Math.cos(yawRad) * cosPitch;
                kpeclient$hasCam = true;
            } else {
                kpeclient$hasCam = false;
            }
        }
        if (!kpeclient$hasCam) return;

        BlockPos pos = blockEntity.getBlockPos();
        double dx = (pos.getX() + 0.5) - kpeclient$camX;
        double dy = (pos.getY() + 0.5) - kpeclient$camY;
        double dz = (pos.getZ() + 0.5) - kpeclient$camZ;
        double distSq = dx * dx + dy * dy + dz * dz;

        // Zero-visual-loss behind-camera culling beyond immediate 6-block bubble
        if (distSq > 36.0) {
            double dot = dx * kpeclient$lookX + dy * kpeclient$lookY + dz * kpeclient$lookZ;
            if (dot < -2.0) {
                cir.setReturnValue(null);
                return;
            }
        }

        // Always render nearby in-view block entities (<= 12 blocks)
        if (distSq <= 144.0) return;

        int tier = kpeclient$frameTier;
        double maxDy = tier >= 3 ? 14.0 : 20.0;
        if (tier >= 1 && (dy > maxDy || dy < -maxDy)) {
            cir.setReturnValue(null);
            return;
        }
        double maxDistSq = tier >= 3 ? 256.0 : (tier == 2 ? 484.0 : (tier == 1 ? 784.0 : 1296.0));
        int maxDistant = tier >= 3 ? 10 : (tier == 2 ? 20 : (tier == 1 ? 40 : 64));
        if (distSq > maxDistSq || ++kpeclient$renderedDistantBeCount > maxDistant) {
            cir.setReturnValue(null);
        }
    }
}
