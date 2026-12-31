package com.chazweimer.spacexworks.client.gui;

import net.minecraft.client.gui.GuiGraphics;

/**
 * Small in-house GUI drawing kit: dark panels with thin neon accent borders, status lights, gauges, tank bars with a
 * shimmering liquid surface, and line charts with an area fill. Everything is drawn with {@link GuiGraphics#fill}
 * rectangles, so no new textures or mods are needed. Colors are ARGB.
 */
public final class GuiDraw {
    private GuiDraw() {}

    public static final int BACKDROP = 0xF00A0E14;
    public static final int PANEL = 0xFF111823;
    public static final int PANEL_INNER = 0xFF0C121B;
    public static final int BORDER = 0xFF243244;
    public static final int ACCENT = 0xFF35D6FF;      // cyan
    public static final int ACCENT_DIM = 0xFF1B6E86;
    public static final int TEXT = 0xFFD6E2EE;
    public static final int TEXT_DIM = 0xFF7C8DA0;
    public static final int GREEN = 0xFF3DFF9A;
    public static final int AMBER = 0xFFFFB23D;
    public static final int RED = 0xFFFF4D5A;
    public static final int LOX = 0xFF7FC8FF;
    public static final int CH4 = 0xFFFFA552;
    public static final int STEEL = 0xFFB9C3CC;
    public static final int STEEL_DARK = 0xFF6E7A86;

    public static int withAlpha(int argb, float alpha) {
        int a = (int) (((argb >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, alpha)));
        return (a << 24) | (argb & 0xFFFFFF);
    }

