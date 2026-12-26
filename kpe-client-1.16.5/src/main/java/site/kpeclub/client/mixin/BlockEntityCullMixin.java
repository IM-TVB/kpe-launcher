package site.kpeclub.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeConfig;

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

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private <E extends BlockEntity> void kpeclient$cullDistantBlockEntities(
            E blockEntity, float partialTicks, PoseStack poseStack, MultiBufferSource bufferSource, CallbackInfo ci) {
        KpeConfig cfg = KpeClient.config;
        if (cfg == null || !cfg.fpsBoost || blockEntity == null) return;
        if (blockEntity instanceof BeaconBlockEntity || KpeClient.isSmartZoomActive()) return;

        int frameId = KpeClient.renderFrameId;
        if (frameId != kpeclient$lastFrameId) {
            kpeclient$lastFrameId = frameId;
            kpeclient$renderedDistantBeCount = 0;
            kpeclient$frameTier = KpeClient.perfTier;
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.gameRenderer != null && mc.gameRenderer.getMainCamera() != null) {
                Camera camera = mc.gameRenderer.getMainCamera();
                Vec3 cam = camera.getPosition();
                kpeclient$camX = cam.x;
                kpeclient$camY = cam.y;
                kpeclient$camZ = cam.z;
                double yawRad = Math.toRadians(camera.getYRot());
                double pitchRad = Math.toRadians(camera.getXRot());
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
                ci.cancel();
                return;
            }
        }

        // Always render nearby in-view block entities (<= 12 blocks)
        if (distSq <= 144.0) return;

        int tier = kpeclient$frameTier;
        double maxDy = tier >= 3 ? 14.0 : 20.0;
        if (tier >= 1 && (dy > maxDy || dy < -maxDy)) {
            ci.cancel();
            return;
        }
        double maxDistSq = tier >= 3 ? 256.0 : (tier == 2 ? 484.0 : (tier == 1 ? 784.0 : 1296.0));
        int maxDistant = tier >= 3 ? 10 : (tier == 2 ? 20 : (tier == 1 ? 40 : 64));
        if (distSq > maxDistSq || ++kpeclient$renderedDistantBeCount > maxDistant) {
            ci.cancel();
        }
    }
}
