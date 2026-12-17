package pl.bartek.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Male narzedzia do rysowania: zaokraglone prostokaty, linie, skalowany tekst. */
public final class Draw {
    private Draw() {}

    public static int argb(int rgb, float a) {
        int al = Math.round(Math.max(0f, Math.min(1f, a)) * 255f);
        return (al << 24) | (rgb & 0xFFFFFF);
    }

    public static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    public static int lerpArgb(int a, int b, float t) {
        int aa = Math.round(((a >>> 24) & 255) * (1 - t) + ((b >>> 24) & 255) * t);
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return (aa << 24) | (r << 16) | (g << 8) | bl;
    }

    private static int inset(int i, int r) {
        double dy = r - i - 0.5;
        double dx = Math.sqrt(Math.max(0, (double) r * r - dy * dy));
        return (int) Math.round(r - dx);
    }

    private static int clampR(int r, int w, int h) {
        return Math.max(0, Math.min(r, Math.min(w, h) / 2));
    }

    public static void rrect(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        rrectV(g, x, y, w, h, r, color, color);
    }

    /** Zaokraglony prostokat z pionowym gradientem (ARGB gora -> dol). */
    public static void rrectV(GuiGraphics g, int x, int y, int w, int h, int r, int top, int bottom) {
        r = clampR(r, w, h);
        for (int row = 0; row < h; row++) {
            int in = 0;
            if (r > 0) {
                if (row < r) in = inset(row, r);
                else if (row >= h - r) in = inset(h - 1 - row, r);
            }
            int c = top == bottom ? top : lerpArgb(top, bottom, row / (float) Math.max(1, h - 1));
            g.fill(x + in, y + row, x + w - in, y + row + 1, c);
        }
    }

    public static void rrectOutline(GuiGraphics g, int x, int y, int w, int h, int r, int c) {
        r = clampR(r, w, h);
        if (r == 0) { g.renderOutline(x, y, w, h, c); return; }
        for (int i = 0; i < r; i++) {
            int in = inset(i, r);
            if (i == 0) {
                g.fill(x + in, y, x + w - in, y + 1, c);
                g.fill(x + in, y + h - 1, x + w - in, y + h, c);
            } else {
                int seg = Math.max(1, inset(i - 1, r) - in);
                g.fill(x + in, y + i, x + in + seg, y + i + 1, c);
                g.fill(x + w - in - seg, y + i, x + w - in, y + i + 1, c);
                g.fill(x + in, y + h - 1 - i, x + in + seg, y + h - i, c);
                g.fill(x + w - in - seg, y + h - 1 - i, x + w - in, y + h - i, c);
            }
        }
        g.fill(x, y + r, x + 1, y + h - r, c);
        g.fill(x + w - 1, y + r, x + w, y + h - r, c);
    }

    public static void line(GuiGraphics g, float x0, float y0, float x1, float y1, int color, int th) {
        float dx = x1 - x0, dy = y1 - y0;
        int steps = (int) Math.max(Math.abs(dx), Math.abs(dy));
        if (steps <= 0) return;
        steps = Math.min(steps, 4000);
        for (int i = 0; i <= steps; i++) {
            int px = Math.round(x0 + dx * i / steps);
            int py = Math.round(y0 + dy * i / steps);
            if (px < -50 || py < -50 || px > 5000 || py > 5000) continue;
            g.fill(px, py, px + th, py + th, color);
        }
    }

    public static void text(GuiGraphics g, Font f, String s, float x, float y, int color, float sc) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0f);
        g.pose().scale(sc, sc, 1f);
        g.drawString(f, s, 0, 0, color, false);
        g.pose().popPose();
    }

    public static float width(Font f, String s, float sc) { return f.width(s) * sc; }

    public static void centered(GuiGraphics g, Font f, String s, float cx, float y, int color, float sc) {
        text(g, f, s, cx - width(f, s, sc) / 2f, y, color, sc);
    }
}
