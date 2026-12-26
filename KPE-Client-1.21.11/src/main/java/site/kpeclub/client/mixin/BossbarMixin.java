package site.kpeclub.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeConfig;

@Mixin(BossHealthOverlay.class)
public class BossbarMixin {
    @Unique
    private boolean kpe$translated = false;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void kpeclient$bossbarHead(GuiGraphics graphics, CallbackInfo ci) {
        kpe$translated = false;
        KpeConfig cfg = KpeClient.config;
        if (cfg == null) return;
        if (!cfg.showBossbar) {
            ci.cancel();
            return;
        }
        if (cfg.bossbarX >= 0 || cfg.bossbarY >= 0) {
            int defaultX = (graphics.guiWidth() - 182) / 2;
            int defaultY = 3;
            int targetX = cfg.bossbarX >= 0 ? cfg.bossbarX : defaultX;
            int targetY = cfg.bossbarY >= 0 ? cfg.bossbarY : defaultY;
            graphics.pose().pushMatrix();
            graphics.pose().translate((float) (targetX - defaultX), (float) (targetY - defaultY));
            kpe$translated = true;
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void kpeclient$bossbarReturn(GuiGraphics graphics, CallbackInfo ci) {
        if (kpe$translated) {
            graphics.pose().popMatrix();
            kpe$translated = false;
        }
    }
}
