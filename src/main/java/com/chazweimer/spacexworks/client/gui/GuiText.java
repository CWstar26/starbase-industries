package com.chazweimer.spacexworks.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Text helpers for the GUI kit: plain, centered, right-aligned, shrink-to-fit, and a soft shadow. */
public final class GuiText {
    private GuiText() {}

    public static void draw(GuiGraphics g, Font font, String s, int x, int y, int color, float alpha) {
        g.drawString(font, s, x, y, GuiDraw.withAlpha(color, alpha), false);
    }

    public static void shadow(GuiGraphics g, Font font, String s, int x, int y, int color, float alpha) {
        g.drawString(font, s, x + 1, y + 1, GuiDraw.withAlpha(0xFF000000, alpha * 0.6f), false);
        g.drawString(font, s, x, y, GuiDraw.withAlpha(color, alpha), false);
    }

    public static void center(GuiGraphics g, Font font, String s, int cx, int y, int color, float alpha) {
        g.drawString(font, s, cx - font.width(s) / 2, y, GuiDraw.withAlpha(color, alpha), false);
    }

    public static void right(GuiGraphics g, Font font, String s, int rx, int y, int color, float alpha) {
        g.drawString(font, s, rx - font.width(s), y, GuiDraw.withAlpha(color, alpha), false);
    }

    /** Draws text scaled down only if it is wider than {@code maxWidth}; scale snaps to half steps to stay crisp. */
    public static void fit(GuiGraphics g, Font font, String s, int x, int y, int maxWidth, int color, float alpha) {
        int w = font.width(s);
        if (w <= maxWidth) {
            draw(g, font, s, x, y, color, alpha);
            return;
        }
        float scale = Math.max(0.5f, (float) Math.floor(maxWidth * 2f / w) / 2f);
        g.pose().pushPose();
        g.pose().translate(x, y + (1f - scale) * 4f, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, s, 0, 0, GuiDraw.withAlpha(color, alpha), false);
        g.pose().popPose();
    }

    /** Scaled text centered on {@code cx}, used for the big clock. */
    public static void scaledCenter(GuiGraphics g, Font font, String s, int cx, int y, float scale, int color, float alpha) {
        g.pose().pushPose();
        g.pose().translate(cx, y, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, s, -font.width(s) / 2, 0, GuiDraw.withAlpha(color, alpha), false);
        g.pose().popPose();
    }

    public static int width(Font font, String s) {
        return font.width(Component.literal(s));
    }
}
