package site.kpeclub.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class KpeSettingsScreen extends Screen {
    // Translucent frosted-glass palette
    private static final int BACKDROP = 0x7204070D;
    private static final int PANEL_BG = 0xB80A0F1D;
    private static final int SIDEBAR_BG = 0x8F0D1426;
    private static final int HEADER_BG = 0x8F0D1426;
    private static final int BORDER = 0x55FFFFFF;
    private static final int GLASS_HIGHLIGHT = 0x26FFFFFF;
    private static final int ACCENT = 0xFF3B82F6;
    private static final int CARD_BG = 0xA3121B2E;
    private static final int CARD_HOVER = 0xCC1B2844;
    private static final int ENABLED_BG = 0xE622A06B;
    private static final int ENABLED_HOVER = 0xFF28B87B;
    private static final int DISABLED_BG = 0xE6B92B4E;
    private static final int DISABLED_HOVER = 0xFFD1355C;
    private static final int BTN_BG = 0x991F2937;
    private static final int BTN_HOVER = 0xCC2B3B55;
    private static final int BTN_DISABLED = 0x55121A28;
    private static final int BTN_PRIMARY = 0xCC2563EB;
    private static final int BTN_PRIMARY_HOVER = 0xEE3B82F6;
    private static final int ICON_SIZE = 32;

    private static final String[] CATEGORIES = new String[] { "ALL", "HUD", "PVP", "VIS" };

    private final Screen parent;
    private final List<ModuleDef> modules = new ArrayList<>();
    private final List<CardRect> visibleCards = new ArrayList<>();
    private EditBox searchBox;
    private String searchQuery = "";
    private String activeCategory = "ALL";
    private int panelX, panelY, panelW, panelH, sidebarW, cardIconSize = ICON_SIZE;
    private int searchBoxX, searchBoxY, searchBoxW, searchBoxH;
    private int gridX, gridW, gridTop, gridBottom, viewportH, contentH;
    private int scrollbarX, scrollbarW = 5;
    private double scrollOffset = 0.0;
    private double targetScroll = 0.0;
    private double maxScroll = 0.0;
    private boolean draggingScrollbar = false;
    private double dragStartMouseY = 0.0;
    private double dragStartScroll = 0.0;
    private String cachedCountLabel = "";

    public KpeSettingsScreen(Screen parent) {
        super(Component.literal("KPE Client Settings"));
        this.parent = parent;
        registerModules();
    }

    private static Identifier icon(String id) {
        return Identifier.fromNamespaceAndPath("kpeclient", "textures/gui/icons/" + id + ".png");
    }

    private void registerModules() {
        modules.clear();
        // HUD
        modules.add(new ModuleDef("HUD", "fps", "FPS Counter", () -> KpeClient.config.showFps, v -> KpeClient.config.showFps = v));
        modules.add(new ModuleDef("HUD", "cps", "CPS Counter", () -> KpeClient.config.showCps, v -> KpeClient.config.showCps = v));
        modules.add(new ModuleDef("HUD", "coords", "Coordinates", () -> KpeClient.config.showCoords, v -> KpeClient.config.showCoords = v));
        modules.add(new ModuleDef("HUD", "direction", "Direction HUD", () -> KpeClient.config.showDirection, v -> KpeClient.config.showDirection = v));
        modules.add(new ModuleDef("HUD", "ping", "Ping Display", () -> KpeClient.config.showPing, v -> KpeClient.config.showPing = v));
        modules.add(new ModuleDef("HUD", "keystrokes", "Keystrokes", () -> KpeClient.config.showKeystrokes, v -> KpeClient.config.showKeystrokes = v));
        modules.add(new ModuleDef("HUD", "armor", "Armor Status", () -> KpeClient.config.showArmorStatus, v -> KpeClient.config.showArmorStatus = v));
        modules.add(new ModuleDef("HUD", "potions", "Potions", () -> KpeClient.config.showPotions, v -> KpeClient.config.showPotions = v));
        modules.add(new ModuleDef("HUD", "scoreboard", "Scoreboard", () -> KpeClient.config.showScoreboard, v -> KpeClient.config.showScoreboard = v));
        modules.add(new ModuleDef("HUD", "bossbar", "Bossbar", () -> KpeClient.config.showBossbar, v -> KpeClient.config.showBossbar = v));
        modules.add(new ModuleDef("HUD", "memory", "Memory Usage", () -> KpeClient.config.showMemory, v -> KpeClient.config.showMemory = v));
        modules.add(new ModuleDef("HUD", "server_ip", "Server IP", () -> KpeClient.config.showServerIp, v -> KpeClient.config.showServerIp = v));
        modules.add(new ModuleDef("HUD", "block_outline", "Block Info", () -> KpeClient.config.showBlockInfo, v -> KpeClient.config.showBlockInfo = v));
        modules.add(new ModuleDef("HUD", "tnt", "TNT Timer", () -> KpeClient.config.tntCountdown, v -> KpeClient.config.tntCountdown = v));
        // PVP
        modules.add(new ModuleDef("PVP", "togglesprint", "ToggleSprint", () -> KpeClient.config.toggleSprint, v -> {
            KpeClient.config.toggleSprint = v;
            KpeClient.config.sprintActive = v;
        }));
        modules.add(new ModuleDef("PVP", "combo", "Combo Counter", () -> KpeClient.config.showCombo, v -> KpeClient.config.showCombo = v));
        modules.add(new ModuleDef("PVP", "reach", "Reach Display", () -> KpeClient.config.showReach, v -> KpeClient.config.showReach = v));
        modules.add(new ModuleDef("PVP", "target_hud", "Target HUD", () -> KpeClient.config.showTargetHud, v -> KpeClient.config.showTargetHud = v));
        modules.add(new ModuleDef("PVP", "low_fire", "Low Fire", () -> KpeClient.config.lowFire, v -> KpeClient.config.lowFire = v));
        modules.add(new ModuleDef("PVP", "no_hurt_cam", "No Hurt Cam", () -> KpeClient.config.noHurtCam, v -> KpeClient.config.noHurtCam = v));
        modules.add(new ModuleDef("PVP", "particles", "Particles", () -> KpeClient.config.particleMultiplier, v -> KpeClient.config.particleMultiplier = v));
        modules.add(new ModuleDef("PVP", "crosshair", "Crosshair", () -> KpeClient.config.customCrosshair, v -> KpeClient.config.customCrosshair = v));
        modules.add(new ModuleDef("PVP", "visuals17", "1.7 Visuals", () -> KpeClient.config.visuals17, v -> KpeClient.config.visuals17 = v));
        modules.add(new ModuleDef("PVP", "uhc_overlay", "UHC Overlay", () -> KpeClient.config.uhcOverlay, v -> KpeClient.config.uhcOverlay = v));
        // VIS
        modules.add(new ModuleDef("VIS", "fps_boost", "FPS Boost", () -> KpeClient.config.fpsBoost, v -> KpeClient.config.fpsBoost = v));
        modules.add(new ModuleDef("VIS", "fullbright", "Fullbright", () -> KpeClient.config.fullbright, v -> KpeClient.config.fullbright = v));
        modules.add(new ModuleDef("VIS", "clear_water", "Clear Water", () -> KpeClient.config.clearWater, v -> KpeClient.config.clearWater = v));
        modules.add(new ModuleDef("VIS", "clear_lava", "Clear Lava", () -> KpeClient.config.clearLava, v -> KpeClient.config.clearLava = v));
        modules.add(new ModuleDef("VIS", "motion_blur", "Motion Blur", () -> KpeClient.config.motionBlur, v -> KpeClient.config.motionBlur = v));
        modules.add(new ModuleDef("VIS", "zoom", "Zoom", () -> KpeClient.config.zoomEnabled, v -> KpeClient.config.zoomEnabled = v));
        modules.add(new ModuleDef("VIS", "unicode_font", "Unicode Font", () -> KpeClient.config.unicodeFont, v -> {
            KpeClient.config.unicodeFont = v;
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc != null) {
                mc.options.forceUnicodeFont().set(v);
                mc.options.save();
            }
        }));
        modules.add(new ModuleDef("VIS", "items_2d", "2D / 3D Items", () -> KpeClient.config.items2D, v -> KpeClient.config.items2D = v));
        modules.add(new ModuleDef("VIS", "item_physics", "Item Physics", () -> KpeClient.config.itemPhysics, v -> KpeClient.config.itemPhysics = v));
        modules.add(new ModuleDef("VIS", "block_outline", "Block Outline", () -> KpeClient.config.customBlockOutline, v -> KpeClient.config.customBlockOutline = v));
    }

    private void refreshCountLabel() {
        int c = 0;
        for (ModuleDef m : modules) if (m.getter.get()) c++;
        cachedCountLabel = c + "/" + modules.size() + " ON";
    }

    private static int categoryColor(String cat) {
        if ("PVP".equals(cat)) return 0xFFE11D48;
        if ("VIS".equals(cat)) return 0xFF7C3AED;
        return 0xFF2563EB;
    }

    private static double clamp(double val, double min, double max) {
        return Math.max(min, Math.min(max, val));
    }

    @Override
    protected void init() {
        int marginX = this.width < 360 ? 6 : 16;
        int marginY = this.height < 260 ? 6 : 16;
        int maxW = Math.max(220, this.width - marginX * 2);
        int maxH = Math.max(176, this.height - marginY * 2);
        int targetW = this.width > 860 ? Math.min(720, (int) (this.width * 0.68)) : 620;
        int targetH = this.height > 520 ? Math.min(440, (int) (this.height * 0.72)) : 356;
        panelW = Math.min(targetW, maxW);
        panelH = Math.min(targetH, maxH);
        panelX = (this.width - panelW) / 2;
        panelY = (this.height - panelH) / 2;
        sidebarW = panelW < 340 ? 52 : (panelW < 440 ? 64 : 78);

        int titleReserve = panelW < 340 ? 104 : 138;
        searchBoxW = Math.max(58, Math.min(185, panelW - titleReserve - 42));
        searchBoxH = 20;
        searchBoxX = panelX + panelW - searchBoxW - 36;
        searchBoxY = panelY + 11;
        searchBox = new EditBox(this.font, searchBoxX + 7, searchBoxY + 6, searchBoxW - 14, 12, Component.literal("Search"));
        searchBox.setBordered(false);
        searchBox.setTextColor(0xFFFFFFFF);
        searchBox.setValue(searchQuery);
        searchBox.setResponder(text -> {
            searchQuery = text != null ? text : "";
            scrollOffset = 0.0;
            targetScroll = 0.0;
            rebuildLayout();
        });
        addRenderableWidget(searchBox);

        addRenderableWidget(new GlassButton(panelX + panelW - 31, panelY + 11, 20, 20, "X", GlassStyle.CLOSE, b -> onClose()));

        int tabPad = sidebarW < 60 ? 5 : 8;
        int tabH = panelH < 240 ? 22 : 26;
        int tabStep = panelH < 240 ? 26 : 32;
        int ty = panelY + 50;
        for (String cat : CATEGORIES) {
            final String chosen = cat;
            addRenderableWidget(new GlassTab(panelX + tabPad, ty, sidebarW - tabPad * 2, tabH, chosen, b -> {
                activeCategory = chosen;
                scrollOffset = 0.0;
                targetScroll = 0.0;
                rebuildLayout();
            }));
            ty += tabStep;
        }
        int profBtnW = sidebarW - tabPad * 2;
        int profBtnY = panelY + panelH - 30;
        GlassButton profBtn = new GlassButton(panelX + tabPad, profBtnY, profBtnW, 20,
                trimToWidth(KpeClient.config.getActiveProfile(), profBtnW - 6), GlassStyle.DEFAULT, b -> {
            if (isInWorld()) return;
            String next = KpeClient.config.cycleProfile();
            ((GlassButton) b).setLabel(trimToWidth(next, profBtnW - 6));
            refreshCountLabel();
        });
        profBtn.active = !isInWorld();
        addRenderableWidget(profBtn);

        int footerY = panelY + panelH - 30;
        int footerAvail = panelW - sidebarW - 22;
        boolean compactFooter = footerAvail < 215;
        int editW = compactFooter ? 56 : 76;
        int resetW = compactFooter ? 44 : 58;
        int doneW = compactFooter ? 48 : 64;
        int fGap = compactFooter ? 4 : 6;
        int fLeft = panelX + sidebarW + (compactFooter ? 8 : 12);
        addRenderableWidget(new GlassButton(fLeft, footerY, editW, 20, "Edit HUD", GlassStyle.DEFAULT, b -> {
            if (this.minecraft != null) this.minecraft.setScreen(new KpeHudEditScreen(this));
        }));

        addRenderableWidget(new GlassButton(fLeft + editW + fGap, footerY, resetW, 20, "Reset", GlassStyle.DEFAULT, b -> {
            KpeConfig c = KpeClient.config;
            c.fpsX = 6; c.fpsY = 6;
            c.cpsX = 6; c.cpsY = 26;
            c.pingX = 6; c.pingY = 46;
            c.sprintX = 6; c.sprintY = 66;
            c.coordsX = 6; c.coordsY = 86;
            c.comboX = 6; c.comboY = 106;
            c.memoryX = 6; c.memoryY = 126;
            c.reachX = 6; c.reachY = 146;
            c.serverIpX = 6; c.serverIpY = 166;
            c.blockInfoX = 6; c.blockInfoY = 186;
            c.tntX = 6; c.tntY = 206;
            c.keystrokesX = 6; c.keystrokesY = 228;
            c.armorX = 146; c.armorY = 6;
            c.potionsX = 146; c.potionsY = 88;
            c.scoreboardX = -1; c.scoreboardY = -1;
            c.directionX = -1; c.directionY = 6;
            c.bossbarX = -1; c.bossbarY = -1;
            c.targetHudX = -1; c.targetHudY = -1;
            c.save();
        }));

        int capeX = fLeft + editW + fGap + resetW + fGap;
        int doneX = panelX + panelW - doneW - 10;
        int capeAvail = doneX - capeX - fGap;
        if (capeAvail >= 64) {
            int capeW = Math.min(138, capeAvail);
            addRenderableWidget(new GlassButton(capeX, footerY, capeW, 20,
                    trimToWidth("Cape: " + KpeCapeManager.getActiveCapeShortName(), capeW - 10),
                    GlassStyle.DEFAULT, b -> {
                if (this.minecraft != null) this.minecraft.setScreen(new KpeCapesScreen(this));
            }));
        }
        addRenderableWidget(new GlassButton(doneX, footerY, doneW, 20, "Done", GlassStyle.PRIMARY, b -> onClose()));

        refreshCountLabel();
        rebuildLayout();
    }

    private void rebuildLayout() {
        visibleCards.clear();
        String q = searchQuery.trim().toLowerCase(Locale.ROOT);
        List<ModuleDef> filtered = new ArrayList<>();
        for (ModuleDef m : modules) {
            boolean catOk = "ALL".equals(activeCategory) || activeCategory.equals(m.category);
            boolean qOk = q.isEmpty() || m.name.toLowerCase(Locale.ROOT).contains(q)
                    || m.category.toLowerCase(Locale.ROOT).contains(q);
            if (catOk && qOk) filtered.add(m);
        }

        int sidePad = panelW < 360 ? 8 : 12;
        gridX = panelX + sidebarW + sidePad;
        gridTop = panelY + 48;
        gridBottom = panelY + panelH - 36;
        viewportH = Math.max(60, gridBottom - gridTop);
        scrollbarX = panelX + panelW - 8 - scrollbarW;
        gridW = Math.max(80, scrollbarX - gridX - 6);

        int gap = gridW < 260 ? 6 : 10;
        int cols = gridW >= 540 ? 4 : (gridW >= 320 ? 3 : (gridW >= 185 ? 2 : 1));
        int cardW = (gridW - gap * (cols - 1)) / cols;
        int targetRows = viewportH < 168 ? 1 : 2;
        int cardH = Math.max(76, Math.min(114, (viewportH - gap * (targetRows - 1)) / targetRows));
        cardIconSize = cardH < 86 ? 22 : (cardH < 98 ? 26 : ICON_SIZE);

        for (int i = 0; i < filtered.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            ModuleDef mod = filtered.get(i);
            visibleCards.add(new CardRect(mod, gridX + col * (cardW + gap), gridTop + row * (cardH + gap), cardW, cardH, trimToWidth(mod.name, cardW - 14)));
        }

        int totalRows = (filtered.size() + cols - 1) / cols;
        contentH = totalRows > 0 ? totalRows * cardH + (totalRows - 1) * gap : 0;
        maxScroll = Math.max(0.0, contentH - viewportH);
        targetScroll = clamp(targetScroll, 0.0, maxScroll);
        scrollOffset = clamp(scrollOffset, 0.0, maxScroll);
    }

    private int thumbHeight() {
        if (contentH <= viewportH) return viewportH;
        return Math.max(24, (int) Math.round(viewportH * (viewportH / (double) contentH)));
    }

    private int thumbY() {
        if (maxScroll <= 0.0) return gridTop;
        int th = thumbHeight();
        return gridTop + (int) Math.round((viewportH - th) * (scrollOffset / maxScroll));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (maxScroll > 0.0) {
            targetScroll = clamp(targetScroll - scrollY * 36.0, 0.0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (super.mouseClicked(event, doubled)) return true;
        if (searchBox != null) searchBox.setFocused(false);
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();

        if (button == 0) {
            if (maxScroll > 0.0 && mouseX >= scrollbarX - 3 && mouseX <= scrollbarX + scrollbarW + 3
                    && mouseY >= gridTop && mouseY <= gridBottom) {
                int th = thumbHeight();
                int ty = thumbY();
                if (mouseY >= ty && mouseY <= ty + th) {
                    draggingScrollbar = true;
                    dragStartMouseY = mouseY;
                    dragStartScroll = targetScroll;
                } else {
                    double ratio = clamp((mouseY - gridTop - th / 2.0) / Math.max(1.0, viewportH - th), 0.0, 1.0);
                    targetScroll = ratio * maxScroll;
                    scrollOffset = targetScroll;
                    draggingScrollbar = true;
                    dragStartMouseY = mouseY;
                    dragStartScroll = targetScroll;
                }
                return true;
            }
            if (mouseX >= gridX && mouseX <= gridX + gridW && mouseY >= gridTop && mouseY <= gridBottom) {
                int scrollInt = (int) Math.round(scrollOffset);
                for (CardRect card : visibleCards) {
                    int cy = card.y - scrollInt;
                    if (mouseX >= card.x && mouseX <= card.x + card.w && mouseY >= cy && mouseY <= cy + card.h) {
                        if (card.module.lobbyOnly() && isInWorld()) return true;
                        int optW = 28, optH = 13;
                        int ox = card.x + card.w - optW - 6, oy = cy + 6;
                        if (card.module.configurable() && mouseX >= ox && mouseX <= ox + optW && mouseY >= oy && mouseY <= oy + optH) {
                            openExtensionConfig(card.module);
                            return true;
                        }
                        boolean next = !card.module.getter.get();
                        card.module.setter.set(next);
                        refreshCountLabel();
                        KpeClient.config.save();
                        if ("Custom".equals(KpeClient.config.getActiveProfile())) {
                            KpeClient.config.saveCustomProfileSnapshot();
                        }
                        return true;
                    }
                }
            }
        } else if (button == 1) {
            if (mouseX >= gridX && mouseX <= gridX + gridW && mouseY >= gridTop && mouseY <= gridBottom) {
                int scrollInt = (int) Math.round(scrollOffset);
                for (CardRect card : visibleCards) {
                    int cy = card.y - scrollInt;
                    if (mouseX >= card.x && mouseX <= card.x + card.w && mouseY >= cy && mouseY <= cy + card.h
                            && card.module.configurable() && !(card.module.lobbyOnly() && isInWorld())) {
                        openExtensionConfig(card.module);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingScrollbar && event.button() == 0 && maxScroll > 0.0) {
            int trackSpan = Math.max(1, viewportH - thumbHeight());
            double dy = event.y() - dragStartMouseY;
            targetScroll = clamp(dragStartScroll + (dy / trackSpan) * maxScroll, 0.0, maxScroll);
            scrollOffset = targetScroll;
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0 && draggingScrollbar) {
            draggingScrollbar = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Smooth scroll interpolation
        double diff = targetScroll - scrollOffset;
        if (Math.abs(diff) < 0.35) {
            scrollOffset = targetScroll;
        } else {
            scrollOffset += diff * 0.28;
        }
        int scrollInt = (int) Math.round(scrollOffset);

        graphics.fill(0, 0, this.width, this.height, BACKDROP);

        // Rounded translucent glass modal
        KpeUiDraw.drawSoftShadow(graphics, panelX, panelY, panelW, panelH, 10);
        drawRoundedRect(graphics, panelX, panelY, panelW, panelH, 10, PANEL_BG);
        drawRoundedTop(graphics, panelX, panelY, panelW, 42, 10, HEADER_BG);
        drawRoundedBottomLeft(graphics, panelX, panelY + 42, sidebarW, panelH - 42, 10, SIDEBAR_BG);
        graphics.fill(panelX + 10, panelY, panelX + panelW - 10, panelY + 2, ACCENT);
        graphics.fill(panelX + 10, panelY + 2, panelX + panelW - 10, panelY + 3, GLASS_HIGHLIGHT);
        graphics.fill(panelX + sidebarW, panelY + 42, panelX + sidebarW + 1, panelY + panelH - 6, 0x33FFFFFF);
        graphics.fill(panelX, panelY + 42, panelX + panelW, panelY + 43, 0x33FFFFFF);
        drawRoundedBorder(graphics, panelX, panelY, panelW, panelH, 10, BORDER);

        // Rounded 3-band blue K badge + title + live active count
        drawRoundedRect(graphics, panelX + 12, panelY + 11, 22, 22, 5, 0xFF1E40D7);
        graphics.fill(panelX + 14, panelY + 11, panelX + 32, panelY + 15, 0xFF3B82F6);
        graphics.fill(panelX + 14, panelY + 30, panelX + 32, panelY + 33, 0xFF60A5FA);
        graphics.drawCenteredString(this.font, "K", panelX + 23, panelY + 18, 0xFFFFFFFF);
        graphics.drawString(this.font, "KPE Client", panelX + 42, panelY + 12, 0xFFFFFFFF, true);
        graphics.drawString(this.font, cachedCountLabel, panelX + 42, panelY + 24, 0xFF10B981, true);

        boolean searchFocused = searchBox != null && searchBox.isFocused();
        drawRoundedRect(graphics, searchBoxX, searchBoxY, searchBoxW, searchBoxH, 6, 0x8C06090F);
        drawRoundedBorder(graphics, searchBoxX, searchBoxY, searchBoxW, searchBoxH, 6, searchFocused ? ACCENT : 0x44FFFFFF);
        if (searchQuery.isEmpty() && !searchFocused) {
            graphics.drawString(this.font, "Search modules...", searchBoxX + 7, searchBoxY + 6, 0xFF64748B, false);
        }

        // Clipped scrollable grid of rounded glass module cards
        boolean inViewport = mouseX >= gridX && mouseX <= gridX + gridW && mouseY >= gridTop && mouseY <= gridBottom;
        graphics.enableScissor(gridX - 2, gridTop, gridX + gridW + 2, gridBottom);
        for (CardRect card : visibleCards) {
            int cy = card.y - scrollInt;
            if (cy + card.h < gridTop - 2 || cy > gridBottom + 2) continue;

            boolean locked = card.module.lobbyOnly() && isInWorld();
            boolean hov = !locked && inViewport && mouseX >= card.x && mouseX <= card.x + card.w && mouseY >= cy && mouseY <= cy + card.h;
            boolean on = card.module.getter.get();

            drawRoundedRect(graphics, card.x, cy, card.w, card.h, 7, locked ? 0x770D1422 : (hov ? CARD_HOVER : CARD_BG));
            drawRoundedBorder(graphics, card.x, cy, card.w, card.h, 7, locked ? 0x33F59E0B : (hov ? ACCENT : 0x40FFFFFF));
            graphics.fill(card.x + 7, cy + 1, card.x + card.w - 7, cy + 2, GLASS_HIGHLIGHT);

            // Small rounded glass OPT button on configurable extensions
            if (card.module.configurable() && !locked) {
                int ox = card.x + card.w - 34, oy = cy + 6;
                boolean optHov = inViewport && mouseX >= ox && mouseX <= ox + 28 && mouseY >= oy && mouseY <= oy + 13;
                drawRoundedRect(graphics, ox, oy, 28, 13, 4, optHov ? BTN_PRIMARY : BTN_BG);
                drawRoundedBorder(graphics, ox, oy, 28, 13, 4, optHov ? 0xAAFFFFFF : 0x44FFFFFF);
                graphics.drawCenteredString(this.font, "OPT", ox + 14, oy + 3, 0xFFFFFFFF);
            }

            // Centered white vector icon scaled to card height
            int ix = card.x + (card.w - cardIconSize) / 2;
            int iy = cy + Math.max(8, (card.h - (cardIconSize + 34)) / 2);
            graphics.blit(RenderPipelines.GUI_TEXTURED, card.module.icon, ix, iy, 0.0f, 0.0f, cardIconSize, cardIconSize, cardIconSize, cardIconSize);

            // Centered title above status bar
            int barH = card.h < 88 ? 18 : 22;
            int barY = cy + card.h - barH - 6;
            graphics.drawCenteredString(this.font, card.trimmedName(),
                    card.x + card.w / 2, barY - 12, on ? 0xFFFFFFFF : 0xFFCBD5E1);

            // Full-width rounded ENABLED / DISABLED / LOBBY ONLY button bar
            int barBg = locked ? 0xCC334155 : (on ? (hov ? ENABLED_HOVER : ENABLED_BG) : (hov ? DISABLED_HOVER : DISABLED_BG));
            drawRoundedRect(graphics, card.x + 6, barY, card.w - 12, barH, 5, barBg);
            graphics.fill(card.x + 11, barY + 1, card.x + card.w - 11, barY + 2, 0x33FFFFFF);
            String stateLabel = locked ? (on ? "ON (LOBBY)" : "LOBBY ONLY") : (card.w < 84 ? (on ? "ON" : "OFF") : (on ? "ENABLED" : "DISABLED"));
            graphics.drawCenteredString(this.font, stateLabel,
                    card.x + card.w / 2, barY + (barH - 8) / 2, locked ? 0xFFFBBF24 : 0xFFFFFFFF);
        }
        graphics.disableScissor();

        // Translucent vertical scrollbar pill
        if (maxScroll > 0.0) {
            int th = thumbHeight();
            int ty = thumbY();
            boolean sbHov = draggingScrollbar || (mouseX >= scrollbarX - 3 && mouseX <= scrollbarX + scrollbarW + 3 && mouseY >= ty && mouseY <= ty + th);
            drawRoundedRect(graphics, scrollbarX, gridTop, scrollbarW, viewportH, 2, 0x26FFFFFF);
            drawRoundedRect(graphics, scrollbarX, ty, scrollbarW, th, 2, sbHov ? 0xDD60A5FA : 0x8893C5FD);
        }

        if (visibleCards.isEmpty()) {
            graphics.drawCenteredString(this.font, "No modules match \"" + searchQuery + "\"",
                    panelX + sidebarW + (panelW - sidebarW) / 2, panelY + panelH / 2 - 4, 0xFFCBD5E1);
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private static boolean isConfigurable(String iconPath) {
        return iconPath.contains("crosshair") || iconPath.contains("zoom") || iconPath.contains("motion_blur")
                || iconPath.contains("scoreboard") || iconPath.contains("particles") || iconPath.contains("fps")
                || iconPath.contains("uhc_overlay") || iconPath.contains("block_outline")
                || iconPath.contains("cps") || iconPath.contains("coords") || iconPath.contains("ping")
                || iconPath.contains("armor") || iconPath.contains("potions") || iconPath.contains("direction")
                || iconPath.contains("memory") || iconPath.contains("server_ip") || iconPath.contains("tnt")
                || iconPath.contains("keystrokes");
    }

    private static String resolveConfigId(String iconId) {
        if ("fps_boost".equals(iconId) || "crosshair".equals(iconId) || "zoom".equals(iconId)
                || "motion_blur".equals(iconId) || "scoreboard".equals(iconId) || "particles".equals(iconId)
                || "uhc_overlay".equals(iconId) || "block_outline".equals(iconId) || "keystrokes".equals(iconId)) {
            return iconId;
        }
        return "fps";
    }

    private void openExtensionConfig(ModuleDef mod) {
        if (this.minecraft != null) this.minecraft.setScreen(new KpeExtensionConfigScreen(this, mod.configId(), mod.name()));
    }

    private String trimToWidth(String text, int maxW) {
        if (this.font.width(text) <= maxW) return text;
        String s = text;
        while (s.length() > 3 && this.font.width(s + "...") > maxW) s = s.substring(0, s.length() - 1);
        return s + "...";
    }

    private static void drawRoundedRect(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        KpeUiDraw.drawRoundedRect(g, x, y, w, h, r, color);
    }

    private static void drawRoundedTop(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        KpeUiDraw.drawRoundedTop(g, x, y, w, h, r, color);
    }

    private static void drawRoundedBottomLeft(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        KpeUiDraw.drawRoundedBottomLeft(g, x, y, w, h, r, color);
    }

    private static void drawRoundedBorder(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        KpeUiDraw.drawRoundedBorder(g, x, y, w, h, r, color);
    }

    @Override
    public void onClose() {
        KpeClient.config.save();
        if (this.minecraft != null) this.minecraft.setScreen(parent);
    }

    private enum GlassStyle { DEFAULT, PRIMARY, CLOSE }

    private final class GlassButton extends Button {
        private String label;
        private final GlassStyle style;

        void setLabel(String newLabel) {
            this.label = newLabel;
            this.setMessage(Component.literal(newLabel));
        }

        GlassButton(int x, int y, int w, int h, String label, GlassStyle style, OnPress onPress) {
            super(x, y, w, h, Component.literal(label), onPress, DEFAULT_NARRATION);
            this.label = label;
            this.style = style;
        }

        @Override
        protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean hov = this.active && this.isHoveredOrFocused();
            int bg;
            int border;
            int textCol = this.active ? 0xFFFFFFFF : 0xFF64748B;
            if (!this.active) {
                bg = BTN_DISABLED;
                border = 0x22FFFFFF;
            } else if (style == GlassStyle.CLOSE) {
                bg = hov ? 0xEEE11D48 : 0x661E293B;
                border = hov ? 0xFFFF8FA3 : 0x44FFFFFF;
            } else if (style == GlassStyle.PRIMARY) {
                bg = hov ? BTN_PRIMARY_HOVER : BTN_PRIMARY;
                border = hov ? 0xAAFFFFFF : 0x6693C5FD;
            } else {
                bg = hov ? BTN_HOVER : BTN_BG;
                border = hov ? ACCENT : 0x44FFFFFF;
            }
            int radius = style == GlassStyle.CLOSE ? (this.getWidth() / 2) : 6;
            drawRoundedRect(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), radius, bg);
            drawRoundedBorder(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), radius, border);
            if (style == GlassStyle.CLOSE) {
                KpeUiDraw.drawCloseIcon(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), hov ? 0xFFFFFFFF : 0xFFE2E8F0);
            } else {
                if (this.active) {
                    g.fill(this.getX() + 4, this.getY() + 1, this.getX() + this.getWidth() - 4, this.getY() + 2, GLASS_HIGHLIGHT);
                }
                g.drawCenteredString(KpeSettingsScreen.this.font, label, this.getX() + this.getWidth() / 2, this.getY() + (this.getHeight() - 8) / 2, textCol);
            }
        }
    }

    private final class GlassTab extends Button {
        private final String cat;

        GlassTab(int x, int y, int w, int h, String cat, OnPress onPress) {
            super(x, y, w, h, Component.literal(cat), onPress, DEFAULT_NARRATION);
            this.cat = cat;
        }

        @Override
        protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean act = activeCategory.equals(cat);
            boolean hov = this.isHoveredOrFocused();
            if (act) {
                drawRoundedRect(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), 6, 0xAA1E293B);
                drawRoundedBorder(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), 6, 0x44FFFFFF);
                g.fill(this.getX(), this.getY() + 4, this.getX() + 3, this.getY() + this.getHeight() - 4, categoryColor(cat));
            } else if (hov) {
                drawRoundedRect(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), 6, 0x66151C2C);
            }
            g.drawCenteredString(KpeSettingsScreen.this.font, cat, this.getX() + this.getWidth() / 2 + 1, this.getY() + (this.getHeight() - 8) / 2, act ? 0xFFFFFFFF : 0xFF94A3B8);
        }
    }

    private interface BoolGetter { boolean get(); }
    private interface BoolSetter { void set(boolean value); }
    private boolean isInWorld() {
        return this.minecraft != null && this.minecraft.level != null;
    }

    private record ModuleDef(String category, Identifier icon, String name, boolean configurable, boolean lobbyOnly, String configId, BoolGetter getter, BoolSetter setter) {
        ModuleDef(String category, String iconId, String name, BoolGetter getter, BoolSetter setter) {
            this(category, KpeSettingsScreen.icon(iconId), name, isConfigurable(iconId), KpeConfig.isLobbyOnlyModule(iconId), resolveConfigId(iconId), getter, setter);
        }
    }
    private record CardRect(ModuleDef module, int x, int y, int w, int h, String trimmedName) {}
}
