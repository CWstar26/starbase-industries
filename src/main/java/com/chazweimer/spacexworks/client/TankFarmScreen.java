package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.fueling.Phase2Tuning;
import com.chazweimer.spacexworks.fueling.TankFarmBlockEntity;
import com.chazweimer.spacexworks.fueling.TankFarmMenu;
import com.chazweimer.spacexworks.processing.ProcessLayout;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/** Propellant storage tank GUI: stored fluid, amount, capacity, formed state. */
public final class TankFarmScreen extends AbstractContainerScreen<TankFarmMenu> {
    private static final int DARK = 0xFF20242A;

    public TankFarmScreen(TankFarmMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = ProcessLayout.WIDTH;
        imageHeight = ProcessLayout.HEIGHT;
    }

    private static String n(int value) { return String.format(Locale.ROOT, "%,d", value); }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x - 1, y - 1, x + imageWidth + 1, y + imageHeight + 1, 0xFF15181C);
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFFC3CBD1);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + 2, 0xFFF0F3F5);
        g.fill(x + 1, y + imageHeight - 2, x + imageWidth - 1, y + imageHeight - 1, 0xFF6D7780);
        bar(g, 1, menu.amount(), Phase2Tuning.TANK_CAPACITY_MB, 0xFF4FC3F7);
    }

    private void bar(GuiGraphics g, int row, int value, int max, int color) {
        int x1 = leftPos + ProcessLayout.LEFT, x2 = leftPos + ProcessLayout.RIGHT;
        int y1 = topPos + ProcessLayout.barY(row), y2 = y1 + ProcessLayout.BAR_HEIGHT;
        g.fill(x1, y1, x2, y2, 0xFF30363D);
        int w = (int) ((long) (x2 - x1 - 2) * Math.max(0, Math.min(value, max)) / Math.max(1, max));
        if (w > 0) g.fill(x1 + 1, y1 + 1, x1 + 1 + w, y2 - 1, color);
    }

    private String fluidName() {
        int id = menu.get(TankFarmBlockEntity.D_FLUID);
        if (id < 0 || menu.amount() <= 0) return "Empty";
        Fluid f = BuiltInRegistries.FLUID.byId(id);
        if (f == Fluids.EMPTY) return "Empty";
        return Component.translatable(f.getFluidType().getDescriptionId()).getString();
    }

    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        text(g, title.getString(), ProcessLayout.TITLE_Y);
        text(g, "Fluid: " + fluidName(), ProcessLayout.textY(0));
        text(g, "Stored: " + n(menu.amount()) + " / " + n(Phase2Tuning.TANK_CAPACITY_MB) + " mB", ProcessLayout.textY(1));
        text(g, "Holds one fluid: RP-1, LOX (any grade) or LN2", ProcessLayout.textY(2));
        boolean formed = menu.get(TankFarmBlockEntity.D_FORMED) == 1;
        text(g, Component.translatable("screen.spacexworks.processing.status", formed ? "Formed" : "Not formed").getString(),
                ProcessLayout.STATUS_Y);
    }

    private void text(GuiGraphics g, String value, int y) {
        int available = ProcessLayout.RIGHT - ProcessLayout.LEFT;
        if (font.width(value) > available) value = font.plainSubstrByWidth(value, available - font.width("...")) + "...";
        g.drawString(font, value, ProcessLayout.LEFT, y, DARK, false);
    }
}