    public static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int ca = (a >>> shift) & 0xFF;
            int cb = (b >>> shift) & 0xFF;
            out |= (Math.round(ca + (cb - ca) * t) & 0xFF) << shift;
        }
        return out;
    }

    /** Full screen background behind the console: near-black with faint grid lines. */
    public static void backdrop(GuiGraphics g, int x, int y, int w, int h, float alpha) {
        g.fillGradient(x, y, x + w, y + h, withAlpha(0xFF0D141E, alpha), withAlpha(BACKDROP, alpha));
        int grid = withAlpha(0xFF16202C, alpha);
        for (int gx = x + 8; gx < x + w; gx += 8) g.fill(gx, y + 1, gx + 1, y + h - 1, grid);
        for (int gy = y + 8; gy < y + h; gy += 8) g.fill(x + 1, gy, x + w - 1, gy + 1, grid);
        outline(g, x, y, w, h, withAlpha(ACCENT_DIM, alpha));
        brackets(g, x, y, w, h, withAlpha(ACCENT, alpha), 6);
    }

    public static void outline(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    /** Corner brackets, a small mission-control detail. */
    public static void brackets(GuiGraphics g, int x, int y, int w, int h, int color, int len) {
        g.fill(x, y, x + len, y + 1, color);
        g.fill(x, y, x + 1, y + len, color);
        g.fill(x + w - len, y, x + w, y + 1, color);
        g.fill(x + w - 1, y, x + w, y + len, color);
        g.fill(x, y + h - 1, x + len, y + h, color);
        g.fill(x, y + h - len, x + 1, y + h, color);
        g.fill(x + w - len, y + h - 1, x + w, y + h, color);
        g.fill(x + w - 1, y + h - len, x + w, y + h, color);
    }

    /** Dark panel with a thin border and a short accent line at the top-left. */
    public static void panel(GuiGraphics g, int x, int y, int w, int h, int accent, float alpha) {
        g.fill(x, y, x + w, y + h, withAlpha(PANEL, alpha));
        outline(g, x, y, w, h, withAlpha(BORDER, alpha));
        g.fill(x + 1, y, x + Math.min(w - 1, 18), y + 1, withAlpha(accent, alpha));
        g.fill(x, y + 1, x + 1, y + Math.min(h - 1, 8), withAlpha(accent, alpha));
    }

    /** Round-ish status light: a filled square with a lighter core and a soft halo when lit. */
    public static void light(GuiGraphics g, int x, int y, int color, boolean lit, float pulse, float alpha) {
        if (lit) {
            int halo = withAlpha(color, alpha * 0.18f * (0.6f + 0.4f * pulse));
            g.fill(x - 2, y - 1, x + 7, y + 6, halo);
            g.fill(x - 1, y - 2, x + 6, y + 7, halo);
        }
        g.fill(x, y, x + 5, y + 5, withAlpha(lit ? color : 0xFF2A3542, alpha));
        g.fill(x + 1, y + 1, x + 3, y + 3, withAlpha(lit ? mix(color, 0xFFFFFFFF, 0.45f) : 0xFF3A4654, alpha));
    }

    /** Horizontal segmented gauge. */
    public static void segments(GuiGraphics g, int x, int y, int w, int h, float frac, int segments, int color, float alpha) {
        frac = Math.max(0f, Math.min(1f, frac));
        int gap = 1;
        int segW = Math.max(1, (w - gap * (segments - 1)) / segments);
        for (int i = 0; i < segments; i++) {
            int sx = x + i * (segW + gap);
            float lo = i / (float) segments;
            boolean on = frac > lo + 0.001f;
            g.fill(sx, y, sx + segW, y + h, withAlpha(on ? color : 0xFF1C2632, alpha));
            if (on) g.fill(sx, y, sx + segW, y + 1, withAlpha(mix(color, 0xFFFFFFFF, 0.4f), alpha));
        }
    }

    /**
     * Vertical tank bar with a vertical gradient fill and a shimmering liquid surface.
     *
     * @param time seconds, drives the surface wave
     */
    public static void tank(GuiGraphics g, int x, int y, int w, int h, float frac, int color, float time, float alpha) {
        frac = Math.max(0f, Math.min(1f, frac));
        g.fill(x, y, x + w, y + h, withAlpha(0xFF070B10, alpha));
        outline(g, x, y, w, h, withAlpha(BORDER, alpha));
        int innerTop = y + 1, innerBottom = y + h - 1, innerH = innerBottom - innerTop;
        int fillH = Math.round(innerH * frac);
        if (fillH > 0) {
            int top = innerBottom - fillH;
            g.fillGradient(x + 1, top, x + w - 1, innerBottom, withAlpha(mix(color, 0xFFFFFFFF, 0.15f), alpha * 0.95f),
                    withAlpha(mix(color, 0xFF000000, 0.35f), alpha * 0.95f));
            // shimmering surface: per-column sine offset
            for (int cx = x + 1; cx < x + w - 1; cx++) {
                int off = frac >= 0.999f ? 0 : Math.round((float) Math.sin(time * 3.0f + cx * 0.9f) * 0.8f);
                int sy = Math.max(innerTop, Math.min(innerBottom - 1, top + off));
                g.fill(cx, sy, cx + 1, sy + 1, withAlpha(mix(color, 0xFFFFFFFF, 0.7f), alpha));
            }
            // glass highlight stripe
            g.fill(x + 2, top + 1, x + 3, innerBottom, withAlpha(0xFFFFFFFF, alpha * 0.12f));
        }
        // quarter ticks
        for (int q = 1; q < 4; q++) {
            int ty = innerBottom - innerH * q / 4;
            g.fill(x + w - 3, ty, x + w - 1, ty + 1, withAlpha(TEXT_DIM, alpha * 0.8f));
        }
    }

    /**
     * Line chart with grid lines, translucent area fill and a lit dot on the latest sample.
     *
     * @param values ring contents in order, oldest first
     * @param count  number of valid samples
     * @param max    value mapped to the top of the chart
     */
    public static void chart(GuiGraphics g, int x, int y, int w, int h, float[] values, int count, int capacity, float max,
                             int color, float alpha) {
        g.fill(x, y, x + w, y + h, withAlpha(PANEL_INNER, alpha));
        outline(g, x, y, w, h, withAlpha(BORDER, alpha));
        for (int i = 1; i < 4; i++) {
            int gy = y + h * i / 4;
            g.fill(x + 1, gy, x + w - 1, gy + 1, withAlpha(0xFF1A2533, alpha));
        }
        if (count <= 0 || max <= 0) return;
        int n = Math.min(count, capacity);
        int prevX = 0, prevY = 0;
        for (int i = 0; i < n; i++) {
            float v = Math.max(0f, Math.min(1f, values[i] / max));
            int px = x + 1 + Math.round((w - 3) * (i / (float) Math.max(1, capacity - 1)));
            int py = y + h - 2 - Math.round((h - 3) * v);
            g.fill(px, py + 2, px + 1, y + h - 1, withAlpha(color, alpha * 0.16f));
            if (i > 0) {
                int steps = Math.max(1, px - prevX);
                for (int s = 0; s <= steps; s++) {
                    int lx = prevX + s;
                    int ly = prevY + Math.round((py - prevY) * (s / (float) steps));
                    g.fill(lx, ly, lx + 1, ly + 2, withAlpha(color, alpha));
                }
            }
            prevX = px;
            prevY = py;
        }
        g.fill(prevX - 1, prevY - 1, prevX + 2, prevY + 2, withAlpha(mix(color, 0xFFFFFFFF, 0.5f), alpha));
    }

    /** Horizontal scanlines over a rectangle, for the boot screen. */
    public static void scanlines(GuiGraphics g, int x, int y, int w, int h, float alpha) {
        int c = withAlpha(0xFF000000, alpha);
        for (int sy = y; sy < y + h; sy += 3) g.fill(x, sy, x + w, sy + 1, c);
    }
}
