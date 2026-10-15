package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.sideconfig.FaceMode;
import com.chazweimer.spacexworks.sideconfig.RelativeFace;
import com.chazweimer.spacexworks.sideconfig.SideConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * B1: Mekanism-style side-configuration sub-window, drawn with Graphics Lead's B3 widgets (art/GUI_ATLAS.md):
 * a tab on the machine GUI's right edge opens a 104x96 panel with the unfolded cube; clicking a face cycles it
 * input -> output -> off. Faces are labelled relative to the block's front (compass letters for blocks without one).
 */
public final class SideConfigPanel {
    public static final ResourceLocation WIDGETS = SpaceXWorks.id("textures/gui/widgets.png");
    private static final int PANEL_W = 104, PANEL_H = 96, TAB = 22, FACE = 16, CLOSE = 9;
    private static final int[][] GRID = {{1, 0}, {0, 1}, {1, 1}, {2, 1}, {3, 1}, {1, 2}}; // RelativeFace order: top, left, front, right, back, bottom

    /** One configurable block: a title, its front face (-1 none) and its face modes (client copy). */
    public interface Target {
        String title();
        int front();
        FaceMode mode(int face);
    }

    private final Supplier<List<Target>> targets;
    private final IntConsumer send;
    private boolean open;
    private int selected;
    private int left, top, width;

    public SideConfigPanel(Supplier<List<Target>> targets, IntConsumer send) {
        this.targets = targets;
        this.send = send;
    }

    public void layout(int guiLeft, int guiTop, int guiWidth) {
        left = guiLeft;
        top = guiTop;
        width = guiWidth;
    }

    public boolean isOpen() {
        return open;
    }

    private int tabX() { return left + width - 2; }
    private int tabY() { return top + 4; }
    private int panelX() { return left + (width - PANEL_W) / 2; }
    private int panelY() { return top + 14; }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** True when the mouse is over the tab or the open panel (the screen should then skip slot tooltips). */
    public boolean isOver(double mx, double my) {
        return in(mx, my, tabX(), tabY(), TAB, TAB) || (open && in(mx, my, panelX(), panelY(), PANEL_W, PANEL_H));
    }

    private static int absolute(RelativeFace rf, int front) {
        return rf.toAbsolute(front >= 0 ? front : SideConfig.NORTH);
    }

    private static String letter(RelativeFace rf, int front) {
        return front >= 0 ? rf.letter() : RelativeFace.compassLetter(absolute(rf, front));
    }

    private static String faceName(RelativeFace rf, int front) {
        return front >= 0 ? rf.label() : RelativeFace.compassLabel(absolute(rf, front));
    }

    public void render(GuiGraphics g, int mx, int my) {
        Font font = Minecraft.getInstance().font;
        g.pose().pushPose();
        g.pose().translate(0, 0, 400); // above slot items
        g.blit(WIDGETS, tabX(), tabY(), open ? 136 : 112, 150, TAB, TAB, 256, 256);
        if (!open) {
            g.pose().popPose();
            if (in(mx, my, tabX(), tabY(), TAB, TAB)) {
                g.renderTooltip(font, Component.translatable("gui.spacexworks.side_config"), mx, my);
            }
            return;
        }
        List<Target> list = targets.get();
        int px = panelX(), py = panelY();
        g.blit(WIDGETS, px, py, 0, 128, PANEL_W, PANEL_H, 256, 256);
        g.blit(WIDGETS, px + 92, py + 6, 92, 134, CLOSE, CLOSE, 256, 256);
        if (list.isEmpty()) {
            g.drawString(font, Component.translatable("gui.spacexworks.side_config_none"), px + 6, py + 8, 0x404040, false);
            g.pose().popPose();
            return;
        }
        selected = Math.floorMod(selected, list.size());
        Target t = list.get(selected);
        String title = list.size() > 1 ? t.title() + " " + (selected + 1) + "/" + list.size() : t.title();
        if (list.size() > 1) {
            g.drawString(font, "<", px + 5, py + 8, 0x404040, false);
            g.drawString(font, ">", px + 82, py + 8, 0x404040, false);
            g.drawString(font, font.plainSubstrByWidth(title, 66), px + 13, py + 8, 0x404040, false);
        } else {
            g.drawString(font, font.plainSubstrByWidth(title, 84), px + 6, py + 8, 0x404040, false);
        }
        String hover = null;
        for (RelativeFace rf : RelativeFace.values()) {
            int[] cell = GRID[rf.ordinal()];
            int fx = px + 26 + cell[0] * 18, fy = py + 22 + cell[1] * 18;
            FaceMode mode = t.mode(absolute(rf, t.front()));
            int u = switch (mode) { case INPUT -> 112; case OUTPUT -> 130; case OFF -> 148; };
            g.blit(WIDGETS, fx, fy, u, 128, FACE, FACE, 256, 256);
            if (in(mx, my, fx, fy, FACE, FACE)) {
                g.blit(WIDGETS, fx, fy, 166, 128, FACE, FACE, 256, 256);
                hover = faceName(rf, t.front()) + ": " + mode.label();
            }
            String l = letter(rf, t.front());
            g.drawString(font, l, fx + (FACE - font.width(l)) / 2 + 1, fy + 4, 0xFFFFFF, true);
        }
        g.pose().popPose();
        if (hover != null) {
            g.renderTooltip(font, Component.literal(hover), mx, my);
        }
    }

    /** Handles a click; true when it was on the tab or the panel (consumed). */
    public boolean mouseClicked(double mx, double my) {
        if (in(mx, my, tabX(), tabY(), TAB, TAB)) {
            open = !open;
            return true;
        }
        if (!open) {
            return false;
        }
        int px = panelX(), py = panelY();
        if (!in(mx, my, px, py, PANEL_W, PANEL_H)) {
            return false;
        }
        if (in(mx, my, px + 92, py + 6, CLOSE, CLOSE)) {
            open = false;
            return true;
        }
        List<Target> list = targets.get();
        if (list.isEmpty()) {
            return true;
        }
        if (list.size() > 1 && in(mx, my, px + 3, py + 6, 9, 11)) {
            selected = Math.floorMod(selected - 1, list.size());
            return true;
        }
        if (list.size() > 1 && in(mx, my, px + 80, py + 6, 9, 11)) {
            selected = Math.floorMod(selected + 1, list.size());
            return true;
        }
        selected = Math.floorMod(selected, list.size());
        Target t = list.get(selected);
        for (RelativeFace rf : RelativeFace.values()) {
            int[] cell = GRID[rf.ordinal()];
            if (in(mx, my, px + 26 + cell[0] * 18, py + 22 + cell[1] * 18, FACE, FACE)) {
                send.accept(SideConfig.buttonId(selected, absolute(rf, t.front())));
                return true;
            }
        }
        return true;
    }

    /** A target backed by a client-side block entity that hosts a side config. */
    public static Target of(String title, net.minecraft.world.level.block.entity.BlockEntity be) {
        return new Target() {
            @Override public String title() { return title; }
            @Override public int front() { return com.chazweimer.spacexworks.sideconfig.SideConfigHost.front(be.getBlockState()); }
            @Override public FaceMode mode(int face) {
                return be instanceof com.chazweimer.spacexworks.sideconfig.SideConfigHost host ? host.sideConfig().get(face) : FaceMode.DEFAULT;
            }
        };
    }
}
