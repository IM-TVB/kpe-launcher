package site.kpeclub.client.mixin;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;

@Mixin(FogRenderer.class)
public class ClearWaterMixin {
    @Inject(method = "setupFog", at = @At("TAIL"))
    private static void kpeclient$clearWater(Camera camera, FogRenderer.FogMode fogMode,
                                             float farPlaneDistance, boolean thickFog, CallbackInfo ci) {
        if (KpeClient.config != null && (KpeClient.config.clearWater || KpeClient.config.clearLava)) {
            FluidState fluid = camera.getFluidInCamera();
            boolean clearW = KpeClient.config.clearWater && fluid.is(FluidTags.WATER);
            boolean clearL = KpeClient.config.clearLava && fluid.is(FluidTags.LAVA);
            if (clearW || clearL) {
                RenderSystem.fogMode(GlStateManager.FogMode.LINEAR);
                RenderSystem.fogStart(farPlaneDistance * 0.85F);
                RenderSystem.fogEnd(farPlaneDistance * 1.25F);
            }
        }
    }
}
