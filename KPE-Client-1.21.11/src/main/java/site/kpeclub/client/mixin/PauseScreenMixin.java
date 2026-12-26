package site.kpeclub.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeCapeManager;
import site.kpeclub.client.KpeCapesScreen;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeHudEditScreen;
import site.kpeclub.client.KpeSettingsScreen;
import site.kpeclub.client.KpeUiDraw;

/**
 * Gives the in-game ESC Pause Menu a modern Lunar-Client-style header badge
 * and bottom KPE quick-access bar (KPE Settings, Edit HUD, Capes).
 */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {
    @Unique
    private boolean kpe$showOverlay = false;

    protected PauseScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void kpeclient$addPauseQuickBar(CallbackInfo ci) {
        if (this.children().isEmpty()) {
            kpe$showOverlay = false;
            return;
        }
        kpe$showOverlay = true;

        int settingsW = 92;
        int hudW = 76;
        int capesW = 64;
        int gap = 6;
        int totalW = settingsW + gap + hudW + gap + capesW;
        int startX = (this.width - totalW) / 2;
        int y = this.height - 32;

        this.addRenderableWidget(Button.builder(Component.literal("KPE Settings"), b -> {
            if (this.minecraft != null) this.minecraft.setScreen(new KpeSettingsScreen(this));
        }).bounds(startX, y, settingsW, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Edit HUD"), b -> {
            if (this.minecraft != null) this.minecraft.setScreen(new KpeHudEditScreen(this));
        }).bounds(startX + settingsW + gap, y, hudW, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Capes"), b -> {
            if (this.minecraft != null) this.minecraft.setScreen(new KpeCapesScreen(this));
        }).bounds(startX + settingsW + gap + hudW + gap, y, capesW, 20).build());
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void kpeclient$renderLunarHeader(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (!kpe$showOverlay) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.font == null) return;

        String prof = KpeClient.config != null ? KpeClient.config.getActiveProfile() : "Default";
        String cape = KpeCapeManager.getActiveCapeShortName();
        String server = (mc.getCurrentServer() != null && mc.getCurrentServer().ip != null)
                ? mc.getCurrentServer().ip : "Singleplayer";

        String header = "KPE CLIENT  •  " + prof + "  •  Cape: " + cape + "  •  " + server;
        int pillW = Math.min(this.width - 20, mc.font.width(header) + 24);
        int pillH = 20;
        int pillX = (this.width - pillW) / 2;
        int pillY = 10;

        KpeUiDraw.drawSoftShadow(graphics, pillX, pillY, pillW, pillH, 8);
        KpeUiDraw.drawRoundedRect(graphics, pillX, pillY, pillW, pillH, 8, 0xCC0A0F1D);
        KpeUiDraw.drawRoundedBorder(graphics, pillX, pillY, pillW, pillH, 8, 0x6638BDF8);
        graphics.fill(pillX + 10, pillY + 1, pillX + pillW - 10, pillY + 2, 0xAA38BDF8);
        graphics.drawCenteredString(mc.font, header, this.width / 2, pillY + 6, 0xFFE2E8F0);

        graphics.drawCenteredString(mc.font, "KPE QUICK ACCESS", this.width / 2, this.height - 44, 0xFF94A3B8);
    }
}
