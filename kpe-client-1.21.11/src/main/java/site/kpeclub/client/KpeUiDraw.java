package site.kpeclub.client;

import net.minecraft.client.gui.GuiGraphics;

import java.util.Arrays;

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

    public static void drawSoftShadow(GuiGraphics g, int x, int y, int w, int h, int r) {
        // Single crisp shadow pass halves GuiRenderState allocations per panel
        drawRoundedRect(g, x - 2, y - 1, w + 4, h + 4, r + 2, 0x3D000000);
    }

    public static void drawRoundedRect(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        if (r == 0) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        CornerCache cc = getCorner(r);
        g.fill(x, y + r, x + w, y + h - r, color);
        for (int s = 0; s < cc.stripCount; s++) {
            int inset = cc.stripInset[s];
            if (x + inset < x + w - inset) {
                int y0 = cc.stripY0[s];
                int y1 = cc.stripY1[s];
                g.fill(x + inset, y + y0, x + w - inset, y + y1, color);
                g.fill(x + inset, y + h - y1, x + w - inset, y + h - y0, color);
            }
        }
        for (int e = 0; e < cc.edgeCount; e++) {
            int i = cc.edgeRow[e];
            int fullInset = cc.edgeInset[e];
            int aa = scaleAlphaF(color, cc.edgeCov[e]);
            int lx = x + fullInset - 1;
            int rx = x + w - fullInset;
            g.fill(lx, y + i, lx + 1, y + i + 1, aa);
            g.fill(rx, y + i, rx + 1, y + i + 1, aa);
            g.fill(lx, y + h - 1 - i, lx + 1, y + h - i, aa);
            g.fill(rx, y + h - 1 - i, rx + 1, y + h - i, aa);
        }
    }

    public static void drawRoundedTop(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        if (r == 0) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        CornerCache cc = getCorner(r);
        g.fill(x, y + r, x + w, y + h, color);
        for (int s = 0; s < cc.stripCount; s++) {
            int inset = cc.stripInset[s];
            if (x + inset < x + w - inset) {
                g.fill(x + inset, y + cc.stripY0[s], x + w - inset, y + cc.stripY1[s], color);
            }
        }
        for (int e = 0; e < cc.edgeCount; e++) {
            int i = cc.edgeRow[e];
            int fullInset = cc.edgeInset[e];
            int aa = scaleAlphaF(color, cc.edgeCov[e]);
            int lx = x + fullInset - 1;
            int rx = x + w - fullInset;
            g.fill(lx, y + i, lx + 1, y + i + 1, aa);
            g.fill(rx, y + i, rx + 1, y + i + 1, aa);
        }
    }

    public static void drawRoundedBottomLeft(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        if (r == 0) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        CornerCache cc = getCorner(r);
        g.fill(x, y, x + w, y + h - r, color);
        for (int s = 0; s < cc.stripCount; s++) {
            int inset = cc.stripInset[s];
            int y0 = cc.stripY0[s];
            int y1 = cc.stripY1[s];
            g.fill(x + inset, y + h - y1, x + w, y + h - y0, color);
        }
        for (int e = 0; e < cc.edgeCount; e++) {
            int i = cc.edgeRow[e];
            int fullInset = cc.edgeInset[e];
            int aa = scaleAlphaF(color, cc.edgeCov[e]);
            int lx = x + fullInset - 1;
            g.fill(lx, y + h - 1 - i, lx + 1, y + h - i, aa);
        }
    }

    public static void drawRoundedBorder(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        if (w <= 1 || h <= 1) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        g.fill(x + r, y, x + w - r, y + 1, color);
        g.fill(x + r, y + h - 1, x + w - r, y + h, color);
        g.fill(x, y + r, x + 1, y + h - r, color);
        g.fill(x + w - 1, y + r, x + w, y + h - r, color);
        if (r == 0) return;
        CornerCache cc = getCorner(r);
        int count = cc.borderCount;
        for (int k = 0; k < count; k++) {
            int ix = cc.borderIx[k];
            int iy = cc.borderIy[k];
            int c = scaleAlphaF(color, cc.borderCov[k]);
            g.fill(x + ix, y + iy, x + ix + 1, y + iy + 1, c);
            g.fill(x + w - 1 - ix, y + iy, x + w - ix, y + iy + 1, c);
            g.fill(x + ix, y + h - 1 - iy, x + ix + 1, y + h - iy, c);
            g.fill(x + w - 1 - ix, y + h - 1 - iy, x + w - ix, y + h - iy, c);
        }
    }

    public static void drawCloseIcon(GuiGraphics g, int x, int y, int w, int h, int color) {
        CloseIconCache ic = getCloseIcon(w, h);
        for (int k = 0; k < ic.count; k++) {
            int px = x + ic.dx[k];
            int py = y + ic.dy[k];
            g.fill(px, py, px + 1, py + 1, scaleAlphaF(color, ic.cov[k]));
        }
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
        final int[] stripY0;
        final int[] stripY1;
        final int[] stripInset;
        final int stripCount;

        final int[] edgeRow;
        final int[] edgeInset;
        final float[] edgeCov;
        final int edgeCount;

        final int[] borderIx;
        final int[] borderIy;
        final float[] borderCov;
        final int borderCount;

        CornerCache(int r) {
            int[] sy0 = new int[r];
            int[] sy1 = new int[r];
            int[] sinset = new int[r];
            int sc = 0;

            int[] erow = new int[r];
            int[] einset = new int[r];
            float[] ecov = new float[r];
            int ec = 0;

            for (int i = 0; i < r; i++) {
                double dy = r - i - 0.5;
                double dx = Math.sqrt(Math.max(0.0, r * r - dy * dy));
                double exactInset = r - dx;
                int fi = (int) Math.ceil(exactInset);
                float cov = (float) (fi - exactInset);

                if (sc > 0 && sinset[sc - 1] == fi && sy1[sc - 1] == i) {
                    sy1[sc - 1] = i + 1;
                } else {
                    sy0[sc] = i;
                    sy1[sc] = i + 1;
                    sinset[sc] = fi;
                    sc++;
                }

                if (fi > 0 && cov > 0.12F) {
                    erow[ec] = i;
                    einset[ec] = fi;
                    ecov[ec] = cov;
                    ec++;
                }
            }

            this.stripY0 = Arrays.copyOf(sy0, sc);
            this.stripY1 = Arrays.copyOf(sy1, sc);
            this.stripInset = Arrays.copyOf(sinset, sc);
            this.stripCount = sc;

            this.edgeRow = Arrays.copyOf(erow, ec);
            this.edgeInset = Arrays.copyOf(einset, ec);
            this.edgeCov = Arrays.copyOf(ecov, ec);
            this.edgeCount = ec;

            int cap = Math.max(4, r * 3);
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
                    if (cov > 0.16) {
                        if (cnt == tmpIx.length) {
                            int nc = tmpIx.length * 2;
                            tmpIx = Arrays.copyOf(tmpIx, nc);
                            tmpIy = Arrays.copyOf(tmpIy, nc);
                            tmpCov = Arrays.copyOf(tmpCov, nc);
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
                    if (c > 0.14) {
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
