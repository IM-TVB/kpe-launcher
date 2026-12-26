package site.kpeclub.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.math.Matrix4f;
import net.minecraft.client.gui.GuiComponent;

public final class KpeUiDraw {
    private static final int MAX_CACHED_RADIUS = 32;
    private static final CornerCache[] CORNER_CACHE = new CornerCache[MAX_CACHED_RADIUS + 1];
    private static int cachedCloseKey = -1;
    private static CloseIconCache cachedCloseIcon = null;

    private KpeUiDraw() {}

private static int scaleAlphaF(int color, float factor) {
        int a = (color >>> 24) & 0xFF;
        int na = Math.max(0, Math.min(255, Math.round(a * factor)));
        return (na << 24) | (color & 0x00FFFFFF);
    }

    private static CornerCache getCorner(int r) {
        if (r <= MAX_CACHED_RADIUS) {
            CornerCache c = CORNER_CACHE[r];
            if (c == null) {
                c = new CornerCache(r);
                CORNER_CACHE[r] = c;
            }
            return c;
        }
        return new CornerCache(r);
    }

    private static CloseIconCache getCloseIcon(int w, int h) {
        int key = (w << 16) ^ (h & 0xFFFF);
        if (cachedCloseIcon == null || cachedCloseKey != key) {
            cachedCloseIcon = new CloseIconCache(w, h);
            cachedCloseKey = key;
        }
        return cachedCloseIcon;
    }

    private static BufferBuilder beginBatch() {
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        RenderSystem.enableBlend();
        RenderSystem.disableTexture();
        RenderSystem.defaultBlendFunc();
        bb.begin(7, DefaultVertexFormat.POSITION_COLOR);
        return bb;
    }

    private static void endBatch() {
        Tesselator.getInstance().end();
        RenderSystem.enableTexture();
        RenderSystem.disableBlend();
    }

    private static void quad(BufferBuilder bb, Matrix4f mat, int x1, int y1, int x2, int y2, int color) {
        if (x2 <= x1 || y2 <= y1) return;
        int a = (color >>> 24) & 0xFF;
        if (a == 0) return;
        int r = (color >>> 16) & 0xFF;
        int g = (color >>> 8) & 0xFF;
        int b = color & 0xFF;
        bb.vertex(mat, (float) x1, (float) y2, 0.0F).color(r, g, b, a).endVertex();
        bb.vertex(mat, (float) x2, (float) y2, 0.0F).color(r, g, b, a).endVertex();
        bb.vertex(mat, (float) x2, (float) y1, 0.0F).color(r, g, b, a).endVertex();
        bb.vertex(mat, (float) x1, (float) y1, 0.0F).color(r, g, b, a).endVertex();
    }

    private static void emitRoundedRect(BufferBuilder bb, Matrix4f mat, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        if (r == 0) {
            quad(bb, mat, x, y, x + w, y + h, color);
            return;
        }
        CornerCache cc = getCorner(r);
        quad(bb, mat, x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            int fullInset = cc.fullInset[i];
            float edgeCov = cc.edgeCov[i];
            if (x + fullInset < x + w - fullInset) {
                quad(bb, mat, x + fullInset, y + i, x + w - fullInset, y + i + 1, color);
                quad(bb, mat, x + fullInset, y + h - 1 - i, x + w - fullInset, y + h - i, color);
            }
            if (fullInset > 0 && edgeCov > 0.05F) {
                int aa = scaleAlphaF(color, edgeCov);
                int lx = x + fullInset - 1;
                int rx = x + w - fullInset;
                quad(bb, mat, lx, y + i, lx + 1, y + i + 1, aa);
                quad(bb, mat, rx, y + i, rx + 1, y + i + 1, aa);
                quad(bb, mat, lx, y + h - 1 - i, lx + 1, y + h - i, aa);
                quad(bb, mat, rx, y + h - 1 - i, rx + 1, y + h - i, aa);
            }
        }
    }

    public static void drawSoftShadow(PoseStack m, int x, int y, int w, int h, int r) {
        Matrix4f mat = m.last().pose();
        BufferBuilder bb = beginBatch();
        emitRoundedRect(bb, mat, x - 3, y - 2, w + 6, h + 6, r + 3, 0x26000000);
        emitRoundedRect(bb, mat, x - 1, y - 1, w + 2, h + 3, r + 1, 0x38000000);
        endBatch();
    }

