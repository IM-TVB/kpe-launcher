package site.kpeclub.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Modern frosted-glass Cape gallery matching KPE Launcher's visual style:
 * live animated & static cape texture previews inside dark inset frames, pill badges,
 * and buttonless click-to-toggle cards.
 */
public class KpeCapesScreen extends Screen {
    private static final int BACKDROP = 0x7204070D;
    private static final int PANEL_BG = 0xCC0A0F1D;
    private static final int HEADER_BG = 0x990D1426;
    private static final int BORDER = 0x55FFFFFF;
    private static final int ACCENT = 0xFF38BDF8;
    private static final int CARD_BG = 0xB80F172A;
    private static final int CARD_HOVER = 0xDC1E293B;
    private static final int CARD_EQ_BG = 0xB80E3A4D;
    private static final int CARD_EQ_HOVER = 0xCC3B1622;
    private static final int PREVIEW_BG = 0xCC020617;

    private final Screen parent;
    private final List<CapeCard> cards = new ArrayList<>();
    private int panelX, panelY, panelW, panelH;
    private int closeX, closeY;
    private int doneX, doneY, doneW = 72, doneH = 20;

    public KpeCapesScreen(Screen parent) {
        super(Component.literal("KPE Capes"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        panelW = Math.min(500, Math.max(300, this.width - 36));
        panelH = Math.min(316, Math.max(220, this.height - 28));
        panelX = (this.width - panelW) / 2;
        panelY = (this.height - panelH) / 2;
        closeX = panelX + panelW - 30;
        closeY = panelY + 11;
        doneX = panelX + panelW - doneW - 12;
        doneY = panelY + panelH - 28;

        cards.clear();
        String[] ids = KpeCapeManager.getOfficialCapeIds();
        int cols = panelW >= 420 ? 5 : 4;
        int pad = 12;
        int gap = 8;
        int cardW = (panelW - pad * 2 - gap * (cols - 1)) / cols;
        int rows = (ids.length + cols - 1) / cols;
        int topY = panelY + 50;
        int availH = (doneY - 8) - topY;
        int cardH = Math.min(108, Math.max(66, (availH - gap * (rows - 1)) / Math.max(1, rows)));
        for (int i = 0; i < ids.length; i++) {
            int r = i / cols;
            int c = i % cols;
            int cx = panelX + pad + c * (cardW + gap);
            int cy = topY + r * (cardH + gap);
            cards.add(new CapeCard(ids[i], KpeCapeManager.getCapeDisplayName(ids[i]), KpeCapeManager.isCapeAnimated(ids[i]), cx, cy, cardW, cardH));
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (event.button() == 0) {
            double mouseX = event.x();
            double mouseY = event.y();
            if (mouseX >= closeX && mouseX <= closeX + 20 && mouseY >= closeY && mouseY <= closeY + 20) {
                onClose();
                return true;
            }
            if (mouseX >= doneX && mouseX <= doneX + doneW && mouseY >= doneY && mouseY <= doneY + doneH) {
                onClose();
                return true;
            }
            for (CapeCard c : cards) {
                if (mouseX >= c.x && mouseX <= c.x + c.w && mouseY >= c.y && mouseY <= c.y + c.h) {
                    KpeCapeManager.toggleCape(c.id);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, BACKDROP);
        KpeUiDraw.drawSoftShadow(g, panelX, panelY, panelW, panelH, 10);
        KpeUiDraw.drawRoundedRect(g, panelX, panelY, panelW, panelH, 10, PANEL_BG);
        KpeUiDraw.drawRoundedTop(g, panelX, panelY, panelW, 42, 10, HEADER_BG);
        g.fill(panelX + 10, panelY, panelX + panelW - 10, panelY + 2, ACCENT);
        g.fill(panelX, panelY + 42, panelX + panelW, panelY + 43, 0x33FFFFFF);
        KpeUiDraw.drawRoundedBorder(g, panelX, panelY, panelW, panelH, 10, BORDER);

        String activeId = KpeCapeManager.getActiveCapeId();
        String activeName = KpeCapeManager.getActiveCapeShortName();
        g.drawString(this.font, "KPE Official Capes", panelX + 14, panelY + 11, 0xFFFFFFFF, true);
        String pillText = activeId.isEmpty() ? "None (Vanilla)" : "Equipped: " + activeName;
        int pillW = this.font.width(pillText) + 12;
        int pillX = panelX + 14 + this.font.width("KPE Official Capes") + 8;
        if (pillX + pillW < closeX - 6) {
            KpeUiDraw.drawRoundedRect(g, pillX, panelY + 9, pillW, 13, 6, activeId.isEmpty() ? 0x66475569 : 0x4410B981);
            KpeUiDraw.drawRoundedBorder(g, pillX, panelY + 9, pillW, 13, 6, activeId.isEmpty() ? 0x5594A3B8 : 0xAA34D399);
            g.drawCenteredString(this.font, pillText, pillX + pillW / 2, panelY + 12, activeId.isEmpty() ? 0xFFCBD5E1 : 0xFF34D399);
        }
        g.drawString(this.font, "Click any cape card to equip; click equipped card to disable.",
                panelX + 14, panelY + 26, 0xFF94A3B8, true);

        boolean closeHov = mouseX >= closeX && mouseX <= closeX + 20 && mouseY >= closeY && mouseY <= closeY + 20;
        KpeUiDraw.drawRoundedRect(g, closeX, closeY, 20, 20, 10, closeHov ? 0xEEE11D48 : 0x661E293B);
        KpeUiDraw.drawRoundedBorder(g, closeX, closeY, 20, 20, 10, closeHov ? 0xFFFF8FA3 : 0x44FFFFFF);
        KpeUiDraw.drawCloseIcon(g, closeX, closeY, 20, 20, 0xFFFFFFFF);

        for (CapeCard c : cards) {
            boolean eq = c.id.equals(activeId);
            boolean hov = mouseX >= c.x && mouseX <= c.x + c.w && mouseY >= c.y && mouseY <= c.y + c.h;
            int bg = eq ? (hov ? CARD_EQ_HOVER : CARD_EQ_BG) : (hov ? CARD_HOVER : CARD_BG);
            int brd = eq ? (hov ? 0xFFF87171 : ACCENT) : (hov ? 0xAA38BDF8 : 0x3394A3B8);
            KpeUiDraw.drawRoundedRect(g, c.x, c.y, c.w, c.h, 8, bg);
            KpeUiDraw.drawRoundedBorder(g, c.x, c.y, c.w, c.h, 8, brd);

            // Inset dark preview frame with live cape texture (10:16 aspect ratio)
            int frameAvailH = Math.max(24, c.h - 36);
            int capeH = Math.min(54, frameAvailH - 6);
            int capeW = Math.max(12, Math.round(capeH * 10.0f / 16.0f));
            int frameW = capeW + 10;
            int frameH = capeH + 6;
            int fx = c.x + (c.w - frameW) / 2;
            int fy = c.y + 5;
            KpeUiDraw.drawRoundedRect(g, fx, fy, frameW, frameH, 5, PREVIEW_BG);
            KpeUiDraw.drawRoundedBorder(g, fx, fy, frameW, frameH, 5, 0x22FFFFFF);

            Identifier tex = KpeCapeManager.getCapePreviewTexture(c.id);
            if (tex != null) {
                g.blit(RenderPipelines.GUI_TEXTURED, tex, fx + 5, fy + 3, 1.0f, 1.0f, capeW, capeH, 10, 16, 64, 32);
            }

            // Title & Launcher-style pill badge
            int nameY = c.y + c.h - 26;
            g.drawCenteredString(this.font, c.name, c.x + c.w / 2, nameY, 0xFFF8FAFC);

            String badge = eq ? (hov ? "DISABLE" : "EQUIPPED") : (c.animated ? "ANIMATED" : "STATIC");
            int bFill = eq ? (hov ? 0x44EF4444 : 0x4410B981) : (c.animated ? 0x3838BDF8 : 0x44475569);
            int bBorder = eq ? (hov ? 0xBBF87171 : 0xAA34D399) : (c.animated ? 0x8838BDF8 : 0x5594A3B8);
            int bText = eq ? (hov ? 0xFFFCA5A5 : 0xFF34D399) : (c.animated ? 0xFF7DD3FC : 0xFFCBD5E1);
            int bw = Math.min(c.w - 10, this.font.width(badge) + 10);
            int bx = c.x + (c.w - bw) / 2;
            int by = c.y + c.h - 15;
            KpeUiDraw.drawRoundedRect(g, bx, by, bw, 11, 5, bFill);
            KpeUiDraw.drawRoundedBorder(g, bx, by, bw, 11, 5, bBorder);
            g.drawCenteredString(this.font, badge, c.x + c.w / 2, by + 2, bText);
        }

        g.drawString(this.font, "Official KPE Capes  •  Elytra Supported  •  Multiplayer Sync",
                panelX + 14, doneY + 6, 0xFF94A3B8, true);

        boolean doneHov = mouseX >= doneX && mouseX <= doneX + doneW && mouseY >= doneY && mouseY <= doneY + doneH;
        KpeUiDraw.drawRoundedRect(g, doneX, doneY, doneW, doneH, 6, doneHov ? 0xEE3B82F6 : 0xCC2563EB);
        KpeUiDraw.drawRoundedBorder(g, doneX, doneY, doneW, doneH, 6, doneHov ? 0xAAFFFFFF : 0x6693C5FD);
        g.drawCenteredString(this.font, "Done", doneX + doneW / 2, doneY + 6, 0xFFFFFFFF);

        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) this.minecraft.setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record CapeCard(String id, String name, boolean animated, int x, int y, int w, int h) {}
}
