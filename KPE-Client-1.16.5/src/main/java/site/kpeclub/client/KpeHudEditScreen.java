package site.kpeclub.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.world.scores.Objective;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public class KpeHudEditScreen extends Screen {
    private static final String[] TARGETS = new String[] {
            "FPS", "CPS", "Coords", "Ping", "Sprint", "Combo", "RAM", "Server IP", "Block Info", "TNT",
            "Keystrokes", "Armor", "Potions", "Scoreboard", "Direction", "Bossbar", "Target HUD", "Reach"
    };
    private static final int[] LEFT_PILL_ORDER = new int[] { 0, 1, 3, 4, 2, 5, 6, 17, 7, 8, 9 };

    private static final int GLASS_BG = 0xC40A0F1D;
    private static final int BTN_BG = 0x991F2937;
    private static final int BTN_HOVER = 0xCC2B3B55;
    private static final int BTN_ACTIVE = 0xCC0F766E;
    private static final int BTN_PRIMARY = 0xCC2563EB;
    private static final int BTN_PRIMARY_HOVER = 0xEE3B82F6;
    private static final int BTN_DISABLED = 0x66111827;
    private static final int BORDER = 0x55FFFFFF;
    private static final int ACCENT = 0xFF3B82F6;
    private static final int HOVER_OUTLINE = 0x8893C5FD;
    private static final int GUIDE_COLOR = 0xCC38BDF8;
    private static final int CENTER_GUIDE_COLOR = 0xCCF59E0B;
    private static final int GRID_LINE = 0x18FFFFFF;
    private static final int GRID_CENTER = 0x3838BDF8;
    private static final int GLASS_HIGHLIGHT = 0x26FFFFFF;
    private static final int SNAP_DIST = 6;
    private static final int GRID_STEP = 16;
    private static final int MAX_UNDO = 20;

    private final Screen parent;
    private final List<GlassButton> customButtons = new ArrayList<GlassButton>();
    private final Deque<HudSnapshot> undoStack = new ArrayDeque<HudSnapshot>();
    private GlassButton snapBtn;
    private GlassButton gridBtn;
    private GlassButton undoBtn;
    private int targetIndex = 0;
    private int dragTarget = 0; // 0=none, 1..TARGETS.length = targetIndex + 1
    private int dragOffsetX = 0;
    private int dragOffsetY = 0;
    private boolean dragMoved = false;
    private boolean snapEnabled = true;
    private boolean gridEnabled = false;
    private int activeGuideX = -1;
    private int activeGuideY = -1;
    private int dockX, dockY, dockW, dockH;
    private String statusText = null;
    private long statusUntil = 0L;
    private long lastNudgeTime = 0L;
    private int lastNudgeTarget = -1;

    public KpeHudEditScreen(Screen parent) {
        super(new TextComponent("Edit HUD Position"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        customButtons.clear();
        dockW = 386;
        dockH = 30;
        dockX = Math.max(4, (this.width - dockW) / 2);
        dockY = this.height - 42;
        int by = dockY + 5;
        int x = dockX + 6;

        snapBtn = new GlassButton("Snap: ON", x, by, 66, 20, 2, () -> {
            snapEnabled = !snapEnabled;
            updateDockButtons();
            showStatus("Snap " + (snapEnabled ? "ON" : "OFF"));
        });
        customButtons.add(snapBtn);
        x += 72;

        gridBtn = new GlassButton("Grid: OFF", x, by, 66, 20, 0, () -> {
            gridEnabled = !gridEnabled;
            updateDockButtons();
            showStatus("Grid " + (gridEnabled ? "ON (16px)" : "OFF"));
        });
        customButtons.add(gridBtn);
        x += 72;

        customButtons.add(new GlassButton("Tidy", x, by, 48, 20, 0, this::tidyLeftStack));
        x += 54;

        undoBtn = new GlassButton("Undo", x, by, 52, 20, 3, this::undo);
        customButtons.add(undoBtn);
        x += 58;

        customButtons.add(new GlassButton("Reset", x, by, 54, 20, 0, this::resetAll));
        x += 60;

        customButtons.add(new GlassButton("Done", x, by, 58, 20, 1, this::onClose));
        updateDockButtons();
        ensureValidTarget();
    }

    private void updateDockButtons() {
        if (snapBtn != null) {
            snapBtn.label = snapEnabled ? "Snap: ON" : "Snap: OFF";
            snapBtn.style = snapEnabled ? 2 : 0;
        }
        if (gridBtn != null) {
            gridBtn.label = gridEnabled ? "Grid: ON" : "Grid: OFF";
            gridBtn.style = gridEnabled ? 2 : 0;
        }
        if (undoBtn != null) {
            undoBtn.style = undoStack.isEmpty() ? 3 : 0;
        }
    }

    private void showStatus(String msg) {
        statusText = msg;
        statusUntil = System.currentTimeMillis() + 2200L;
    }

    private void ensureValidTarget() {
        if (!isTargetEnabled(targetIndex)) {
            for (int i = 0; i < TARGETS.length; i++) {
                if (isTargetEnabled(i)) {
                    targetIndex = i;
                    return;
                }
            }
        }
    }

    private boolean isTargetEnabled(int idx) {
        KpeConfig c = KpeClient.config;
        switch (idx) {
            case 0: return c.showFps;
            case 1: return c.showCps;
            case 2: return c.showCoords;
            case 3: return c.showPing;
            case 4: return c.toggleSprint;
            case 5: return c.showCombo;
            case 6: return c.showMemory;
            case 7: return c.showServerIp;
            case 8: return c.showBlockInfo;
            case 9: return c.tntCountdown;
            case 10: return c.showKeystrokes;
            case 11: return c.showArmorStatus;
            case 12: return c.showPotions;
            case 13: return c.showScoreboard && c.customScoreboard;
            case 14: return c.showDirection;
            case 15: return c.showBossbar;
            case 16: return c.showTargetHud;
            case 17: return c.showReach;
            default: return false;
        }
    }

    private void setTargetEnabled(int idx, boolean enabled) {
        KpeConfig c = KpeClient.config;
        switch (idx) {
            case 0: c.showFps = enabled; break;
            case 1: c.showCps = enabled; break;
            case 2: c.showCoords = enabled; break;
            case 3: c.showPing = enabled; break;
            case 4: c.toggleSprint = enabled; break;
            case 5: c.showCombo = enabled; break;
            case 6: c.showMemory = enabled; break;
            case 7: c.showServerIp = enabled; break;
            case 8: c.showBlockInfo = enabled; break;
            case 9: c.tntCountdown = enabled; break;
            case 10: c.showKeystrokes = enabled; break;
            case 11: c.showArmorStatus = enabled; break;
            case 12: c.showPotions = enabled; break;
            case 13: c.showScoreboard = enabled; break;
            case 14: c.showDirection = enabled; break;
            case 15: c.showBossbar = enabled; break;
            case 16: c.showTargetHud = enabled; break;
            case 17: c.showReach = enabled; break;
            default: break;
        }
    }

    private HudSnapshot captureSnapshot() {
        KpeConfig c = KpeClient.config;
        int[] p = new int[] {
                c.fpsX, c.fpsY, c.cpsX, c.cpsY, c.coordsX, c.coordsY, c.pingX, c.pingY,
                c.sprintX, c.sprintY, c.comboX, c.comboY, c.memoryX, c.memoryY, c.serverIpX, c.serverIpY,
                c.blockInfoX, c.blockInfoY, c.tntX, c.tntY, c.keystrokesX, c.keystrokesY, c.armorX, c.armorY,
                c.potionsX, c.potionsY, c.scoreboardX, c.scoreboardY, c.directionX, c.directionY,
                c.bossbarX, c.bossbarY, c.targetHudX, c.targetHudY, c.reachX, c.reachY
        };
        boolean[] en = new boolean[TARGETS.length];
        for (int i = 0; i < TARGETS.length; i++) en[i] = isTargetEnabled(i);
        return new HudSnapshot(p, en);
    }

    private void pushUndo() {
        undoStack.push(captureSnapshot());
        while (undoStack.size() > MAX_UNDO) {
            undoStack.removeLast();
        }
        updateDockButtons();
    }

    private void undo() {
        if (undoStack.isEmpty()) return;
        HudSnapshot snap = undoStack.pop();
        KpeConfig c = KpeClient.config;
        int[] p = snap.pos;
        c.fpsX = p[0]; c.fpsY = p[1];
        c.cpsX = p[2]; c.cpsY = p[3];
        c.coordsX = p[4]; c.coordsY = p[5];
        c.pingX = p[6]; c.pingY = p[7];
        c.sprintX = p[8]; c.sprintY = p[9];
        c.comboX = p[10]; c.comboY = p[11];
        c.memoryX = p[12]; c.memoryY = p[13];
        c.serverIpX = p[14]; c.serverIpY = p[15];
        c.blockInfoX = p[16]; c.blockInfoY = p[17];
        c.tntX = p[18]; c.tntY = p[19];
        c.keystrokesX = p[20]; c.keystrokesY = p[21];
        c.armorX = p[22]; c.armorY = p[23];
        c.potionsX = p[24]; c.potionsY = p[25];
        c.scoreboardX = p[26]; c.scoreboardY = p[27];
        c.directionX = p[28]; c.directionY = p[29];
        c.bossbarX = p[30]; c.bossbarY = p[31];
        c.targetHudX = p[32]; c.targetHudY = p[33];
        c.reachX = p[34]; c.reachY = p[35];
        for (int i = 0; i < TARGETS.length; i++) {
            setTargetEnabled(i, snap.enabled[i]);
        }
        if ("Custom".equals(c.getActiveProfile())) c.saveCustomProfileSnapshot();
        c.save();
        ensureValidTarget();
        updateDockButtons();
        showStatus("Undid last HUD change");
    }

    private static boolean hit(double mx, double my, int x, int y, int w, int h) {
        return mx >= x - 4 && mx <= x + w + 4 && my >= y - 4 && my <= y + h + 4;
    }

    private int clampX(int x, int w) { return Math.max(0, Math.min(Math.max(0, this.width - w), x)); }
    private int clampY(int y, int h) { return Math.max(0, Math.min(Math.max(0, this.height - h), y)); }

    private int[] widgetBounds(int idx) {
        KpeConfig c = KpeClient.config;
        if (idx >= 0 && idx <= 9) {
            int w = Math.max(24, KpeHudRenderer.widgetW[idx]);
            int h = Math.max(14, KpeHudRenderer.widgetH[idx]);
            return new int[] { KpeHudRenderer.widgetX[idx], KpeHudRenderer.widgetY[idx], w, h };
        }
        if (idx == 10) return new int[] { clampX(c.keystrokesX, KpeHudRenderer.lastKeyW), clampY(c.keystrokesY, KpeHudRenderer.lastKeyH), KpeHudRenderer.lastKeyW, KpeHudRenderer.lastKeyH };
        if (idx == 11) return new int[] { clampX(c.armorX, KpeHudRenderer.lastArmorW), clampY(c.armorY, KpeHudRenderer.lastArmorH), KpeHudRenderer.lastArmorW, KpeHudRenderer.lastArmorH };
        if (idx == 12) return new int[] { clampX(c.potionsX, KpeHudRenderer.lastPotW), clampY(c.potionsY, KpeHudRenderer.lastPotH), KpeHudRenderer.lastPotW, KpeHudRenderer.lastPotH };
        if (idx == 13) return new int[] { KpeHudRenderer.lastScoreboardX, KpeHudRenderer.lastScoreboardY, KpeHudRenderer.lastScoreboardW, KpeHudRenderer.lastScoreboardH };
        if (idx == 14) return new int[] { KpeHudRenderer.lastDirX, KpeHudRenderer.lastDirY, KpeHudRenderer.lastDirW, KpeHudRenderer.lastDirH };
        if (idx == 16) return new int[] { KpeHudRenderer.lastTargetX, KpeHudRenderer.lastTargetY, Math.max(100, KpeHudRenderer.lastTargetW), Math.max(30, KpeHudRenderer.lastTargetH) };
        if (idx == 17) return new int[] { KpeHudRenderer.lastReachX, KpeHudRenderer.lastReachY, Math.max(40, KpeHudRenderer.lastReachW), Math.max(14, KpeHudRenderer.lastReachH) };
        int bx = c.bossbarX >= 0 ? clampX(c.bossbarX, 182) : (this.width - 182) / 2;
        int by = c.bossbarY >= 0 ? clampY(c.bossbarY, 19) : 3;
        return new int[] { bx, by, 182, 19 };
    }

    private void setPos(int idx, int cx, int cy) {
        KpeConfig c = KpeClient.config;
        switch (idx) {
            case 0: c.fpsX = cx; c.fpsY = cy; break;
            case 1: c.cpsX = cx; c.cpsY = cy; break;
            case 2: c.coordsX = cx; c.coordsY = cy; break;
            case 3: c.pingX = cx; c.pingY = cy; break;
            case 4: c.sprintX = cx; c.sprintY = cy; break;
            case 5: c.comboX = cx; c.comboY = cy; break;
            case 6: c.memoryX = cx; c.memoryY = cy; break;
            case 7: c.serverIpX = cx; c.serverIpY = cy; break;
            case 8: c.blockInfoX = cx; c.blockInfoY = cy; break;
            case 9: c.tntX = cx; c.tntY = cy; break;
            case 10: c.keystrokesX = cx; c.keystrokesY = cy; break;
            case 11: c.armorX = cx; c.armorY = cy; break;
            case 12: c.potionsX = cx; c.potionsY = cy; break;
            case 13: c.scoreboardX = cx; c.scoreboardY = cy; break;
            case 14: c.directionX = cx; c.directionY = cy; break;
            case 15: c.bossbarX = cx; c.bossbarY = cy; break;
            case 16: c.targetHudX = cx; c.targetHudY = cy; break;
            case 17: c.reachX = cx; c.reachY = cy; break;
            default: break;
        }
    }

    private void tidyLeftStack() {
        pushUndo();
        int colX = 6;
        int curY = 6;
        int maxY = Math.max(80, this.height - 76);
        int count = 0;
        for (int idx : LEFT_PILL_ORDER) {
            if (!isTargetEnabled(idx)) continue;
            int[] b = widgetBounds(idx);
            int stepH = Math.max(18, b[3] + 3);
            if (curY + stepH > maxY) {
                colX += 116;
                curY = 6;
            }
            setPos(idx, clampX(colX, b[2]), clampY(curY, b[3]));
            curY += stepH;
            count++;
        }
        KpeClient.config.save();
        showStatus("Tidied " + count + " HUD pills");
    }

    private void centerSelectedHorizontal() {
        if (!isTargetEnabled(targetIndex)) return;
        pushUndo();
        int[] b = widgetBounds(targetIndex);
        int cx = clampX((this.width - b[2]) / 2, b[2]);
        setPos(targetIndex, cx, b[1]);
        KpeClient.config.save();
        showStatus("Centered " + TARGETS[targetIndex]);
    }

    private void hideWidget(int idx) {
        if (!isTargetEnabled(idx)) return;
        pushUndo();
        setTargetEnabled(idx, false);
        if ("Custom".equals(KpeClient.config.getActiveProfile())) KpeClient.config.saveCustomProfileSnapshot();
        KpeClient.config.save();
        dragTarget = 0;
        activeGuideX = -1;
        activeGuideY = -1;
        ensureValidTarget();
        showStatus("Hid " + TARGETS[idx] + " • Ctrl+Z to undo");
    }

    private void cycleTarget(int dir) {
        for (int step = 1; step <= TARGETS.length; step++) {
            int next = (targetIndex + dir * step + TARGETS.length) % TARGETS.length;
            if (isTargetEnabled(next)) {
                targetIndex = next;
                return;
            }
        }
    }

    private void resetSingle(int idx) {
        pushUndo();
        dragTarget = 0;
        activeGuideX = -1;
        activeGuideY = -1;
        KpeConfig c = KpeClient.config;
        switch (idx) {
            case 0: c.fpsX = 6; c.fpsY = 6; break;
            case 1: c.cpsX = 6; c.cpsY = 26; break;
            case 2: c.coordsX = 6; c.coordsY = 86; break;
            case 3: c.pingX = 6; c.pingY = 46; break;
            case 4: c.sprintX = 6; c.sprintY = 66; break;
            case 5: c.comboX = 6; c.comboY = 106; break;
            case 6: c.memoryX = 6; c.memoryY = 126; break;
            case 7: c.serverIpX = 6; c.serverIpY = 166; break;
            case 8: c.blockInfoX = 6; c.blockInfoY = 186; break;
            case 9: c.tntX = 6; c.tntY = 206; break;
            case 10: c.keystrokesX = 6; c.keystrokesY = 228; break;
            case 11: c.armorX = 146; c.armorY = 6; break;
            case 12: c.potionsX = 146; c.potionsY = 88; break;
            case 13: c.scoreboardX = -1; c.scoreboardY = -1; break;
            case 14: c.directionX = -1; c.directionY = 6; break;
            case 15: c.bossbarX = -1; c.bossbarY = -1; break;
            case 16: c.targetHudX = -1; c.targetHudY = -1; break;
            case 17: c.reachX = 6; c.reachY = 146; break;
            default: break;
        }
        c.save();
        showStatus("Reset " + TARGETS[idx]);
    }

    private void resetAll() {
        pushUndo();
        dragTarget = 0;
        activeGuideX = -1;
        activeGuideY = -1;
        KpeConfig c = KpeClient.config;
        c.fpsX = 6; c.fpsY = 6;
        c.cpsX = 6; c.cpsY = 26;
        c.pingX = 6; c.pingY = 46;
        c.sprintX = 6; c.sprintY = 66;
        c.coordsX = 6; c.coordsY = 86;
        c.comboX = 6; c.comboY = 106;
        c.memoryX = 6; c.memoryY = 126;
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
        c.reachX = 6; c.reachY = 146;
        c.save();
        showStatus("Reset all HUD positions");
    }

    private void moveTo(int idx, int x, int y) {
        int[] b = widgetBounds(idx);
        setPos(idx, clampX(x, b[2]), clampY(y, b[3]));
        KpeClient.config.save();
    }

    private void nudge(int dx, int dy) {
        if (!isTargetEnabled(targetIndex)) return;
        long now = System.currentTimeMillis();
        if (targetIndex != lastNudgeTarget || (now - lastNudgeTime) > 650L) {
            pushUndo();
        }
        lastNudgeTarget = targetIndex;
        lastNudgeTime = now;
        int[] b = widgetBounds(targetIndex);
        moveTo(targetIndex, b[0] + dx, b[1] + dy);
    }

    private int[] applySnap(int idx, int nx, int ny, int w, int h) {
        activeGuideX = -1;
        activeGuideY = -1;
        int x = clampX(nx, w);
        int y = clampY(ny, h);
        if (!snapEnabled) return new int[] { x, y };

        int bestDx = SNAP_DIST + 1;
        int bestDy = SNAP_DIST + 1;
        int snapX = x, snapY = y;

        int[] xTargets = new int[] { 6, (this.width - w) / 2, Math.max(0, this.width - w - 6) };
        int[] xGuides = new int[] { 6, this.width / 2, this.width - 6 };
        for (int i = 0; i < xTargets.length; i++) {
            int d = Math.abs(x - xTargets[i]);
            if (d < bestDx) { bestDx = d; snapX = xTargets[i]; activeGuideX = xGuides[i]; }
        }
        int[] yTargets = new int[] { 6, (this.height - h) / 2, Math.max(0, this.height - h - 6) };
        int[] yGuides = new int[] { 6, this.height / 2, this.height - 6 };
        for (int i = 0; i < yTargets.length; i++) {
            int d = Math.abs(y - yTargets[i]);
            if (d < bestDy) { bestDy = d; snapY = yTargets[i]; activeGuideY = yGuides[i]; }
        }

        int myCx = x + w / 2;
        int myCy = y + h / 2;
        for (int other = 0; other < TARGETS.length; other++) {
            if (other == idx || !isTargetEnabled(other)) continue;
            int[] ob = widgetBounds(other);
            int dL = Math.abs(x - ob[0]);
            if (dL < bestDx) { bestDx = dL; snapX = ob[0]; activeGuideX = ob[0]; }
            int dR = Math.abs((x + w) - (ob[0] + ob[2]));
            if (dR < bestDx) { bestDx = dR; snapX = ob[0] + ob[2] - w; activeGuideX = ob[0] + ob[2]; }
            int oCx = ob[0] + ob[2] / 2;
            int dCx = Math.abs(myCx - oCx);
            if (dCx < bestDx) { bestDx = dCx; snapX = oCx - w / 2; activeGuideX = oCx; }
            int dAfterX = Math.abs(x - (ob[0] + ob[2] + 4));
            if (dAfterX < bestDx) { bestDx = dAfterX; snapX = ob[0] + ob[2] + 4; activeGuideX = ob[0] + ob[2] + 4; }

            int dT = Math.abs(y - ob[1]);
            if (dT < bestDy) { bestDy = dT; snapY = ob[1]; activeGuideY = ob[1]; }
            int dB = Math.abs((y + h) - (ob[1] + ob[3]));
            if (dB < bestDy) { bestDy = dB; snapY = ob[1] + ob[3] - h; activeGuideY = ob[1] + ob[3]; }
            int oCy = ob[1] + ob[3] / 2;
            int dCy = Math.abs(myCy - oCy);
            if (dCy < bestDy) { bestDy = dCy; snapY = oCy - h / 2; activeGuideY = oCy; }
            int dBelow = Math.abs(y - (ob[1] + ob[3] + 3));
            if (dBelow < bestDy) { bestDy = dBelow; snapY = ob[1] + ob[3] + 3; activeGuideY = ob[1] + ob[3] + 3; }
            int dAbove = Math.abs((y + h + 3) - ob[1]);
            if (dAbove < bestDy) { bestDy = dAbove; snapY = ob[1] - h - 3; activeGuideY = ob[1] - 3; }
        }

        if (gridEnabled) {
            if (activeGuideX < 0) {
                int gx = Math.round((float) x / GRID_STEP) * GRID_STEP;
                if (Math.abs(x - gx) <= 4) { snapX = gx; activeGuideX = gx; }
            }
            if (activeGuideY < 0) {
                int gy = Math.round((float) y / GRID_STEP) * GRID_STEP;
                if (Math.abs(y - gy) <= 4) { snapY = gy; activeGuideY = gy; }
            }
        }

        return new int[] { clampX(snapX, w), clampY(snapY, h) };
    }

    private int hitWidgetAt(double mx, double my) {
        for (int idx = TARGETS.length - 1; idx >= 0; idx--) {
            if (!isTargetEnabled(idx)) continue;
            int[] b = widgetBounds(idx);
            if (hit(mx, my, b[0], b[1], b[2], b[3])) return idx;
        }
        return -1;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        if (ctrl && keyCode == GLFW.GLFW_KEY_Z) { undo(); return true; }
        int step = shift ? 1 : 4;
        if (keyCode == GLFW.GLFW_KEY_LEFT) { nudge(-step, 0); return true; }
        if (keyCode == GLFW.GLFW_KEY_RIGHT) { nudge(step, 0); return true; }
        if (keyCode == GLFW.GLFW_KEY_UP) { nudge(0, -step); return true; }
        if (keyCode == GLFW.GLFW_KEY_DOWN) { nudge(0, step); return true; }
        if (keyCode == GLFW.GLFW_KEY_TAB) { cycleTarget(shift ? -1 : 1); return true; }
        if (keyCode == GLFW.GLFW_KEY_C) { centerSelectedHorizontal(); return true; }
        if (keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) { hideWidget(targetIndex); return true; }
        if (keyCode == GLFW.GLFW_KEY_G) { gridEnabled = !gridEnabled; updateDockButtons(); showStatus("Grid " + (gridEnabled ? "ON (16px)" : "OFF")); return true; }
        if (keyCode == GLFW.GLFW_KEY_S) { snapEnabled = !snapEnabled; updateDockButtons(); showStatus("Snap " + (snapEnabled ? "ON" : "OFF")); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (GlassButton btn : customButtons) {
                if (btn.contains(mouseX, mouseY)) {
                    if (btn.style != 3) btn.action.run();
                    return true;
                }
            }
            int hitIdx = hitWidgetAt(mouseX, mouseY);
            if (hitIdx >= 0) {
                int[] b = widgetBounds(hitIdx);
                targetIndex = hitIdx;
                dragTarget = hitIdx + 1;
                dragOffsetX = (int) mouseX - b[0];
                dragOffsetY = (int) mouseY - b[1];
                dragMoved = false;
                pushUndo();
                return true;
            }
        } else if (button == 1) {
            int hitIdx = hitWidgetAt(mouseX, mouseY);
            if (hitIdx >= 0) {
                targetIndex = hitIdx;
                resetSingle(hitIdx);
                return true;
            }
        } else if (button == 2) {
            int hitIdx = hitWidgetAt(mouseX, mouseY);
            if (hitIdx >= 0) {
                targetIndex = hitIdx;
                hideWidget(hitIdx);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragTarget != 0 && button == 0) {
            int idx = dragTarget - 1;
            int[] b = widgetBounds(idx);
            int[] pos = applySnap(idx, (int) mouseX - dragOffsetX, (int) mouseY - dragOffsetY, b[2], b[3]);
            if (pos[0] != b[0] || pos[1] != b[1]) dragMoved = true;
            setPos(idx, pos[0], pos[1]);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragTarget != 0 && button == 0) {
            if (!dragMoved && !undoStack.isEmpty()) {
                undoStack.pop();
                updateDockButtons();
            }
            dragTarget = 0;
            dragMoved = false;
            activeGuideX = -1;
            activeGuideY = -1;
            KpeClient.config.save();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void drawCornerHandles(PoseStack matrices, int x, int y, int w, int h) {
        int[][] corners = new int[][] {
                { x - 3, y - 3 },
                { x + w, y - 3 },
                { x - 3, y + h },
                { x + w, y + h }
        };
        for (int[] pt : corners) {
            fill(matrices, pt[0], pt[1], pt[0] + 4, pt[1] + 4, ACCENT);
            fill(matrices, pt[0] + 1, pt[1] + 1, pt[0] + 3, pt[1] + 3, 0xFFFFFFFF);
        }
    }

    @Override
    public void render(PoseStack matrices, int mouseX, int mouseY, float partialTick) {
        fill(matrices, 0, 0, this.width, this.height, 0x55000000);

        if (gridEnabled) {
            for (int gx = GRID_STEP; gx < this.width; gx += GRID_STEP) {
                fill(matrices, gx, 0, gx + 1, this.height, GRID_LINE);
            }
            for (int gy = GRID_STEP; gy < this.height; gy += GRID_STEP) {
                fill(matrices, 0, gy, this.width, gy + 1, GRID_LINE);
            }
            fill(matrices, this.width / 2, 0, this.width / 2 + 1, this.height, GRID_CENTER);
            fill(matrices, 0, this.height / 2, this.width, this.height / 2 + 1, GRID_CENTER);
        }

        if (dragTarget != 0) {
            if (activeGuideX >= 0) {
                int col = Math.abs(activeGuideX - this.width / 2) <= 1 ? CENTER_GUIDE_COLOR : GUIDE_COLOR;
                fill(matrices, activeGuideX, 0, activeGuideX + 1, this.height, col);
            }
            if (activeGuideY >= 0) {
                int col = Math.abs(activeGuideY - this.height / 2) <= 1 ? CENTER_GUIDE_COLOR : GUIDE_COLOR;
                fill(matrices, 0, activeGuideY, this.width, activeGuideY + 1, col);
            }
        }

        KpeConfig c = KpeClient.config;
        KpeHudRenderer.renderAt(matrices, this.minecraft, c, true);
        if (c.showScoreboard && c.customScoreboard) {
            Objective obj = (this.minecraft != null && this.minecraft.level != null) ? this.minecraft.level.getScoreboard().getDisplayObjective(1) : null;
            KpeHudRenderer.renderScoreboard(matrices, obj, true);
        }
        if (c.showBossbar) {
            int[] bb = widgetBounds(15);
            drawCenteredString(matrices, this.font, "Bossbar", bb[0] + bb[2] / 2, bb[1] + 1, 0xFFFFFFFF);
            fill(matrices, bb[0], bb[1] + 11, bb[0] + bb[2], bb[1] + 16, 0xCC1E1028);
            int fillW = (int) (bb[2] * 0.72);
            fill(matrices, bb[0], bb[1] + 11, bb[0] + fillW, bb[1] + 16, 0xFFEC4899);
            fill(matrices, bb[0], bb[1] + 11, bb[0] + fillW, bb[1] + 12, 0xFFF472B6);
            KpeUiDraw.drawRoundedBorder(matrices, bb[0] - 1, bb[1] - 1, bb[2] + 2, bb[3] + 2, 3, 0x44FFFFFF);
        }

        int hoverIdx = dragTarget == 0 ? hitWidgetAt(mouseX, mouseY) : -1;
        if (hoverIdx >= 0 && hoverIdx != targetIndex) {
            int[] hb = widgetBounds(hoverIdx);
            KpeUiDraw.drawRoundedBorder(matrices, hb[0] - 2, hb[1] - 2, hb[2] + 4, hb[3] + 4, 4, HOVER_OUTLINE);
            String tag = TARGETS[hoverIdx];
            int tw = this.font.width(tag) + 8;
            int tx = clampX(hb[0], tw);
            int ty = hb[1] > 16 ? hb[1] - 14 : hb[1] + hb[3] + 4;
            KpeUiDraw.drawRoundedRect(matrices, tx, ty, tw, 11, 3, 0xCC0F172A);
            drawCenteredString(matrices, this.font, tag, tx + tw / 2, ty + 2, 0xFFE2E8F0);
        }

        if (isTargetEnabled(targetIndex)) {
            int[] sb = widgetBounds(targetIndex);
            KpeUiDraw.drawRoundedBorder(matrices, sb[0] - 2, sb[1] - 2, sb[2] + 4, sb[3] + 4, 4, ACCENT);
            drawCornerHandles(matrices, sb[0], sb[1], sb[2], sb[3]);
        }

        String hint;
        if (statusText != null && System.currentTimeMillis() < statusUntil) {
            hint = statusText;
        } else if (isTargetEnabled(targetIndex)) {
            int[] tb = widgetBounds(targetIndex);
            hint = TARGETS[targetIndex] + " (" + tb[0] + ", " + tb[1] + ")  |  Drag/Arrows • C Center • Del Hide • R-Click Reset";
        } else {
            hint = "All HUD widgets hidden  |  Press Ctrl+Z to undo";
        }
        int pw = Math.min(this.width - 16, this.font.width(hint) + 22);
        int px = (this.width - pw) / 2;
        int py = Math.max(8, dockY - 26);
        KpeUiDraw.drawSoftShadow(matrices, px, py, pw, 20, 8);
        KpeUiDraw.drawRoundedRect(matrices, px, py, pw, 20, 8, GLASS_BG);
        KpeUiDraw.drawRoundedBorder(matrices, px, py, pw, 20, 8, BORDER);
        drawCenteredString(matrices, this.font, hint, this.width / 2, py + 6, 0xFFFFFFFF);

        KpeUiDraw.drawSoftShadow(matrices, dockX, dockY, dockW, dockH, 9);
        KpeUiDraw.drawRoundedRect(matrices, dockX, dockY, dockW, dockH, 9, GLASS_BG);
        KpeUiDraw.drawRoundedBorder(matrices, dockX, dockY, dockW, dockH, 9, BORDER);

        for (GlassButton btn : customButtons) {
            boolean disabled = btn.style == 3;
            boolean hov = !disabled && btn.contains(mouseX, mouseY);
            int bg = disabled ? BTN_DISABLED
                    : (btn.style == 1 ? (hov ? BTN_PRIMARY_HOVER : BTN_PRIMARY)
                    : (btn.style == 2 ? (hov ? 0xEE14B8A6 : BTN_ACTIVE) : (hov ? BTN_HOVER : BTN_BG)));
            int border = disabled ? 0x22FFFFFF
                    : (btn.style == 1 ? (hov ? 0xAAFFFFFF : 0x6693C5FD) : (hov ? ACCENT : BORDER));
            int textCol = disabled ? 0xFF64748B : 0xFFFFFFFF;
            KpeUiDraw.drawRoundedRect(matrices, btn.x, btn.y, btn.w, btn.h, 6, bg);
            KpeUiDraw.drawRoundedBorder(matrices, btn.x, btn.y, btn.w, btn.h, 6, border);
            if (!disabled) fill(matrices, btn.x + 5, btn.y + 1, btn.x + btn.w - 5, btn.y + 2, GLASS_HIGHLIGHT);
            drawCenteredString(matrices, this.font, btn.label, btn.x + btn.w / 2, btn.y + (btn.h - 8) / 2, textCol);
        }

        super.render(matrices, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        KpeClient.config.save();
        if (this.minecraft != null) this.minecraft.setScreen(parent);
    }

    private static final class HudSnapshot {
        final int[] pos;
        final boolean[] enabled;
        HudSnapshot(int[] pos, boolean[] enabled) {
            this.pos = pos;
            this.enabled = enabled;
        }
    }

    private static final class GlassButton {
        String label;
        final int x, y, w, h;
        int style;
        final Runnable action;
        GlassButton(String label, int x, int y, int w, int h, int style, Runnable action) {
            this.label = label; this.x = x; this.y = y; this.w = w; this.h = h; this.style = style; this.action = action;
        }
        boolean contains(double mx, double my) { return mx >= x && mx <= x + w && my >= y && my <= y + h; }
    }
}
