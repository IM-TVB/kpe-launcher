package site.kpeclub.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class KpeHudRenderer {
    private static final int BG_COLOR = 0x990D1117;
    private static final int KEY_BG_IDLE = 0x990D1117;
    private static final int TEXT_COLOR = 0xFFFFFFFF;

    public static int lastBoxW = 110, lastBoxH = 60;
    public static int lastKeyX = 8, lastKeyY = 104, lastKeyW = 70, lastKeyH = 84;
    public static int lastArmorX = 140, lastArmorY = 8, lastArmorW = 58, lastArmorH = 74;
    public static int lastPotX = 8, lastPotY = 196, lastPotW = 92, lastPotH = 34;
    public static int lastScoreboardX = 0, lastScoreboardY = 0, lastScoreboardW = 110, lastScoreboardH = 60;
    public static int lastDirX = 0, lastDirY = 6, lastDirW = 176, lastDirH = 26;
    public static int lastTargetX = 0, lastTargetY = 0, lastTargetW = 134, lastTargetH = 38;
    public static int lastReachX = 6, lastReachY = 146, lastReachW = 78, lastReachH = 17;
    public static final int WIDGET_COUNT = 15;
    public static final int[] widgetX = new int[WIDGET_COUNT];
    public static final int[] widgetY = new int[WIDGET_COUNT];
    public static final int[] widgetW = new int[WIDGET_COUNT];
    public static final int[] widgetH = new int[WIDGET_COUNT];

    private static float lastYaw = 0f, lastPitch = 0f, smoothTurn = 0f, smoothYawVel = 0f, smoothPitchVel = 0f;
    private static boolean hasPrevRot = false;
    private static long lastBlurNanos = 0L;

    private static void resetMotionBlurState() {
        hasPrevRot = false;
        smoothTurn = 0f;
        smoothYawVel = 0f;
        smoothPitchVel = 0f;
        lastBlurNanos = 0L;
    }

    // Zero-allocation HUD caches & throttled pollers
    private static int cachedFpsVal = -1;
    private static String cachedFpsStr = "FPS: 0";
    private static int cachedLeftCps = -1, cachedRightCps = -1;
    private static String cachedCpsStr = "CPS: 0 | 0";
    private static int cachedX = Integer.MIN_VALUE, cachedY = Integer.MIN_VALUE, cachedZ = Integer.MIN_VALUE;
    private static String cachedCoordsStr = "XYZ: 0, 64, 0";
    private static long lastPingPollMs = 0L;
    private static int cachedPingVal = -1;
    private static String cachedPingStr = "PING: 0 ms";
    private static long lastMemPollMs = 0L;
    private static String cachedMemStr = "RAM: 0% (0/0M)";
    private static String lastServerIpKey = null;
    private static String cachedServerIpStr = "IP: Singleplayer";
    private static Object lastTargetedBlock = null;
    private static String cachedBlockStr = null;
    private static long lastTntPollMs = 0L;
    private static String cachedTntStr = null;
    private static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[] {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final List<ItemStack> SCRATCH_ARMOR = new ArrayList<>(4);
    private static final List<String> SCRATCH_POT_LINES = new ArrayList<>(8);
    private static final List<Integer> SCRATCH_POT_COLORS = new ArrayList<>(8);
    private static final List<Component> SCRATCH_SB_LABELS = new ArrayList<>(16);
    private static final List<String> SCRATCH_SB_NUMS = new ArrayList<>(16);
    private static final List<PlayerScoreEntry> SCRATCH_SB_SCORES = new ArrayList<>(16);
    private static int cachedCircleR = -1;
    private static int[] cachedCircleDx = null;
    private static int[] cachedCircleDy = null;
    // Cached font.width() per HUD pill: avoids re-measuring unchanged text every frame at high FPS.
    private static final String[] PILL_WIDTH_TEXT = new String[WIDGET_COUNT];
    private static final int[] PILL_WIDTH = new int[WIDGET_COUNT];

    private static String formatTenths(int tenths) {
        return "TNT: " + (tenths / 10) + "." + (tenths % 10) + "s";
    }

    private static String formatMinSec(int secs) {
        int m = secs / 60;
        int s = secs % 60;
        return s < 10 ? (m + ":0" + s) : (m + ":" + s);
    }

    private static void ensureCircleCache(int r) {
        if (cachedCircleR == r && cachedCircleDx != null) return;
        int steps = Math.max(16, r * 8);
        int[] dx = new int[steps];
        int[] dy = new int[steps];
        for (int i = 0; i < steps; i++) {
            double a = (Math.PI * 2.0 * i) / steps;
            dx[i] = (int) Math.round(Math.cos(a) * r);
            dy[i] = (int) Math.round(Math.sin(a) * r);
        }
        cachedCircleDx = dx;
        cachedCircleDy = dy;
        cachedCircleR = r;
    }

    private KpeHudRenderer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        if (!KpeLauncherGuard.isVerified()) return;
        Minecraft client = Minecraft.getInstance();
        if (KpeRecorder.isRecording() && KpeRecorder.showIndicator()) {
            String label = "REC " + KpeRecorder.formatElapsed(KpeRecorder.getElapsedMillis());
            int w = client.font.width(label) + 26;
            int x = client.screen != null ? 0 : client.getWindow().getWidth() - w - 8;
            int y = 8;
            graphics.fill(x, y, x + w, y + 18, 0xCC0D1117);
            boolean blink = (System.currentTimeMillis() / 600L) % 2L == 0L;
            graphics.fill(x + 6, y + 6, x + 12, y + 12, blink ? 0xFFFF3B3B : 0xFF991B1B);
            graphics.drawString(client.font, label, x + 17, y + 5, 0xFFFFFFFF, true);
        }
        if (client.player == null || client.options.hideGui || client.getDebugOverlay().showDebugScreen()) {
            resetMotionBlurState();
            return;
        }
        if (client.screen instanceof KpeHudEditScreen) {
            resetMotionBlurState();
            return;
        }
        if (KpeClient.config != null && KpeClient.config.motionBlur) {
            renderMotionBlurOverlay(graphics, client, KpeClient.config);
        } else {
            resetMotionBlurState();
        }
        renderAt(graphics, client, KpeClient.config, false);
    }

    public static void renderAt(GuiGraphics graphics, Minecraft client, KpeConfig cfg, boolean previewOutline) {
        if (cfg == null) return;
        Font font = client.font;
        renderMainInfo(graphics, client, font, cfg, previewOutline);
        if (cfg.showKeystrokes) renderKeystrokes(graphics, client, font, cfg, previewOutline);
        if (cfg.showArmorStatus) renderArmor(graphics, client, font, cfg, previewOutline);
        if (cfg.showPotions) renderPotions(graphics, client, font, cfg, previewOutline);
        if (cfg.showDirection) renderDirection(graphics, client, font, cfg, previewOutline);
        if (cfg.showTargetHud) renderTargetHud(graphics, client, font, cfg, previewOutline);
    }

    private static void renderPill(GuiGraphics graphics, Font font, int idx, String text, int cfgX, int cfgY,
                                   int sw, int sh, int accentColor, boolean previewOutline, int outlineColor) {
        int padX = 6, padY = 4;
        int textW;
        if (text.equals(PILL_WIDTH_TEXT[idx])) {
            textW = PILL_WIDTH[idx];
        } else {
            textW = font.width(text);
            PILL_WIDTH_TEXT[idx] = text;
            PILL_WIDTH[idx] = textW;
        }
        int boxW = textW + padX * 2;
        int boxH = 17;
        int x = Math.max(0, Math.min(Math.max(0, sw - boxW), cfgX));
        int y = Math.max(0, Math.min(Math.max(0, sh - boxH), cfgY));
        widgetX[idx] = x; widgetY[idx] = y; widgetW[idx] = boxW; widgetH[idx] = boxH;
        graphics.fill(x, y, x + boxW, y + boxH, BG_COLOR);
        drawAccentBar(graphics, x, y, boxW, boxH, sw, sh, accentColor);
        graphics.drawString(font, text, x + padX, y + padY + 1, TEXT_COLOR, true);
        if (previewOutline) drawOutline(graphics, x, y, boxW, boxH, outlineColor);
    }

    private static void renderMainInfo(GuiGraphics graphics, Minecraft client, Font font, KpeConfig cfg, boolean previewOutline) {
        int sw = client.getWindow().getGuiScaledWidth();
        int sh = client.getWindow().getGuiScaledHeight();
        long nowMs = System.currentTimeMillis();

        if (cfg.showFps) {
            int fps = client.getFps();
            if (fps != cachedFpsVal) {
                cachedFpsVal = fps;
                cachedFpsStr = "FPS: " + fps;
            }
            renderPill(graphics, font, 0, cachedFpsStr, cfg.fpsX, cfg.fpsY, sw, sh, cfg.accentColor, previewOutline, 0xFF3B82F6);
        }
        if (cfg.showCps) {
            int lc = KpeClient.getLeftCps();
            int rc = KpeClient.getRightCps();
            if (lc != cachedLeftCps || rc != cachedRightCps) {
                cachedLeftCps = lc;
                cachedRightCps = rc;
                cachedCpsStr = "CPS: " + lc + " | " + rc;
            }
            renderPill(graphics, font, 1, cachedCpsStr, cfg.cpsX, cfg.cpsY, sw, sh, cfg.accentColor, previewOutline, 0xFF06B6D4);
        }
        if (cfg.showCoords) {
            if (client.player != null) {
                int bx = client.player.getBlockX();
                int by = client.player.getBlockY();
                int bz = client.player.getBlockZ();
                if (bx != cachedX || by != cachedY || bz != cachedZ) {
                    cachedX = bx; cachedY = by; cachedZ = bz;
                    cachedCoordsStr = "XYZ: " + bx + ", " + by + ", " + bz;
                }
            } else {
                cachedCoordsStr = "XYZ: 0, 64, 0";
            }
            renderPill(graphics, font, 2, cachedCoordsStr, cfg.coordsX, cfg.coordsY, sw, sh, cfg.accentColor, previewOutline, 0xFF10B981);
        }
        if (cfg.showPing) {
            if (nowMs - lastPingPollMs >= 500L) {
                lastPingPollMs = nowMs;
                int ping = 0;
                if (client.getConnection() != null && client.player != null) {
                    PlayerInfo info = client.getConnection().getPlayerInfo(client.player.getUUID());
                    ping = info != null ? info.getLatency() : 0;
                }
                if (ping != cachedPingVal) {
                    cachedPingVal = ping;
                    cachedPingStr = "PING: " + ping + " ms";
                }
            }
            renderPill(graphics, font, 3, cachedPingStr, cfg.pingX, cfg.pingY, sw, sh, cfg.accentColor, previewOutline, 0xFF8B5CF6);
        }
        if (cfg.toggleSprint) {
            renderPill(graphics, font, 4, "[SPRINT ON]", cfg.sprintX, cfg.sprintY, sw, sh, cfg.accentColor, previewOutline, 0xFF22C55E);
        }
        if (cfg.showCombo && (KpeClient.getCombo() > 0 || previewOutline)) {
            int combo = KpeClient.getCombo() > 0 ? KpeClient.getCombo() : 3;
            renderPill(graphics, font, 5, "COMBO: " + combo, cfg.comboX, cfg.comboY, sw, sh, cfg.accentColor, previewOutline, 0xFFF43F5E);
        }
        if (cfg.showReach) {
            double reach = KpeClient.getLastReach();
            if (reach >= 0.0 || previewOutline) {
                int hundredths = reach >= 0.0 ? (int) Math.round(reach * 100.0) : 284;
                int w = hundredths / 100;
                int f = hundredths % 100;
                String reachStr = "REACH: " + w + "." + (f < 10 ? "0" + f : String.valueOf(f)) + " b";
                int boxW = font.width(reachStr) + 12;
                int rx = Math.max(0, Math.min(Math.max(0, sw - boxW), cfg.reachX));
                int ry = Math.max(0, Math.min(Math.max(0, sh - 17), cfg.reachY));
                lastReachX = rx; lastReachY = ry; lastReachW = boxW; lastReachH = 17;
                KpeUiDraw.drawRoundedRect(graphics, rx, ry, boxW, 17, 4, BG_COLOR);
                graphics.fill(rx, ry + 2, rx + 2, ry + 15, 0xFF06B6D4);
                graphics.drawString(font, reachStr, rx + 6, ry + 5, TEXT_COLOR, true);
                if (previewOutline) {
                    KpeUiDraw.drawRoundedBorder(graphics, rx, ry, boxW, 17, 4, 0xFF06B6D4);
                }
            }
        }
        if (cfg.showMemory) {
            if (nowMs - lastMemPollMs >= 500L) {
                lastMemPollMs = nowMs;
                Runtime rt = Runtime.getRuntime();
                long used = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
                long max = Math.max(1L, rt.maxMemory() / (1024L * 1024L));
                cachedMemStr = "RAM: " + ((used * 100L) / max) + "% (" + used + "/" + max + "M)";
            }
            renderPill(graphics, font, 6, cachedMemStr, cfg.memoryX, cfg.memoryY, sw, sh, cfg.accentColor, previewOutline, 0xFFEAB308);
        }
        if (cfg.showServerIp) {
            String ip = (client.getCurrentServer() != null && client.getCurrentServer().ip != null)
                    ? client.getCurrentServer().ip : "Singleplayer";
            if (!ip.equals(lastServerIpKey)) {
                lastServerIpKey = ip;
                cachedServerIpStr = "IP: " + ip;
            }
            renderPill(graphics, font, 7, cachedServerIpStr, cfg.serverIpX, cfg.serverIpY, sw, sh, cfg.accentColor, previewOutline, 0xFF60A5FA);
        }
        if (cfg.showBlockInfo) {
            String blk = null;
            if (client.hitResult instanceof BlockHitResult bhr && client.level != null) {
                if (bhr.getType() == HitResult.Type.BLOCK) {
                    Object b = client.level.getBlockState(bhr.getBlockPos()).getBlock();
                    if (b != lastTargetedBlock) {
                        lastTargetedBlock = b;
                        cachedBlockStr = "BLK: " + client.level.getBlockState(bhr.getBlockPos()).getBlock().getName().getString();
                    }
                    blk = cachedBlockStr;
                }
            }
            if (blk == null && previewOutline) blk = "BLK: Grass";
            if (blk != null) {
                renderPill(graphics, font, 8, blk, cfg.blockInfoX, cfg.blockInfoY, sw, sh, cfg.accentColor, previewOutline, 0xFF14B8A6);
            }
        }
        if (cfg.tntCountdown) {
            if (nowMs - lastTntPollMs >= 50L) {
                lastTntPollMs = nowMs;
                cachedTntStr = null;
                if (client.level != null && client.player != null) {
                    int minFuse = Integer.MAX_VALUE;
                    for (Entity e : client.level.entitiesForRendering()) {
                        if (e instanceof PrimedTnt tnt && e.distanceToSqr(client.player) <= 1024.0) {
                            int fuse = tnt.getFuse();
                            if (fuse < minFuse) minFuse = fuse;
                        }
                    }
                    if (minFuse < Integer.MAX_VALUE) {
                        int tenths = Math.max(0, (minFuse * 10 + 10) / 20);
                        cachedTntStr = formatTenths(tenths);
                    }
                }
            }
            String tntText = cachedTntStr != null ? cachedTntStr : (previewOutline ? "TNT: 3.2s" : null);
            if (tntText != null) {
                renderPill(graphics, font, 9, tntText, cfg.tntX, cfg.tntY, sw, sh, cfg.accentColor, previewOutline, 0xFFEF4444);
            }
        }
    }

    private static final class FullKey {
        final String label;
        final int w;
        final int code; // >= 0: GLFW key code, -1: LMB, -2: RMB
        FullKey(String label, int w, int code) { this.label = label; this.w = w; this.code = code; }
    }

    private static final FullKey[][] FULL_KEYBOARD_ROWS = new FullKey[][] {
        {
            new FullKey("`", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_GRAVE_ACCENT),
            new FullKey("1", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_1),
            new FullKey("2", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_2),
            new FullKey("3", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_3),
            new FullKey("4", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_4),
            new FullKey("5", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_5),
            new FullKey("6", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_6),
            new FullKey("7", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_7),
            new FullKey("8", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_8),
            new FullKey("9", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_9),
            new FullKey("0", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_0),
            new FullKey("-", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_MINUS),
            new FullKey("=", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_EQUAL),
            new FullKey("BS", 29, org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE)
        },
        {
            new FullKey("TAB", 22, org.lwjgl.glfw.GLFW.GLFW_KEY_TAB),
            new FullKey("Q", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_Q),
            new FullKey("W", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_W),
            new FullKey("E", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_E),
            new FullKey("R", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_R),
            new FullKey("T", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_T),
            new FullKey("Y", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_Y),
            new FullKey("U", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_U),
            new FullKey("I", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_I),
            new FullKey("O", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_O),
            new FullKey("P", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_P),
            new FullKey("[", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_BRACKET),
            new FullKey("]", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_BRACKET),
            new FullKey("\\", 21, org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSLASH)
        },
        {
            new FullKey("CAP", 26, org.lwjgl.glfw.GLFW.GLFW_KEY_CAPS_LOCK),
            new FullKey("A", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_A),
            new FullKey("S", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_S),
            new FullKey("D", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_D),
            new FullKey("F", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_F),
            new FullKey("G", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_G),
            new FullKey("H", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_H),
            new FullKey("J", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_J),
            new FullKey("K", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_K),
            new FullKey("L", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_L),
            new FullKey(";", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_SEMICOLON),
            new FullKey("'", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_APOSTROPHE),
            new FullKey("ENT", 32, org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER)
        },
        {
            new FullKey("SHF", 33, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT),
            new FullKey("Z", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_Z),
            new FullKey("X", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_X),
            new FullKey("C", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_C),
            new FullKey("V", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_V),
            new FullKey("B", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_B),
            new FullKey("N", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_N),
            new FullKey("M", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_M),
            new FullKey(",", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_COMMA),
            new FullKey(".", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_PERIOD),
            new FullKey("/", 14, org.lwjgl.glfw.GLFW.GLFW_KEY_SLASH),
            new FullKey("SHF", 40, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT)
        },
        {
            new FullKey("CTRL", 28, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_CONTROL),
            new FullKey("ALT", 24, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_ALT),
            new FullKey("SPACE", 94, org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE),
            new FullKey("LMB", 37, -1),
            new FullKey("RMB", 37, -2)
        }
    };

    private static boolean isFullKeyDown(long win, int code) {
        if (win == 0L) return false;
        if (code == -1) return org.lwjgl.glfw.GLFW.glfwGetMouseButton(win, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        if (code == -2) return org.lwjgl.glfw.GLFW.glfwGetMouseButton(win, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        return org.lwjgl.glfw.GLFW.glfwGetKey(win, code) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
    }

    private static void renderKeystrokes(GuiGraphics graphics, Minecraft client, Font font, KpeConfig cfg, boolean previewOutline) {
        int swKey = graphics.guiWidth(), shKey = graphics.guiHeight();
        float scale = Math.max(0.50f, Math.min(2.00f, cfg.keystrokesScale));
        if (cfg.keystrokesMode == 1) {
            int baseW = 224, keyH = 14, gap = 1;
            int baseH = FULL_KEYBOARD_ROWS.length * keyH + (FULL_KEYBOARD_ROWS.length - 1) * gap;
            int scaledW = Math.max(16, Math.round(baseW * scale));
            int scaledH = Math.max(16, Math.round(baseH * scale));
            int x = Math.max(0, Math.min(Math.max(0, swKey - scaledW), cfg.keystrokesX));
            int y = Math.max(0, Math.min(Math.max(0, shKey - scaledH), cfg.keystrokesY));
            long win = client.getWindow().handle();
            graphics.pose().pushMatrix();
            graphics.pose().translate((float) x, (float) y);
            graphics.pose().scale(scale, scale);
            int curY = 0;
            for (FullKey[] row : FULL_KEYBOARD_ROWS) {
                int curX = 0;
                for (FullKey k : row) {
                    drawKey(graphics, font, curX, curY, k.w, keyH, k.label, isFullKeyDown(win, k.code));
                    curX += k.w + gap;
                }
                curY += keyH + gap;
            }
            graphics.pose().popMatrix();
            lastKeyX = x; lastKeyY = y; lastKeyW = scaledW; lastKeyH = scaledH;
            if (previewOutline) drawOutline(graphics, x, y, lastKeyW, lastKeyH, 0xFF06B6D4);
            return;
        }
        int keySize = 22, gap = 2;
        int rowW = keySize * 3 + gap * 2;
        int halfW = (rowW - gap) / 2;
        int baseH = keySize * 2 + gap * 3 + 32;
        int scaledW = Math.max(16, Math.round(rowW * scale));
        int scaledH = Math.max(16, Math.round(baseH * scale));
        int x = Math.max(0, Math.min(Math.max(0, swKey - scaledW), cfg.keystrokesX));
        int y = Math.max(0, Math.min(Math.max(0, shKey - scaledH), cfg.keystrokesY));
        graphics.pose().pushMatrix();
        graphics.pose().translate((float) x, (float) y);
        graphics.pose().scale(scale, scale);
        int curY = 0;
        drawKey(graphics, font, keySize + gap, curY, keySize, keySize, "W", client.options.keyUp.isDown());
        curY += keySize + gap;
        drawKey(graphics, font, 0, curY, keySize, keySize, "A", client.options.keyLeft.isDown());
        drawKey(graphics, font, keySize + gap, curY, keySize, keySize, "S", client.options.keyDown.isDown());
        drawKey(graphics, font, (keySize + gap) * 2, curY, keySize, keySize, "D", client.options.keyRight.isDown());
        curY += keySize + gap;
        drawKey(graphics, font, 0, curY, rowW, 14, "-----", client.options.keyJump.isDown());
        curY += 14 + gap;
        drawKey(graphics, font, 0, curY, halfW, 18, "LMB", client.options.keyAttack.isDown());
        drawKey(graphics, font, halfW + gap, curY, rowW - halfW - gap, 18, "RMB", client.options.keyUse.isDown());
        graphics.pose().popMatrix();

        lastKeyX = x; lastKeyY = y; lastKeyW = scaledW; lastKeyH = scaledH;
        if (previewOutline) drawOutline(graphics, x, y, lastKeyW, lastKeyH, 0xFF06B6D4);
    }

    private static void renderArmor(GuiGraphics graphics, Minecraft client, Font font, KpeConfig cfg, boolean previewOutline) {
        List<ItemStack> equipped = SCRATCH_ARMOR;
        equipped.clear();
        if (client.player != null) {
            for (EquipmentSlot slot : ARMOR_SLOTS) {
                ItemStack st = client.player.getItemBySlot(slot);
                if (!st.isEmpty()) equipped.add(st);
            }
        }
        int swArm = graphics.guiWidth(), shArm = graphics.guiHeight();
        int x = cfg.armorX, y = cfg.armorY;
        if (equipped.isEmpty()) {
            if (!previewOutline) return;
            int w = 58, h = 24;
            x = Math.max(0, Math.min(Math.max(0, swArm - w), x));
            y = Math.max(0, Math.min(Math.max(0, shArm - h), y));
            lastArmorX = x; lastArmorY = y; lastArmorW = w; lastArmorH = h;
            graphics.fill(x, y, x + w, y + h, BG_COLOR);
            drawAccentBar(graphics, x, y, w, h, swArm, shArm, 0xFFF59E0B);
            graphics.drawString(font, "Armor", x + 8, y + 8, 0xFFFBBF24, true);
            drawOutline(graphics, x, y, w, h, 0xFFF59E0B);
            return;
        }
        int rowH = 18, maxLabelW = 0;
        for (ItemStack st : equipped) {
            String txt = (st.isDamageableItem() && st.getMaxDamage() > 0)
                    ? String.valueOf(Math.max(0, st.getMaxDamage() - st.getDamageValue()))
                    : "OK";
            maxLabelW = Math.max(maxLabelW, font.width(txt));
        }
        int w = 25 + maxLabelW + 8, h = equipped.size() * rowH + 8;
        x = Math.max(0, Math.min(Math.max(0, swArm - w), x));
        y = Math.max(0, Math.min(Math.max(0, shArm - h), y));
        lastArmorX = x; lastArmorY = y; lastArmorW = w; lastArmorH = h;
        graphics.fill(x, y, x + w, y + h, BG_COLOR);
        drawAccentBar(graphics, x, y, w, h, swArm, shArm, cfg.accentColor);
        int iy = y + 4;
        for (ItemStack st : equipped) {
            graphics.renderItem(st, x + 6, iy + 1);
            String txt = "OK";
            int color = 0xFF93C5FD;
            if (st.isDamageableItem() && st.getMaxDamage() > 0) {
                int max = st.getMaxDamage();
                int rem = Math.max(0, max - st.getDamageValue());
                float pct = (float) rem / (float) max;
                txt = String.valueOf(rem);
                color = pct > 0.5f ? 0xFF10B981 : (pct > 0.2f ? 0xFFF59E0B : 0xFFEF4444);
            }
            graphics.drawString(font, txt, x + 25, iy + 5, color, true);
            iy += rowH;
        }
        if (previewOutline) drawOutline(graphics, x, y, w, h, 0xFFF59E0B);
    }

    private static void renderDirection(GuiGraphics graphics, Minecraft client, Font font, KpeConfig cfg, boolean previewOutline) {
        int sw = client.getWindow().getGuiScaledWidth();
        int sh = client.getWindow().getGuiScaledHeight();
        int boxW = 176, boxH = 26;
        int x = cfg.directionX >= 0 ? Math.max(0, Math.min(Math.max(0, sw - boxW), cfg.directionX)) : Math.max(0, (sw - boxW) / 2);
        int y = cfg.directionY >= 0 ? Math.max(0, Math.min(Math.max(0, sh - boxH), cfg.directionY)) : 6;
        lastDirX = x; lastDirY = y; lastDirW = boxW; lastDirH = boxH;

        graphics.fill(x, y, x + boxW, y + boxH, BG_COLOR);
        drawAccentBar(graphics, x, y, boxW, boxH, sw, sh, cfg.accentColor);

        float rawYaw = client.player != null ? client.player.getYRot() : 180.0f;
        float yaw = ((rawYaw % 360.0f) + 360.0f) % 360.0f;
        int centerX = x + boxW / 2;

        // Center heading indicator
        graphics.fill(centerX - 2, y + 3, centerX + 3, y + 4, cfg.accentColor);
        graphics.fill(centerX - 1, y + 4, centerX + 2, y + 5, cfg.accentColor);
        graphics.fill(centerX, y + 5, centerX + 1, y + 6, cfg.accentColor);

        for (int deg = 0; deg < 360; deg += 15) {
            float diff = deg - yaw;
            while (diff > 180.0f) diff -= 360.0f;
            while (diff < -180.0f) diff += 360.0f;
            int px = centerX + Math.round(diff * 1.15f);
            if (px < x + 7 || px > x + boxW - 7) continue;

            String label = directionLabel(deg);
            if (label != null) {
                int tw = font.width(label);
                if (px - tw / 2 < x + 6 || px + tw / 2 > x + boxW - 6) continue;
                boolean cardinal = (deg % 90) == 0;
                int color = deg == 180 ? cfg.accentColor : (cardinal ? 0xFFFFFFFF : 0xFF93C5FD);
                graphics.fill(px, y + 7, px + 1, y + (cardinal ? 10 : 9), cardinal ? 0xAAFFFFFF : 0x6693C5FD);
                graphics.drawString(font, label, px - tw / 2, y + 12, color, true);
            } else {
                graphics.fill(px, y + 8, px + 1, y + 11, 0x44FFFFFF);
            }
        }
        if (previewOutline) drawOutline(graphics, x, y, boxW, boxH, 0xFF38BDF8);
    }

    private static String directionLabel(int deg) {
        return switch (deg) {
            case 0 -> "S";
            case 45 -> "SW";
            case 90 -> "W";
            case 135 -> "NW";
            case 180 -> "N";
            case 225 -> "NE";
            case 270 -> "E";
            case 315 -> "SE";
            default -> null;
        };
    }

    private static void renderPotions(GuiGraphics graphics, Minecraft client, Font font, KpeConfig cfg, boolean previewOutline) {
        List<String> potLines = SCRATCH_POT_LINES;
        List<Integer> potColors = SCRATCH_POT_COLORS;
        potLines.clear();
        potColors.clear();
        if (client.player != null) {
            Collection<MobEffectInstance> effects = client.player.getActiveEffects();
            for (MobEffectInstance eff : effects) {
                if (cfg.fullbright && eff.is(MobEffects.NIGHT_VISION) && !eff.showIcon()) continue;
                String name = eff.getEffect().value().getDisplayName().getString();
                if (eff.getAmplifier() > 0) name = name + " " + (eff.getAmplifier() + 1);
                String time;
                if (eff.isInfiniteDuration()) time = "**:**";
                else {
                    int secs = Math.max(0, eff.getDuration() / 20);
                    time = formatMinSec(secs);
                }
                potLines.add(name + " " + time);
                potColors.add(eff.getEffect().value().isBeneficial() ? 0xFF10B981 : 0xFFEF4444);
            }
        }
        int x = cfg.potionsX, y = cfg.potionsY;
        if (potLines.isEmpty()) {
            if (!previewOutline) return;
            potLines.add("Speed II 1:30");
            potColors.add(0xFFA855F7);
        }
        int rowH = 12, maxW = 0;
        for (String line : potLines) maxW = Math.max(maxW, font.width(line));
        int w = maxW + 14, h = potLines.size() * rowH + 8;
        int swPot = client.getWindow().getGuiScaledWidth(), shPot = client.getWindow().getGuiScaledHeight();
        x = Math.max(0, Math.min(Math.max(0, swPot - w), x));
        y = Math.max(0, Math.min(Math.max(0, shPot - h), y));
        lastPotX = x; lastPotY = y; lastPotW = w; lastPotH = h;
        graphics.fill(x, y, x + w, y + h, BG_COLOR);
        drawAccentBar(graphics, x, y, w, h, swPot, shPot, 0xFFA855F7);
        int ry = y + 5;
        for (int i = 0; i < potLines.size(); i++) {
            graphics.drawString(font, potLines.get(i), x + 7, ry, potColors.get(i), true);
            ry += rowH;
        }
        if (previewOutline) drawOutline(graphics, x, y, w, h, 0xFFA855F7);
    }

    private static int blendWhite(int rgb, float amount) {
        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int b = rgb & 0xFF;
        r = Math.min(255, Math.round(r + (255 - r) * amount));
        g = Math.min(255, Math.round(g + (255 - g) * amount));
        b = Math.min(255, Math.round(b + (255 - b) * amount));
        return (r << 16) | (g << 8) | b;
    }

    private static void drawKey(GuiGraphics graphics, Font font, int x, int y, int w, int h, String label, boolean active) {
        int accentRgb = KpeClient.getKeystrokesColorRgb(x) & 0x00FFFFFF;
        int bg = active ? (0xCC000000 | accentRgb) : KEY_BG_IDLE;
        int border = active ? (0xFF000000 | blendWhite(accentRgb, 0.45f)) : (0x88000000 | accentRgb);
        int textCol = active ? TEXT_COLOR : (0xFF000000 | blendWhite(accentRgb, 0.35f));
        graphics.fill(x, y, x + w, y + h, bg);
        drawOutline(graphics, x + 1, y + 1, w - 2, h - 2, border);
        graphics.drawString(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, textCol, true);
    }

    private static void drawAccentBar(GuiGraphics graphics, int x, int y, int w, int h, int sw, int sh, int color) {
        KpeConfig cfg = KpeClient.config;
        boolean top = cfg == null || cfg.hudBorderTop;
        boolean left = cfg == null || cfg.hudBorderLeft;
        boolean right = cfg == null || cfg.hudBorderRight;
        int cx = x + w / 2;
        if (y <= 14 && cx > sw / 3 && cx < (sw * 2) / 3) {
            if (top) graphics.fill(x, y, x + w, y + 2, color); // top
        } else if (cx >= (sw * 2) / 3) {
            if (right) graphics.fill(x + w - 2, y, x + w, y + h, color); // right
        } else if (cx <= sw / 3) {
            if (left) graphics.fill(x, y, x + 2, y + h, color); // left
        } else {
            if (top) graphics.fill(x, y, x + w, y + 2, color); // top (center)
        }
    }

    private static void drawOutline(GuiGraphics graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x - 1, y - 1, x + w + 1, y, color);
        graphics.fill(x - 1, y + h, x + w + 1, y + h + 1, color);
        graphics.fill(x - 1, y, x, y + h, color);
        graphics.fill(x + w, y, x + w + 1, y + h, color);
    }

    private static void renderMotionBlurOverlay(GuiGraphics graphics, Minecraft client, KpeConfig cfg) {
        if (client.player == null || client.screen != null) {
            resetMotionBlurState();
            return;
        }
        long now = System.nanoTime();
        float yaw = client.player.getYRot();
        float pitch = client.player.getXRot();
        if (!hasPrevRot || lastBlurNanos == 0L) {
            lastYaw = yaw;
            lastPitch = pitch;
            hasPrevRot = true;
            lastBlurNanos = now;
            return;
        }
        float dt = Math.max(0.001f, Math.min(0.10f, (now - lastBlurNanos) / 1_000_000_000.0f));
        lastBlurNanos = now;

        float dy = Mth.wrapDegrees(yaw - lastYaw);
        float dp = pitch - lastPitch;
        lastYaw = yaw; lastPitch = pitch;

        // Ignore teleports/respawns
        if (Math.abs(dy) > 90f || Math.abs(dp) > 90f) {
            resetMotionBlurState();
            return;
        }

        // Smooth directional angular velocities so high-FPS frames between mouse polls never strobe
        float yawVel = dy / dt;
        float pitchVel = dp / dt;
        float velAlpha = (float) (1.0 - Math.exp(-18.0 * dt));
        smoothYawVel += (yawVel - smoothYawVel) * velAlpha;
        smoothPitchVel += (pitchVel - smoothPitchVel) * velAlpha;

        float speed = (float) Math.hypot(smoothYawVel, smoothPitchVel);
        float turn = Math.min(1.0f, speed / 520.0f);
        float rate = turn > smoothTurn ? 22.0f : 10.0f;
        float alpha = (float) (1.0 - Math.exp(-rate * dt));
        smoothTurn += (turn - smoothTurn) * alpha;
        if (smoothTurn < 0.012f) return;

        float strength = Math.max(0.15f, Math.min(0.90f, cfg.motionBlurAmount));
        int peakAlpha = Math.min(92, (int) (smoothTurn * strength * 110f));
        if (peakAlpha <= 1) return;

        int w = graphics.guiWidth(), h = graphics.guiHeight();
        float yawNorm = Math.max(-1.0f, Math.min(1.0f, smoothYawVel / 360.0f));
        float pitchNorm = Math.max(-1.0f, Math.min(1.0f, smoothPitchVel / 360.0f));
        float rightBias = 1.0f + yawNorm * 0.35f;
        float leftBias = 1.0f - yawNorm * 0.35f;
        float bottomBias = 1.0f + pitchNorm * 0.30f;
        float topBias = 1.0f - pitchNorm * 0.30f;

        // 12-step smooth neutral edge speed-blur with non-overlapping top/bottom spans (no dark corner overlap)
        int strips = 12;
        int stripW = Math.max(4, (w / 4) / strips);
        int stripH = Math.max(3, (h / 5) / strips);
        int sideSpan = strips * stripW;
        for (int i = 0; i < strips; i++) {
            float t = (float) (strips - i) / (float) strips;
            float falloff = t * t * t;
            int aL = Math.min(96, (int) (peakAlpha * leftBias * falloff));
            int aR = Math.min(96, (int) (peakAlpha * rightBias * falloff));
            int aT = Math.min(72, (int) (peakAlpha * 0.75f * topBias * falloff));
            int aB = Math.min(72, (int) (peakAlpha * 0.75f * bottomBias * falloff));
            if (aL > 1) graphics.fill(i * stripW, 0, (i + 1) * stripW, h, (aL << 24) | 0x0A0E17);
            if (aR > 1) graphics.fill(w - (i + 1) * stripW, 0, w - i * stripW, h, (aR << 24) | 0x0A0E17);
            if (sideSpan < w - sideSpan) {
                if (aT > 1) graphics.fill(sideSpan, i * stripH, w - sideSpan, (i + 1) * stripH, (aT << 24) | 0x0A0E17);
                if (aB > 1) graphics.fill(sideSpan, h - (i + 1) * stripH, w - sideSpan, h - i * stripH, (aB << 24) | 0x0A0E17);
            }
        }
    }

    public static void renderCrosshair(GuiGraphics graphics) {
        Minecraft client = Minecraft.getInstance();
        KpeConfig cfg = KpeClient.config;
        if (cfg == null || client.options.hideGui || client.getDebugOverlay().showDebugScreen()) return;
        if (!client.options.getCameraType().isFirstPerson()) return;
        int cx = graphics.guiWidth() / 2, cy = graphics.guiHeight() / 2;
        boolean targetHit = cfg.crosshairTargetColor && client.crosshairPickEntity instanceof LivingEntity;
        int extraGap = 0;
        if (cfg.crosshairDynamic && client.player != null) {
            if (!client.player.onGround()) extraGap += 2;
            if (client.player.isUsingItem()) extraGap += 1;
        }
        drawCrosshairAt(graphics, cx, cy, cfg, targetHit, extraGap);
    }

    public static void drawCrosshairAt(GuiGraphics graphics, int cx, int cy, KpeConfig cfg, boolean targetHit, int extraGap) {
        int size = Math.max(2, Math.min(12, cfg.crosshairSize));
        int gap = Math.max(0, Math.min(8, cfg.crosshairGap)) + Math.max(0, extraGap);
        int thick = Math.max(1, Math.min(3, cfg.crosshairThickness));
        int half = thick / 2;
        int color = targetHit ? 0xFFEF4444 : cfg.crosshairColor;
        int outline = 0xCC000000;
        boolean doOutline = cfg.crosshairOutline;

        int style = cfg.crosshairStyle;
        if (style == 0 || style == 1) {
            if (doOutline) {
                graphics.fill(cx - half - 1, cy - gap - size - 1, cx - half + thick + 1, cy - gap + 1, outline);
                graphics.fill(cx - half - 1, cy + gap + (thick - half) - 1, cx - half + thick + 1, cy + gap + (thick - half) + size + 1, outline);
                graphics.fill(cx - gap - size - 1, cy - half - 1, cx - gap + 1, cy - half + thick + 1, outline);
                graphics.fill(cx + gap + (thick - half) - 1, cy - half - 1, cx + gap + (thick - half) + size + 1, cy - half + thick + 1, outline);
            }
            graphics.fill(cx - half, cy - gap - size, cx - half + thick, cy - gap, color);
            graphics.fill(cx - half, cy + gap + (thick - half), cx - half + thick, cy + gap + (thick - half) + size, color);
            graphics.fill(cx - gap - size, cy - half, cx - gap, cy - half + thick, color);
            graphics.fill(cx + gap + (thick - half), cy - half, cx + gap + (thick - half) + size, cy - half + thick, color);
        } else if (style == 3) {
            int r = Math.max(3, gap + size / 2 + 1);
            ensureCircleCache(r);
            int[] cdx = cachedCircleDx;
            int[] cdy = cachedCircleDy;
            if (doOutline) {
                for (int i = 0; i < cdx.length; i++) {
                    int px = cx + cdx[i];
                    int py = cy + cdy[i];
                    graphics.fill(px - 1, py - 1, px + 2, py + 2, outline);
                }
            }
            for (int i = 0; i < cdx.length; i++) {
                int px = cx + cdx[i];
                int py = cy + cdy[i];
                graphics.fill(px, py, px + 1, py + 1, color);
            }
        } else if (style == 4) {
            int r = Math.max(2, gap + size / 2 + 1);
            if (doOutline) {
                graphics.fill(cx - r - 1, cy - r - 1, cx + r + 2, cy - r + 2, outline);
                graphics.fill(cx - r - 1, cy + r - 1, cx + r + 2, cy + r + 2, outline);
                graphics.fill(cx - r - 1, cy - r - 1, cx - r + 2, cy + r + 2, outline);
                graphics.fill(cx + r - 1, cy - r - 1, cx + r + 2, cy + r + 2, outline);
            }
            graphics.fill(cx - r, cy - r, cx + r + 1, cy - r + 1, color);
            graphics.fill(cx - r, cy + r, cx + r + 1, cy + r + 1, color);
            graphics.fill(cx - r, cy - r, cx - r + 1, cy + r + 1, color);
            graphics.fill(cx + r, cy - r, cx + r + 1, cy + r + 1, color);
        }

        if (style == 1 || style == 2 || style == 3 || style == 4) {
            if (doOutline) {
                graphics.fill(cx - half - 1, cy - half - 1, cx - half + thick + 1, cy - half + thick + 1, outline);
            }
            graphics.fill(cx - half, cy - half, cx - half + thick, cy - half + thick, color);
        }
    }

    public static void renderScoreboard(GuiGraphics graphics, Objective objective, boolean previewOutline) {
        Minecraft client = Minecraft.getInstance();
        KpeConfig cfg = KpeClient.config;
        if (cfg == null) return;
        if (client.screen instanceof KpeHudEditScreen && !previewOutline) return;

        Font font = client.font;
        List<Component> labels = SCRATCH_SB_LABELS;
        List<String> nums = SCRATCH_SB_NUMS;
        labels.clear();
        nums.clear();
        Component title;
        if (objective != null) {
            title = objective.getDisplayName();
            Scoreboard sb = objective.getScoreboard();
            List<PlayerScoreEntry> sorted = SCRATCH_SB_SCORES;
            sorted.clear();
            for (PlayerScoreEntry s : sb.listPlayerScores(objective)) {
                if (!s.isHidden()) sorted.add(s);
            }
            sorted.sort((a, b) -> Integer.compare(b.value(), a.value()));
            for (int i = 0; i < Math.min(15, sorted.size()); i++) {
                PlayerScoreEntry s = sorted.get(i);
                PlayerTeam team = sb.getPlayersTeam(s.owner());
                Component baseName = s.display() != null ? s.display() : Component.literal(s.owner());
                labels.add(PlayerTeam.formatNameForTeam(team, baseName));
                nums.add(String.valueOf(s.value()));
            }
        } else if (previewOutline) {
            title = Component.literal("Scoreboard");
            labels.add(Component.literal("KPE Client")); nums.add("3");
            labels.add(Component.literal("Move me anywhere")); nums.add("2");
        } else {
            return;
        }

        int maxW = font.width(title);
        for (int i = 0; i < labels.size(); i++) {
            int rowW = font.width(labels.get(i)) + (cfg.scoreboardHideNumbers ? 0 : 10 + font.width(nums.get(i)));
            maxW = Math.max(maxW, rowW);
        }
        int padX = 6, lineH = 10;
        int boxW = maxW + padX * 2, boxH = (labels.size() + 1) * lineH + 8;
        int sw = graphics.guiWidth(), sh = graphics.guiHeight();
        int x = cfg.scoreboardX >= 0 ? Math.max(0, Math.min(Math.max(0, sw - boxW), cfg.scoreboardX)) : Math.max(0, sw - boxW - 6);
        int y = cfg.scoreboardY >= 0 ? Math.max(0, Math.min(Math.max(0, sh - boxH), cfg.scoreboardY)) : Math.max(0, (sh - boxH) / 2);
        lastScoreboardX = x; lastScoreboardY = y; lastScoreboardW = boxW; lastScoreboardH = boxH;

        graphics.fill(x, y, x + boxW, y + boxH, BG_COLOR);
        graphics.fill(x, y, x + boxW, y + lineH + 4, 0xCC111827);
        drawAccentBar(graphics, x, y, boxW, boxH, sw, sh, cfg.accentColor);
        graphics.drawString(font, title, x + (boxW - font.width(title)) / 2, y + 3, TEXT_COLOR, true);
        int ry = y + lineH + 5;
        for (int i = 0; i < labels.size(); i++) {
            graphics.drawString(font, labels.get(i), x + padX, ry, TEXT_COLOR, true);
            if (!cfg.scoreboardHideNumbers) {
                String n = nums.get(i);
                graphics.drawString(font, n, x + boxW - padX - font.width(n), ry, 0xFFFF5555, true);
            }
            ry += lineH;
        }
        if (previewOutline) drawOutline(graphics, x, y, boxW, boxH, 0xFF10B981);
    }

    private static void renderTargetHud(GuiGraphics graphics, Minecraft client, Font font, KpeConfig cfg, boolean previewOutline) {
        LivingEntity target = KpeClient.getCombatTarget();
        if (target == null && !previewOutline) return;
        int sw = client.getWindow().getGuiScaledWidth();
        int sh = client.getWindow().getGuiScaledHeight();

        String name = target != null ? target.getName().getString() : "Opponent";
        float hp = target != null ? Math.max(0f, target.getHealth()) : 13.5f;
        float maxHp = target != null ? Math.max(1f, target.getMaxHealth()) : 20.0f;
        float abs = target != null ? Math.max(0f, target.getAbsorptionAmount()) : 0.0f;
        float myTotal = client.player != null ? (client.player.getHealth() + client.player.getAbsorptionAmount()) : 20.0f;
        float theirTotal = hp + abs;

        String status;
        int statusCol;
        if (myTotal > theirTotal + 0.5f) {
            status = "WINNING";
            statusCol = 0xFF34D399;
        } else if (theirTotal > myTotal + 0.5f) {
            status = "LOSING";
            statusCol = 0xFFF87171;
        } else {
            status = "TIED";
            statusCol = 0xFFFBBF24;
        }

        int hpT = Math.round(hp * 10f);
        int maxT = Math.round(maxHp * 10f);
        String hpText = (hpT / 10) + "." + (hpT % 10) + " / " + (maxT / 10) + "." + (maxT % 10) + " HP";
        if (abs > 0.05f) {
            int absT = Math.round(abs * 10f);
            hpText = hpText + " (+" + (absT / 10) + "." + (absT % 10) + ")";
        }

        int cardW = Math.max(134, Math.max(font.width(name) + font.width(status) + 24, font.width(hpText) + 18));
        int cardH = 38;
        int x = cfg.targetHudX >= 0 ? Math.max(0, Math.min(Math.max(0, sw - cardW), cfg.targetHudX)) : Math.min(sw - cardW - 6, sw / 2 + 18);
        int y = cfg.targetHudY >= 0 ? Math.max(0, Math.min(Math.max(0, sh - cardH), cfg.targetHudY)) : Math.min(sh - cardH - 6, sh / 2 + 18);
        lastTargetX = x; lastTargetY = y; lastTargetW = cardW; lastTargetH = cardH;

        KpeUiDraw.drawRoundedRect(graphics, x, y, cardW, cardH, 6, 0xB80B1220);
        KpeUiDraw.drawRoundedBorder(graphics, x, y, cardW, cardH, 6, previewOutline ? 0xFFF43F5E : 0x44FFFFFF);
        graphics.drawString(font, name, x + 8, y + 6, TEXT_COLOR, true);
        graphics.drawString(font, status, x + cardW - font.width(status) - 8, y + 6, statusCol, true);

        int barX = x + 8;
        int barY = y + 18;
        int barW = cardW - 16;
        int barH = 6;
        float frac = Math.max(0f, Math.min(1f, hp / maxHp));
        int barCol = frac > 0.6f ? 0xFF10B981 : (frac > 0.3f ? 0xFFF59E0B : 0xFFEF4444);
        KpeUiDraw.drawRoundedRect(graphics, barX, barY, barW, barH, 3, 0x991E293B);
        int fillW = Math.max(frac > 0f ? 4 : 0, Math.round(barW * frac));
        if (fillW > 0) {
            KpeUiDraw.drawRoundedRect(graphics, barX, barY, fillW, barH, 3, barCol);
        }
        graphics.drawString(font, hpText, x + 8, y + 27, 0xFFCBD5E1, true);
    }
}
