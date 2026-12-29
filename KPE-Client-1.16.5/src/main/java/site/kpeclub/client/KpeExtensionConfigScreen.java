package site.kpeclub.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.TextComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class KpeExtensionConfigScreen extends Screen {
    private static final int BACKDROP = 0x7204070D;
    private static final int PANEL_BG = 0xCC0A0F1D;
    private static final int HEADER_BG = 0x990D1426;
    private static final int BORDER = 0x55FFFFFF;
    private static final int ACCENT = 0xFF3B82F6;
    private static final int ACCENT_HOVER = 0xFF60A5FA;
    private static final int GLASS_HIGHLIGHT = 0x26FFFFFF;
    private static final int BTN_BG = 0x991F2937;
    private static final int BTN_HOVER = 0xCC2B3B55;
    private static final int BTN_PRIMARY = 0xCC2563EB;
    private static final int BTN_PRIMARY_HOVER = 0xEE3B82F6;
    private static final int TOGGLE_ON = 0xE622A06B;
    private static final int TOGGLE_ON_HOV = 0xFF28B87B;
    private static final int TRACK_BG = 0x990B1220;

    private static final int[] PALETTE = new int[] { 0xFF3B82F6, 0xFF10B981, 0xFF7C3AED, 0xFFE11D48, 0xFFF59E0B, 0xFFFFFFFF };
    private static final String[] PALETTE_NAMES = new String[] { "Blue", "Emerald", "Violet", "Rose", "Amber", "White" };
    private static final String[] CROSSHAIR_STYLES = new String[] { "Cross", "Cross+Dot", "Dot", "Circle", "Square" };

    private final Screen parent;
    private final String extId;
    private final String extTitle;
    private final List<RowItem> rows = new ArrayList<RowItem>();
    private final List<GlassButton> buttons = new ArrayList<GlassButton>();
    private int panelX, panelY, panelW, panelH;
    private int listTop, listBottom, scrollOffset = 0, maxScroll = 0;
    private int rowStep = 34;
    private RowItem draggingSlider = null;
    private EditBox customItemsBox = null;
    private int customBoxX, customBoxY, customBoxW, customBoxH;

    public KpeExtensionConfigScreen(Screen parent, String extId, String extTitle) {
        super(new TextComponent(extTitle + " Options"));
        this.parent = parent;
        this.extId = extId;
        this.extTitle = extTitle;
    }

    @Override
    protected void init() {
        rows.clear();
        buttons.clear();
        draggingSlider = null;
        KpeConfig c = KpeClient.config;

        if ("fps_boost".equals(extId)) {
            rows.add(RowItem.toggle("Fast Graphics", () -> c.fpsBoostFastGraphics, v -> { c.fpsBoostFastGraphics = v; c.save(); }));
            rows.add(RowItem.toggle("No Clouds", () -> c.fpsBoostNoClouds, v -> { c.fpsBoostNoClouds = v; c.save(); }));
            rows.add(RowItem.toggle("Min Particles", () -> c.fpsBoostMinimalParticles, v -> { c.fpsBoostMinimalParticles = v; c.save(); }));
            rows.add(RowItem.toggle("No Shadows", () -> c.fpsBoostNoEntityShadows, v -> { c.fpsBoostNoEntityShadows = v; c.save(); }));
            rows.add(RowItem.toggle("Low Biome Blend", () -> c.fpsBoostBiomeBlend, v -> { c.fpsBoostBiomeBlend = v; c.save(); }));
            rows.add(RowItem.toggle("Idle FPS Cap", () -> c.fpsBoostIdleCap, v -> { c.fpsBoostIdleCap = v; c.save(); }));
            rows.add(RowItem.slider("Idle FPS", 5.0, 60.0, 1.0, () -> c.idleFpsCap,
                    v -> { c.idleFpsCap = (int) Math.round(v); c.save(); },
                    () -> c.idleFpsCap + " fps"));
            rows.add(RowItem.toggle("Smart Anims", () -> c.fpsBoostSmartAnim, v -> { c.fpsBoostSmartAnim = v; c.save(); }));
            rows.add(RowItem.toggle("No Weather", () -> c.fpsBoostNoWeather, v -> { c.fpsBoostNoWeather = v; c.save(); }));
            rows.add(RowItem.toggle("Fast Lighting", () -> c.fpsBoostFastLight, v -> { c.fpsBoostFastLight = v; c.save(); }));
            rows.add(RowItem.toggle("CPU Tick Cull", () -> c.fpsBoostEntityTickCull, v -> { c.fpsBoostEntityTickCull = v; c.save(); }));
            rows.add(RowItem.toggle("No Vanilla FX", () -> c.fpsBoostNoEffects, v -> { c.fpsBoostNoEffects = v; c.save(); }));
            rows.add(RowItem.toggle("No Sky Dome", () -> c.fpsBoostNoSky, v -> { c.fpsBoostNoSky = v; c.save(); }));
            rows.add(RowItem.toggle("Closer Fog", () -> c.fpsBoostCloserFog, v -> { c.fpsBoostCloserFog = v; c.save(); }));
            rows.add(RowItem.toggle("Smart Sound", () -> c.fpsBoostSmartSound, v -> { c.fpsBoostSmartSound = v; c.save(); }));
            rows.add(RowItem.toggle("Potato PC Mode", () -> c.fpsBoostFastLight && c.fpsBoostNoSky && c.fpsBoostCloserFog, v -> {
                if (v) {
                    c.fpsBoostFastGraphics = true; c.fpsBoostNoClouds = true; c.fpsBoostMinimalParticles = true;
                    c.fpsBoostNoEntityShadows = true; c.fpsBoostBiomeBlend = true; c.fpsBoostSmartAnim = true;
                    c.fpsBoostNoWeather = true; c.fpsBoostFastLight = true; c.fpsBoostEntityTickCull = true;
                    c.fpsBoostNoEffects = true; c.fpsBoostNoSky = true; c.fpsBoostCloserFog = true; c.fpsBoostSmartSound = true; c.fpsBoostDynamicRd = true; c.renderQuality = 0;
                } else {
                    c.fpsBoostFastLight = false; c.fpsBoostNoSky = false; c.fpsBoostCloserFog = false; c.renderQuality = 0;
                }
                c.save();
            }));
            rows.add(RowItem.toggle("Auto Far View", () -> c.fpsBoostDynamicRd, v -> { c.fpsBoostDynamicRd = v; c.save(); }));
        } else if ("crosshair".equals(extId)) {
            rows.add(RowItem.cycle("Style",
                    () -> CROSSHAIR_STYLES[Math.max(0, Math.min(4, c.crosshairStyle))],
                    () -> { c.crosshairStyle = (c.crosshairStyle + 1) % 5; c.save(); },
                    () -> { c.crosshairStyle = (c.crosshairStyle + 4) % 5; c.save(); },
                    null));
            rows.add(RowItem.slider("Size", 2.0, 12.0, 1.0, () -> c.crosshairSize,
                    v -> c.crosshairSize = (int) Math.round(v),
                    () -> c.crosshairSize + " px"));
            rows.add(RowItem.slider("Gap", 0.0, 8.0, 1.0, () -> c.crosshairGap,
                    v -> c.crosshairGap = (int) Math.round(v),
                    () -> c.crosshairGap + " px"));
            rows.add(RowItem.slider("Thickness", 1.0, 3.0, 1.0, () -> c.crosshairThickness,
                    v -> c.crosshairThickness = (int) Math.round(v),
                    () -> c.crosshairThickness + " px"));
            rows.add(RowItem.toggle("Outline", () -> c.crosshairOutline, v -> { c.crosshairOutline = v; c.save(); }));
            rows.add(RowItem.toggle("Target Red", () -> c.crosshairTargetColor, v -> { c.crosshairTargetColor = v; c.save(); }));
            rows.add(RowItem.toggle("Dynamic Gap", () -> c.crosshairDynamic, v -> { c.crosshairDynamic = v; c.save(); }));
            rows.add(RowItem.cycle("Color",
                    () -> colorName(c.crosshairColor),
                    () -> { c.crosshairColor = cycleColor(c.crosshairColor, 1); c.save(); },
                    () -> { c.crosshairColor = cycleColor(c.crosshairColor, -1); c.save(); },
                    () -> c.crosshairColor));
        } else if ("zoom".equals(extId)) {
            rows.add(RowItem.slider("Zoom FOV", 0.10, 0.80, 0.05, () -> c.zoomFactor,
                    v -> c.zoomFactor = Math.round(v * 20.0) / 20.0,
                    () -> Math.round(c.zoomFactor * 100.0) + "%"));
                rows.add(RowItem.toggle("Smart Zoom", () -> c.smartZoom, v -> { c.smartZoom = v; c.save(); }));
        } else if ("motion_blur".equals(extId)) {
            rows.add(RowItem.slider("Strength", 0.15, 0.90, 0.05, () -> c.motionBlurAmount,
                    v -> c.motionBlurAmount = (float) (Math.round(v * 20.0) / 20.0),
                    () -> Math.round(c.motionBlurAmount * 100.0f) + "%"));
        } else if ("scoreboard".equals(extId)) {
            rows.add(RowItem.toggle("Custom Style", () -> c.customScoreboard, v -> { c.customScoreboard = v; c.save(); }));
            rows.add(RowItem.toggle("Hide Numbers", () -> c.scoreboardHideNumbers, v -> { c.scoreboardHideNumbers = v; c.save(); }));
            rows.add(RowItem.cycle("Accent Color",
                    () -> colorName(c.accentColor),
                    () -> { c.accentColor = cycleColor(c.accentColor, 1); c.save(); },
                    () -> { c.accentColor = cycleColor(c.accentColor, -1); c.save(); },
                    () -> c.accentColor));
            rows.add(RowItem.toggle("Top Border", () -> c.hudBorderTop, v -> { c.hudBorderTop = v; c.save(); }));
            rows.add(RowItem.toggle("Left Border", () -> c.hudBorderLeft, v -> { c.hudBorderLeft = v; c.save(); }));
            rows.add(RowItem.toggle("Right Border", () -> c.hudBorderRight, v -> { c.hudBorderRight = v; c.save(); }));
        } else if ("uhc_overlay".equals(extId)) {
            rows.add(RowItem.slider("Item Scale", 1.25, 4.00, 0.25, () -> c.uhcScale,
                    v -> c.uhcScale = (float) (Math.round(v * 4.0) / 4.0),
                    () -> String.format(Locale.ROOT, "%.2fx", c.uhcScale)));
            rows.add(RowItem.toggle("Apples & Heads", () -> c.uhcApplesHeads, v -> { c.uhcApplesHeads = v; c.save(); }));
            rows.add(RowItem.toggle("Gold & Diamonds", () -> c.uhcGoldDiamonds, v -> { c.uhcGoldDiamonds = v; c.save(); }));
            rows.add(RowItem.toggle("Extra Ores", () -> c.uhcOresExtra, v -> { c.uhcOresExtra = v; c.save(); }));
            rows.add(RowItem.toggle("PvP Gear & Pearls", () -> c.uhcPvpGear, v -> { c.uhcPvpGear = v; c.save(); }));
            rows.add(RowItem.toggle("All Items", () -> c.uhcAllItems, v -> { c.uhcAllItems = v; c.save(); }));
        } else if ("block_outline".equals(extId)) {
            rows.add(RowItem.toggle("Rainbow", () -> c.blockOutlineRainbow, v -> { c.blockOutlineRainbow = v; c.save(); }));
            rows.add(RowItem.slider("Rainbow Speed", 0.25, 3.00, 0.25, () -> c.blockOutlineRainbowSpeed,
                    v -> c.blockOutlineRainbowSpeed = (float) (Math.round(v * 4.0) / 4.0),
                    () -> String.format(Locale.ROOT, "%.2fx", c.blockOutlineRainbowSpeed)));
            rows.add(RowItem.cycle("Color",
                    () -> c.blockOutlineRainbow ? "Rainbow" : colorName(c.blockOutlineColor),
                    () -> { c.blockOutlineRainbow = false; c.blockOutlineColor = cycleColor(c.blockOutlineColor, 1); c.save(); },
                    () -> { c.blockOutlineRainbow = false; c.blockOutlineColor = cycleColor(c.blockOutlineColor, -1); c.save(); },
                    () -> KpeClient.getBlockOutlineRgb()));
            rows.add(RowItem.slider("Opacity", 0.20, 1.00, 0.05, () -> c.blockOutlineAlpha,
                    v -> c.blockOutlineAlpha = (float) (Math.round(v * 20.0) / 20.0),
                    () -> Math.round(c.blockOutlineAlpha * 100.0f) + "%"));
        } else if ("keystrokes".equals(extId)) {
            rows.add(RowItem.cycle("Mode",
                    () -> c.keystrokesMode == 1 ? "Full Keyboard" : "Current",
                    () -> { c.keystrokesMode = (c.keystrokesMode + 1) % 2; c.save(); },
                    () -> { c.keystrokesMode = (c.keystrokesMode + 1) % 2; c.save(); },
                    null));
            rows.add(RowItem.slider("Scale", 0.50, 2.00, 0.05, () -> c.keystrokesScale,
                    v -> c.keystrokesScale = (float) (Math.round(v * 20.0) / 20.0),
                    () -> String.format(Locale.ROOT, "%.2fx", c.keystrokesScale)));
            rows.add(RowItem.toggle("Rainbow", () -> c.keystrokesRainbow, v -> { c.keystrokesRainbow = v; c.save(); }));
            rows.add(RowItem.cycle("Color",
                    () -> c.keystrokesRainbow ? "Rainbow" : colorName(c.keystrokesColor),
                    () -> { c.keystrokesRainbow = false; c.keystrokesColor = cycleColor(c.keystrokesColor, 1); c.save(); },
                    () -> { c.keystrokesRainbow = false; c.keystrokesColor = cycleColor(c.keystrokesColor, -1); c.save(); },
                    () -> KpeClient.getKeystrokesColorRgb(0)));
        } else if ("particles".equals(extId)) {
            rows.add(RowItem.slider("Multiplier", 2.0, 6.0, 1.0, () -> c.particleMultiplierCount,
                    v -> c.particleMultiplierCount = (int) Math.round(v),
                    () -> c.particleMultiplierCount + "x"));
            rows.add(RowItem.toggle("Always Sharp", () -> c.particleAlwaysSharp, v -> { c.particleAlwaysSharp = v; c.save(); }));
        } else {
            rows.add(RowItem.cycle("Accent Color",
                    () -> colorName(c.accentColor),
                    () -> { c.accentColor = cycleColor(c.accentColor, 1); c.save(); },
                    () -> { c.accentColor = cycleColor(c.accentColor, -1); c.save(); },
                    () -> c.accentColor));
            rows.add(RowItem.toggle("Top Border", () -> c.hudBorderTop, v -> { c.hudBorderTop = v; c.save(); }));
            rows.add(RowItem.toggle("Left Border", () -> c.hudBorderLeft, v -> { c.hudBorderLeft = v; c.save(); }));
            rows.add(RowItem.toggle("Right Border", () -> c.hudBorderRight, v -> { c.hudBorderRight = v; c.save(); }));
        }

        boolean hasCustomUhc = "uhc_overlay".equals(extId);
        int extraH = hasCustomUhc ? 36 : 0;
        panelW = Math.max(240, Math.min(380, this.width - 16));
        rowStep = (rows.size() > 6 || (hasCustomUhc && rows.size() >= 6)) ? 24 : (rows.size() > 4 ? 28 : 34);
        panelH = Math.min(this.height - 8, 92 + rows.size() * rowStep + extraH);
        panelX = (this.width - panelW) / 2;
        panelY = Math.max(4, (this.height - panelH) / 2);
        listTop = panelY + 46;
        listBottom = panelY + panelH - 36 - extraH;
        int contentH = rows.size() * rowStep;
        int viewH = Math.max(rowStep, listBottom - listTop);
        maxScroll = Math.max(0, contentH - viewH);
        if (scrollOffset > maxScroll) scrollOffset = maxScroll;
        if (scrollOffset < 0) scrollOffset = 0;

        customItemsBox = null;
        if (hasCustomUhc) {
            customBoxX = panelX + 14;
            customBoxY = panelY + 50 + rows.size() * rowStep + 12;
            customBoxW = panelW - 86;
            customBoxH = 20;
            customItemsBox = new EditBox(this.font, customBoxX + 6, customBoxY + 6, customBoxW - 12, 12, new TextComponent("Custom Items"));
            customItemsBox.setBordered(false);
            customItemsBox.setMaxLength(512);
            customItemsBox.setTextColor(0xFFFFFFFF);
            customItemsBox.setValue(c.uhcCustomItems != null ? c.uhcCustomItems : "");
            customItemsBox.setResponder(text -> c.uhcCustomItems = text != null ? text : "");
            this.addWidget(customItemsBox);
            buttons.add(new GlassButton("+ Held", customBoxX + customBoxW + 6, customBoxY, 52, 20, 0, this::addHeldUhcItem));
        }

        buttons.add(new GlassButton("X", panelX + panelW - 30, panelY + 10, 20, 20, 2, this::onClose));
        buttons.add(new GlassButton("Done", panelX + panelW - 76, panelY + panelH - 30, 64, 20, 1, this::onClose));
    }

    private void addHeldUhcItem() {
        if (this.minecraft == null || this.minecraft.player == null) return;
        if (this.minecraft.player.getMainHandItem().isEmpty()) return;
        String id = KpeClient.getItemRegistryId(this.minecraft.player.getMainHandItem().getItem());
        if (id == null || id.isEmpty()) return;
        String cur = KpeClient.config.uhcCustomItems != null ? KpeClient.config.uhcCustomItems.trim() : "";
        for (String tok : cur.split("[,;\\s]+")) {
            String t = tok.trim().toLowerCase(Locale.ROOT);
            if (t.startsWith("minecraft:")) t = t.substring("minecraft:".length());
            if (t.equals(id.toLowerCase(Locale.ROOT))) return;
        }
        String next = cur.isEmpty() ? id : (cur + ", " + id);
        KpeClient.config.uhcCustomItems = next;
        if (customItemsBox != null) customItemsBox.setValue(next);
        KpeClient.config.save();
    }

    private int sliderTrackW() { return Math.max(64, Math.min(112, panelW - 210)); }
    private int sliderTrackX() { return panelX + panelW - sliderTrackW() - 56; }
    private int toggleX() { return panelX + panelW - 52; }
    private int cycleW() { return Math.max(84, Math.min(114, panelW - 150)); }
    private int cycleX() { return panelX + panelW - cycleW() - 14; }

    private void updateSliderFromMouse(RowItem row, double mouseX) {
        int tx = sliderTrackX();
        int tw = sliderTrackW();
        double ratio = Math.max(0.0, Math.min(1.0, (mouseX - tx) / (double) tw));
        double raw = row.min + ratio * (row.max - row.min);
        double stepped = row.min + Math.round((raw - row.min) / row.step) * row.step;
        double clamped = Math.max(row.min, Math.min(row.max, stepped));
        if (Math.abs(clamped - row.doubleGetter.get()) < 1e-6) return;
        row.doubleSetter.set(clamped);
    }

    private static int cycleColor(int current, int dir) {
        int idx = 0;
        for (int i = 0; i < PALETTE.length; i++) if (PALETTE[i] == current) { idx = i; break; }
        idx = (idx + dir + PALETTE.length) % PALETTE.length;
        return PALETTE[idx];
    }

    private static String colorName(int color) {
        for (int i = 0; i < PALETTE.length; i++) if (PALETTE[i] == color) return PALETTE_NAMES[i];
        return "Custom";
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (maxScroll > 0) {
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) Math.round(delta * rowStep)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (customItemsBox != null) {
            boolean inBox = mouseX >= customBoxX && mouseX <= customBoxX + customBoxW
                    && mouseY >= customBoxY && mouseY <= customBoxY + customBoxH;
            if (!inBox) customItemsBox.setFocus(false);
        }
        if (button == 0) {
            for (GlassButton btn : buttons) {
                if (btn.contains(mouseX, mouseY)) {
                    btn.action.run();
                    return true;
                }
            }
        }
        int ry = listTop - scrollOffset;
        for (RowItem row : rows) {
            if (ry >= listTop - 2 && ry + 20 <= listBottom + 2 && mouseY >= ry && mouseY <= ry + 20) {
                if (row.kind == RowKind.SLIDER && button == 0) {
                    int tx = sliderTrackX();
                    int tw = sliderTrackW();
                    if (mouseX >= tx - 6 && mouseX <= tx + tw + 6) {
                        draggingSlider = row;
                        updateSliderFromMouse(row, mouseX);
                        return true;
                    }
                } else if (row.kind == RowKind.TOGGLE && button == 0) {
                    int tx = toggleX();
                    if (mouseX >= tx - 4 && mouseX <= tx + 42) {
                        row.boolSetter.set(!row.boolGetter.get());
                        return true;
                    }
                } else if (row.kind == RowKind.CYCLE && (button == 0 || button == 1)) {
                    int cx = cycleX();
                    int cw = cycleW();
                    if (mouseX >= cx && mouseX <= cx + cw) {
                        if (button == 1) row.prev.run();
                        else row.next.run();
                        return true;
                    }
                }
            }
            ry += rowStep;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingSlider != null && button == 0) {
            updateSliderFromMouse(draggingSlider, mouseX);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingSlider != null && button == 0) {
            draggingSlider = null;
            KpeClient.config.save();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void render(PoseStack m, int mouseX, int mouseY, float partialTick) {
        fill(m, 0, 0, this.width, this.height, BACKDROP);
        KpeUiDraw.drawSoftShadow(m, panelX, panelY, panelW, panelH, 10);
        drawRoundedRect(m, panelX, panelY, panelW, panelH, 10, PANEL_BG);
        drawRoundedTop(m, panelX, panelY, panelW, 38, 10, HEADER_BG);
        fill(m, panelX + 10, panelY, panelX + panelW - 10, panelY + 2, ACCENT);
        fill(m, panelX, panelY + 38, panelX + panelW, panelY + 39, 0x33FFFFFF);
        drawRoundedBorder(m, panelX, panelY, panelW, panelH, 10, BORDER);

        this.font.drawShadow(m, extTitle + " Options", panelX + 14, panelY + 15, 0xFFFFFFFF);
        if ("crosshair".equals(extId)) {
            int pvX = panelX + panelW - 70;
            int pvY = panelY + 8;
            drawRoundedRect(m, pvX, pvY, 34, 22, 4, 0xCC020617);
            drawRoundedBorder(m, pvX, pvY, 34, 22, 4, 0x44FFFFFF);
            KpeHudRenderer.drawCrosshairAt(m, pvX + 17, pvY + 11, KpeClient.config, false, 0);
        } else if ("block_outline".equals(extId)) {
            int pvX = panelX + panelW - 70;
            int pvY = panelY + 8;
            drawRoundedRect(m, pvX, pvY, 34, 22, 4, 0xCC020617);
            drawRoundedBorder(m, pvX, pvY, 34, 22, 4, 0x44FFFFFF);
            int col = KpeClient.getBlockOutlineArgb();
            int bx = pvX + 11, by = pvY + 5, bs = 12;
            fill(m, bx, by, bx + bs, by + 1, col);
            fill(m, bx, by + bs - 1, bx + bs, by + bs, col);
            fill(m, bx, by, bx + 1, by + bs, col);
            fill(m, bx + bs - 1, by, bx + bs, by + bs, col);
        }

        int ry = listTop - scrollOffset;
        for (RowItem row : rows) {
            if (ry < listTop - 2 || ry + 20 > listBottom + 2) {
                ry += rowStep;
                continue;
            }
            this.font.drawShadow(m, row.label, panelX + 14, ry + 6, 0xFFCBD5E1);
            if (row.kind == RowKind.SLIDER) {
                int tx = sliderTrackX();
                int tw = sliderTrackW();
                int ty = ry + 7;
                double val = row.doubleGetter.get();
                double ratio = Math.max(0.0, Math.min(1.0, (val - row.min) / Math.max(0.0001, row.max - row.min)));
                int fillW = (int) Math.round(ratio * tw);
                boolean hov = draggingSlider == row || (mouseX >= tx - 6 && mouseX <= tx + tw + 6 && mouseY >= ry && mouseY <= ry + 20);

                drawRoundedRect(m, tx, ty, tw, 6, 3, TRACK_BG);
                drawRoundedBorder(m, tx, ty, tw, 6, 3, hov ? 0x66FFFFFF : 0x33FFFFFF);
                if (fillW >= 4) {
                    drawRoundedRect(m, tx, ty, fillW, 6, 3, hov ? ACCENT_HOVER : ACCENT);
                } else if (fillW > 0) {
                    fill(m, tx, ty + 1, tx + fillW, ty + 5, hov ? ACCENT_HOVER : ACCENT);
                }
                int knobX = tx + Math.max(0, Math.min(tw - 10, fillW - 5));
                int knobY = ry + 4;
                drawRoundedRect(m, knobX, knobY, 10, 12, 4, 0xFFFFFFFF);
                drawRoundedBorder(m, knobX, knobY, 10, 12, 4, hov ? ACCENT : 0x883B82F6);

                String valStr = row.value.get();
                this.font.drawShadow(m, valStr, panelX + panelW - 14 - this.font.width(valStr), ry + 6, 0xFF93C5FD);
            } else if (row.kind == RowKind.TOGGLE) {
                boolean on = row.boolGetter.get();
                int tx = toggleX();
                int ty = ry + 2;
                boolean hov = mouseX >= tx - 2 && mouseX <= tx + 40 && mouseY >= ry && mouseY <= ry + 20;
                int bg = on ? (hov ? TOGGLE_ON_HOV : TOGGLE_ON) : (hov ? BTN_HOVER : BTN_BG);
                drawRoundedRect(m, tx, ty, 38, 16, 8, bg);
                drawRoundedBorder(m, tx, ty, 38, 16, 8, on ? 0x66FFFFFF : (hov ? ACCENT : 0x44FFFFFF));
                int knobX = on ? tx + 24 : tx + 2;
                drawRoundedRect(m, knobX, ty + 2, 12, 12, 6, on ? 0xFFFFFFFF : 0xFFCBD5E1);
            } else if (row.kind == RowKind.CYCLE) {
                int cx = cycleX();
                int cw = cycleW();
                boolean hov = mouseX >= cx && mouseX <= cx + cw && mouseY >= ry && mouseY <= ry + 20;
                drawRoundedRect(m, cx, ry + 1, cw, 18, 6, hov ? BTN_HOVER : BTN_BG);
                drawRoundedBorder(m, cx, ry + 1, cw, 18, 6, hov ? ACCENT : 0x44FFFFFF);
                fill(m, cx + 4, ry + 2, cx + cw - 4, ry + 3, GLASS_HIGHLIGHT);
                if (row.swatchGetter != null) {
                    int swCol = row.swatchGetter.get();
                    drawRoundedRect(m, cx + 7, ry + 6, 8, 8, 3, swCol);
                    drawRoundedBorder(m, cx + 7, ry + 6, 8, 8, 3, 0x66FFFFFF);
                    drawCenteredString(m, this.font, row.value.get(), cx + cw / 2 + 5, ry + 6, 0xFFFFFFFF);
                } else {
                    drawCenteredString(m, this.font, row.value.get(), cx + cw / 2, ry + 6, 0xFFFFFFFF);
                }
            }
            ry += rowStep;
        }

        if (maxScroll > 0) {
            int trackH = Math.max(20, listBottom - listTop);
            int sbX = panelX + panelW - 7;
            drawRoundedRect(m, sbX, listTop, 3, trackH, 1, 0x33FFFFFF);
            int thumbH = Math.max(18, (int) Math.round(trackH * (trackH / (double) (trackH + maxScroll))));
            int thumbY = listTop + (int) Math.round((trackH - thumbH) * (scrollOffset / (double) maxScroll));
            drawRoundedRect(m, sbX, thumbY, 3, thumbH, 1, ACCENT);
        }

        if (customItemsBox != null) {
            this.font.drawShadow(m, "Custom Items (IDs, comma-separated)", customBoxX, customBoxY - 11, 0xFF94A3B8);
            boolean focused = customItemsBox.isFocused();
            drawRoundedRect(m, customBoxX, customBoxY, customBoxW, customBoxH, 6, 0x8C06090F);
            drawRoundedBorder(m, customBoxX, customBoxY, customBoxW, customBoxH, 6, focused ? ACCENT : 0x44FFFFFF);
            customItemsBox.render(m, mouseX, mouseY, partialTick);
            if (customItemsBox.getValue().isEmpty() && !focused) {
                this.font.drawShadow(m, "e.g. ender_pearl, totem_of_undying", customBoxX + 6, customBoxY + 6, 0xFF64748B);
            }
        }

        for (GlassButton btn : buttons) {
            boolean hov = btn.contains(mouseX, mouseY);
            int bg = btn.style == 2 ? (hov ? 0xEEE11D48 : 0x661E293B)
                    : (btn.style == 1 ? (hov ? BTN_PRIMARY_HOVER : BTN_PRIMARY) : (hov ? BTN_HOVER : BTN_BG));
            int bd = btn.style == 2 ? (hov ? 0xFFFF8FA3 : 0x44FFFFFF)
                    : (btn.style == 1 ? (hov ? 0xAAFFFFFF : 0x6693C5FD) : (hov ? ACCENT : 0x44FFFFFF));
            int radius = btn.style == 2 ? (btn.w / 2) : 6;
            drawRoundedRect(m, btn.x, btn.y, btn.w, btn.h, radius, bg);
            drawRoundedBorder(m, btn.x, btn.y, btn.w, btn.h, radius, bd);
            if (btn.style == 2) {
                KpeUiDraw.drawCloseIcon(m, btn.x, btn.y, btn.w, btn.h, hov ? 0xFFFFFFFF : 0xFFE2E8F0);
            } else {
                fill(m, btn.x + 4, btn.y + 1, btn.x + btn.w - 4, btn.y + 2, GLASS_HIGHLIGHT);
                drawCenteredString(m, this.font, btn.label, btn.x + btn.w / 2, btn.y + (btn.h - 8) / 2, 0xFFFFFFFF);
            }
        }

        super.render(m, mouseX, mouseY, partialTick);
    }

    private static void drawRoundedRect(PoseStack m, int x, int y, int w, int h, int r, int color) {
        KpeUiDraw.drawRoundedRect(m, x, y, w, h, r, color);
    }

    private static void drawRoundedTop(PoseStack m, int x, int y, int w, int h, int r, int color) {
        KpeUiDraw.drawRoundedTop(m, x, y, w, h, r, color);
    }

    private static void drawRoundedBorder(PoseStack m, int x, int y, int w, int h, int r, int color) {
        KpeUiDraw.drawRoundedBorder(m, x, y, w, h, r, color);
    }

    @Override
    public void onClose() {
        KpeClient.config.save();
        if (this.minecraft != null) this.minecraft.setScreen(parent);
    }

    private enum RowKind { SLIDER, TOGGLE, CYCLE }
    private interface StrGetter { String get(); }
    private interface BoolGetter { boolean get(); }
    private interface BoolSetter { void set(boolean v); }
    private interface DoubleGetter { double get(); }
    private interface DoubleSetter { void set(double v); }
    private interface IntGetter { int get(); }

    private static final class RowItem {
        final RowKind kind;
        final String label;
        final StrGetter value;
        final Runnable next, prev;
        final BoolGetter boolGetter;
        final BoolSetter boolSetter;
        final DoubleGetter doubleGetter;
        final DoubleSetter doubleSetter;
        final IntGetter swatchGetter;
        final double min, max, step;

        private RowItem(RowKind kind, String label, StrGetter value, Runnable next, Runnable prev,
                        BoolGetter bg, BoolSetter bs, DoubleGetter dg, DoubleSetter ds,
                        IntGetter swatch, double min, double max, double step) {
            this.kind = kind; this.label = label; this.value = value; this.next = next; this.prev = prev;
            this.boolGetter = bg; this.boolSetter = bs; this.doubleGetter = dg; this.doubleSetter = ds;
            this.swatchGetter = swatch; this.min = min; this.max = max; this.step = step;
        }

        static RowItem slider(String label, double min, double max, double step, DoubleGetter dg, DoubleSetter ds, StrGetter fmt) {
            return new RowItem(RowKind.SLIDER, label, fmt, null, null, null, null, dg, ds, null, min, max, step);
        }

        static RowItem toggle(String label, BoolGetter bg, BoolSetter bs) {
            return new RowItem(RowKind.TOGGLE, label, null, null, null, bg, bs, null, null, null, 0, 1, 1);
        }

        static RowItem cycle(String label, StrGetter fmt, Runnable next, Runnable prev, IntGetter swatch) {
            return new RowItem(RowKind.CYCLE, label, fmt, next, prev, null, null, null, null, swatch, 0, 1, 1);
        }
    }

    private static final class GlassButton {
        final String label; final int x, y, w, h, style; final Runnable action;
        GlassButton(String label, int x, int y, int w, int h, int style, Runnable action) {
            this.label = label; this.x = x; this.y = y; this.w = w; this.h = h; this.style = style; this.action = action;
        }
        boolean contains(double mx, double my) { return mx >= x && mx <= x + w && my >= y && my <= y + h; }
    }
}