    public static void drawRoundedRect(PoseStack m, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        if (r == 0) {
            GuiComponent.fill(m, x, y, x + w, y + h, color);
            return;
        }
        Matrix4f mat = m.last().pose();
        BufferBuilder bb = beginBatch();
        emitRoundedRect(bb, mat, x, y, w, h, r, color);
        endBatch();
    }

    public static void drawRoundedTop(PoseStack m, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        if (r == 0) {
            GuiComponent.fill(m, x, y, x + w, y + h, color);
            return;
        }
        CornerCache cc = getCorner(r);
        Matrix4f mat = m.last().pose();
        BufferBuilder bb = beginBatch();
        quad(bb, mat, x, y + r, x + w, y + h, color);
        for (int i = 0; i < r; i++) {
            int fullInset = cc.fullInset[i];
            float edgeCov = cc.edgeCov[i];
            if (x + fullInset < x + w - fullInset) {
                quad(bb, mat, x + fullInset, y + i, x + w - fullInset, y + i + 1, color);
            }
            if (fullInset > 0 && edgeCov > 0.05F) {
                int aa = scaleAlphaF(color, edgeCov);
                int lx = x + fullInset - 1;
                int rx = x + w - fullInset;
                quad(bb, mat, lx, y + i, lx + 1, y + i + 1, aa);
                quad(bb, mat, rx, y + i, rx + 1, y + i + 1, aa);
            }
        }
        endBatch();
    }

    public static void drawRoundedBottomLeft(PoseStack m, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        if (r == 0) {
            GuiComponent.fill(m, x, y, x + w, y + h, color);
            return;
        }
        CornerCache cc = getCorner(r);
        Matrix4f mat = m.last().pose();
        BufferBuilder bb = beginBatch();
        quad(bb, mat, x, y, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            int fullInset = cc.fullInset[i];
            float edgeCov = cc.edgeCov[i];
            quad(bb, mat, x + fullInset, y + h - 1 - i, x + w, y + h - i, color);
            if (fullInset > 0 && edgeCov > 0.05F) {
                int aa = scaleAlphaF(color, edgeCov);
                int lx = x + fullInset - 1;
                quad(bb, mat, lx, y + h - 1 - i, lx + 1, y + h - i, aa);
            }
        }
        endBatch();
    }

    public static void drawRoundedBorder(PoseStack m, int x, int y, int w, int h, int r, int color) {
        if (w <= 1 || h <= 1) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        Matrix4f mat = m.last().pose();
        BufferBuilder bb = beginBatch();
        quad(bb, mat, x + r, y, x + w - r, y + 1, color);
        quad(bb, mat, x + r, y + h - 1, x + w - r, y + h, color);
        quad(bb, mat, x, y + r, x + 1, y + h - r, color);
        quad(bb, mat, x + w - 1, y + r, x + w, y + h - r, color);
        if (r > 0) {
            CornerCache cc = getCorner(r);
            int count = cc.borderCount;
            for (int k = 0; k < count; k++) {
                int ix = cc.borderIx[k];
                int iy = cc.borderIy[k];
                int c = scaleAlphaF(color, cc.borderCov[k]);
                quad(bb, mat, x + ix, y + iy, x + ix + 1, y + iy + 1, c);
                quad(bb, mat, x + w - 1 - ix, y + iy, x + w - ix, y + iy + 1, c);
                quad(bb, mat, x + ix, y + h - 1 - iy, x + ix + 1, y + h - iy, c);
                quad(bb, mat, x + w - 1 - ix, y + h - 1 - iy, x + w - ix, y + h - iy, c);
            }
        }
        endBatch();
    }

    public static void drawCloseIcon(PoseStack m, int x, int y, int w, int h, int color) {
        CloseIconCache ic = getCloseIcon(w, h);
        Matrix4f mat = m.last().pose();
        BufferBuilder bb = beginBatch();
        for (int k = 0; k < ic.count; k++) {
            int px = x + ic.dx[k];
            int py = y + ic.dy[k];
            quad(bb, mat, px, py, px + 1, py + 1, scaleAlphaF(color, ic.cov[k]));
        }
        endBatch();
    }

