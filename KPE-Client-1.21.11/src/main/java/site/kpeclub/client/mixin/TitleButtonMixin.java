package site.kpeclub.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeUiDraw;

import java.util.Locale;

/**
 * Gives Main Menu (Lobby) and ESC Pause Menu buttons a modern Lunar-Client-style frosted glass look.
 */
@Mixin(AbstractButton.class)
public abstract class TitleButtonMixin extends AbstractWidget {
    protected TitleButtonMixin(int x, int y, int width, int height, Component message) {
        super(x, y, width, height, message);
    }

    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void kpeclient$lunarLobbyButton(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || !(mc.screen instanceof TitleScreen || mc.screen instanceof PauseScreen)) return;
        String label = this.getMessage() != null ? this.getMessage().getString() : "";
        if (this.getWidth() <= 24 || label == null || label.trim().isEmpty()) return; // Keep icon-only buttons intact

        boolean hov = this.active && this.isHoveredOrFocused();
        String lower = label.toLowerCase(Locale.ROOT);
        boolean isPrimary = (mc.screen instanceof PauseScreen) && (lower.contains("back to game") || lower.contains("return to game"));
        boolean isDanger = lower.contains("disconnect") || lower.contains("quit");
        boolean isKpe = lower.startsWith("kpe") || lower.equals("edit hud") || lower.equals("capes") || lower.startsWith("profile:");

        int x = this.getX();
        int y = this.getY();
        int w = this.getWidth();
        int h = this.getHeight();
        int bg;
        int border;
        int textCol = !this.active ? 0xFF64748B : (hov ? 0xFFFFFFFF : 0xFFE2E8F0);
        if (!this.active) {
            bg = 0x660B1220;
            border = 0x26FFFFFF;
        } else if (isPrimary) {
            bg = hov ? 0xEE3B82F6 : 0xCC2563EB;
            border = hov ? 0xCCFFFFFF : 0x8893C5FD;
            textCol = 0xFFFFFFFF;
        } else if (isDanger) {
            bg = hov ? 0xCC991B1B : 0xB80B1220;
            border = hov ? 0xFFEF4444 : 0x44FFFFFF;
        } else if (isKpe) {
            bg = hov ? 0xE0164E63 : 0xC40F2942;
            border = hov ? 0xFF38BDF8 : 0x7738BDF8;
        } else {
            bg = hov ? 0xDC16233B : 0xB80B1220;
            border = hov ? 0xFF38BDF8 : 0x44FFFFFF;
        }

        KpeUiDraw.drawSoftShadow(g, x, y, w, h, 6);
        KpeUiDraw.drawRoundedRect(g, x, y, w, h, 6, bg);
        KpeUiDraw.drawRoundedBorder(g, x, y, w, h, 6, border);
        if (this.active) {
            g.fill(x + 5, y + 1, x + w - 5, y + 2, hov ? 0x40FFFFFF : 0x20FFFFFF);
        }
        g.drawCenteredString(mc.font, this.getMessage(), x + w / 2, y + (h - 8) / 2, textCol);
        ci.cancel();
    }
}
