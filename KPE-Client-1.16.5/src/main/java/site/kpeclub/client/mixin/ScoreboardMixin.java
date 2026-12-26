package site.kpeclub.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Gui;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeHudRenderer;

@Mixin(Gui.class)
public class ScoreboardMixin {
    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
    private void kpeclient$customScoreboard(PoseStack matrices, Objective objective, CallbackInfo ci) {
        if (KpeClient.config != null) {
            if (!KpeClient.config.showScoreboard) {
                ci.cancel();
                return;
            }
            if (KpeClient.config.customScoreboard) {
                KpeHudRenderer.renderScoreboard(matrices, objective, false);
                ci.cancel();
            }
        }
    }
}
