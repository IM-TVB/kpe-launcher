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
import site.kpeclub.client.KpeModernCompat;

@Mixin(EntityRenderer.class)
public class NameTagCullMixin<T extends Entity> {
    @Unique private static int kpeclient$lastFrameId = -1;
    @Unique private static int kpeclient$farTagsInFrame = 0;
    @Unique private static boolean kpeclient$active = false;
    @Unique private static boolean kpeclient$smartZoom = false;
    @Unique private static Entity kpeclient$localPlayer = null;
    @Unique private static Entity kpeclient$crosshairEntity = null;
    @Unique private static double kpeclient$px = 0.0;
    @Unique private static double kpeclient$py = 0.0;
    @Unique private static double kpeclient$pz = 0.0;
    @Unique private static int kpeclient$frameTier = 0;

    @Inject(method = "renderNameTag", at = @At("HEAD"), cancellable = true)
    private void kpeclient$cullDistantNameTags(
            T entity, Component displayName, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        int frameId = KpeClient.renderFrameId;
        if (frameId != kpeclient$lastFrameId) {
            kpeclient$lastFrameId = frameId;
            kpeclient$farTagsInFrame = 0;
            KpeConfig cfg = KpeClient.config;
            kpeclient$active = cfg != null && cfg.fpsBoost;
            kpeclient$smartZoom = KpeClient.isSmartZoomActive();
            kpeclient$frameTier = KpeClient.perfTier;
            Minecraft mc = kpeclient$active ? Minecraft.getInstance() : null;
            kpeclient$localPlayer = mc != null ? mc.player : null;
            kpeclient$crosshairEntity = mc != null ? mc.crosshairPickEntity : null;
            if (kpeclient$localPlayer != null) {
                kpeclient$px = kpeclient$localPlayer.getX();
                kpeclient$py = kpeclient$localPlayer.getY();
                kpeclient$pz = kpeclient$localPlayer.getZ();
            }
        }
        if (!kpeclient$active || kpeclient$smartZoom || entity == null
                || entity == kpeclient$localPlayer || entity == kpeclient$crosshairEntity
                || kpeclient$localPlayer == null) return;

        // Modern holograms (TextDisplay translated to named ArmorStand by ViaVersion) must stay
        // visible at any distance, just like in 1.21.11, regardless of the FPS culling tier.
        if (KpeModernCompat.isHologram(entity)) return;

        double dx = entity.getX() - kpeclient$px;
        double dy = entity.getY() - kpeclient$py;
        double dz = entity.getZ() - kpeclient$pz;
        double distSq = dx * dx + dy * dy + dz * dz;

        int tier = kpeclient$frameTier;
        double safeSq = tier >= 3 ? 100.0 : (tier == 2 ? 196.0 : (tier == 1 ? 400.0 : 784.0)); // 10b / 14b / 20b / 28b
        if (distSq <= safeSq) return;

        double maxSq = tier >= 3 ? 324.0 : (tier == 2 ? 676.0 : (tier == 1 ? 1296.0 : 2304.0)); // 18b / 26b / 36b / 48b
        int maxFarTags = tier >= 3 ? 3 : (tier == 2 ? 6 : (tier == 1 ? 10 : 16));
        if (distSq > maxSq || ++kpeclient$farTagsInFrame > maxFarTags) {
            ci.cancel();
        }
    }
}