    private static double distToSegment(double px, double py, double x1, double y1, double x2, double y2) {
        double vx = x2 - x1, vy = y2 - y1;
        double wx = px - x1, wy = py - y1;
        double len2 = vx * vx + vy * vy;
        double t = len2 > 0.0 ? Math.max(0.0, Math.min(1.0, (wx * vx + wy * vy) / len2)) : 0.0;
        double dx = px - (x1 + t * vx);
        double dy = py - (y1 + t * vy);
        return Math.sqrt(dx * dx + dy * dy);
    }

    private static final class CornerCache {
        final int[] fullInset;
        final float[] edgeCov;
        final int[] borderIx;
        final int[] borderIy;
        final float[] borderCov;
        final int borderCount;

        CornerCache(int r) {
            this.fullInset = new int[r];
            this.edgeCov = new float[r];
            for (int i = 0; i < r; i++) {
                double dy = r - i - 0.5;
                double dx = Math.sqrt(Math.max(0.0, r * r - dy * dy));
                double exactInset = r - dx;
                int fi = (int) Math.ceil(exactInset);
                this.fullInset[i] = fi;
                this.edgeCov[i] = (float) (fi - exactInset);
            }

            int cap = Math.max(4, r * 4);
            int[] tmpIx = new int[cap];
            int[] tmpIy = new int[cap];
            float[] tmpCov = new float[cap];
            int cnt = 0;
            double target = r - 0.5;
            for (int iy = 0; iy < r; iy++) {
                double cy = r - iy - 0.5;
                for (int ix = 0; ix < r; ix++) {
                    double cx = r - ix - 0.5;
                    double dist = Math.sqrt(cx * cx + cy * cy);
                    double cov = 1.0 - Math.abs(dist - target);
                    if (cov > 0.06) {
                        if (cnt == tmpIx.length) {
                            int nc = tmpIx.length * 2;
                            tmpIx = java.util.Arrays.copyOf(tmpIx, nc);
                            tmpIy = java.util.Arrays.copyOf(tmpIy, nc);
                            tmpCov = java.util.Arrays.copyOf(tmpCov, nc);
                        }
                        tmpIx[cnt] = ix;
                        tmpIy[cnt] = iy;
                        tmpCov[cnt] = (float) Math.min(1.0, cov);
                        cnt++;
                    }
                }
            }
            this.borderIx = tmpIx;
            this.borderIy = tmpIy;
            this.borderCov = tmpCov;
            this.borderCount = cnt;
        }
    }

    private static final class CloseIconCache {
        final int[] dx;
        final int[] dy;
        final float[] cov;
        final int count;

        CloseIconCache(int w, int h) {
            double cx = w * 0.5;
            double cy = h * 0.5;
            double half = Math.max(2.5, Math.min(w, h) * 0.19);
            double stroke = 0.85;
            int minX = (int) Math.floor(cx - half - 2);
            int maxX = (int) Math.ceil(cx + half + 2);
            int minY = (int) Math.floor(cy - half - 2);
            int maxY = (int) Math.ceil(cy + half + 2);
            int maxPts = Math.max(16, (maxX - minX + 1) * (maxY - minY + 1));
            int[] tx = new int[maxPts];
            int[] ty = new int[maxPts];
            float[] tc = new float[maxPts];
            int cnt = 0;
            for (int py = minY; py <= maxY; py++) {
                double pdy = (py + 0.5) - cy;
                for (int px = minX; px <= maxX; px++) {
                    double pdx = (px + 0.5) - cx;
                    double d1 = distToSegment(pdx, pdy, -half, -half, half, half);
                    double d2 = distToSegment(pdx, pdy, -half, half, half, -half);
                    double d = Math.min(d1, d2);
                    double c = Math.max(0.0, Math.min(1.0, stroke + 0.6 - d));
                    if (c > 0.06) {
                        tx[cnt] = px;
                        ty[cnt] = py;
                        tc[cnt] = (float) c;
                        cnt++;
                    }
                }
            }
            this.dx = tx;
            this.dy = ty;
            this.cov = tc;
            this.count = cnt;
        }
    }
}
