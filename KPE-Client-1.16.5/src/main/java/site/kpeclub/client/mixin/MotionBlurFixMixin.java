package site.kpeclub.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;

/**
 * Restores OpenGL blend/alpha-test/texture state before HUD & hotbar rendering on 1.16.5.
 * Vanilla PostChain (phosphor motion blur) disables GL_BLEND and GL_ALPHA_TEST after processing,
 * which otherwise causes the hotbar to render as a solid opaque gray bar when Fast graphics
 * skips vignette rendering.
 */
@Mixin(Gui.class)
public class MotionBlurFixMixin {
    @Unique
    private static void kpe$restoreHudState() {
        if (KpeClient.config != null && KpeClient.config.motionBlur) {
            RenderSystem.activeTexture(33984); // GL13.GL_TEXTURE0
            RenderSystem.enableTexture();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableAlphaTest();
            RenderSystem.defaultAlphaFunc();
            RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void kpe$restoreBeforeGui(CallbackInfo ci) {
        kpe$restoreHudState();
    }

    @Inject(method = "renderHotbar", at = @At("HEAD"), require = 0)
    private void kpe$restoreBeforeHotbar(CallbackInfo ci) {
        kpe$restoreHudState();
    }
}
