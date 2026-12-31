package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.fueling.FuelingPumpBlockEntity;
import com.chazweimer.spacexworks.fueling.FuelingPumpMenu;
import com.chazweimer.spacexworks.fueling.Phase2Tuning;
import com.chazweimer.spacexworks.processing.ProcessLayout;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Fueling pump GUI: power, flow, total moved, status. */
public final class FuelingPumpScreen extends AbstractContainerScreen<FuelingPumpMenu> {
    private static final int DARK = 0xFF20242A;

    public FuelingPumpScreen(FuelingPumpMenu menu, Inventory inventory, Component title) {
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
        bar(g, 0, menu.get(FuelingPumpBlockEntity.D_ENERGY), Phase2Tuning.PUMP_ENERGY_CAPACITY, 0xFFD9362B);
        bar(g, 1, menu.get(FuelingPumpBlockEntity.D_MOVED), Phase2Tuning.PUMP_MB_PER_TICK, 0xFF4FC3F7);
    }

    private void bar(GuiGraphics g, int row, int value, int max, int color) {
        int x1 = leftPos + ProcessLayout.LEFT, x2 = leftPos + ProcessLayout.RIGHT;
        int y1 = topPos + ProcessLayout.barY(row), y2 = y1 + ProcessLayout.BAR_HEIGHT;
        g.fill(x1, y1, x2, y2, 0xFF30363D);
        int w = (int) ((long) (x2 - x1 - 2) * Math.max(0, Math.min(value, max)) / Math.max(1, max));
        if (w > 0) g.fill(x1 + 1, y1 + 1, x1 + 1 + w, y2 - 1, color);
    }

    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        text(g, title.getString(), ProcessLayout.TITLE_Y);
        text(g, Component.translatable("screen.spacexworks.processing.power", n(menu.get(FuelingPumpBlockEntity.D_ENERGY)),
                n(Phase2Tuning.PUMP_ENERGY_CAPACITY), n(Phase2Tuning.PUMP_RF_PER_TICK)).getString(), ProcessLayout.textY(0));
        text(g, "Flow: " + n(menu.get(FuelingPumpBlockEntity.D_MOVED)) + " / " + n(Phase2Tuning.PUMP_MB_PER_TICK) + " mB/t",
                ProcessLayout.textY(1));
        text(g, "Moved total: " + n(menu.get(FuelingPumpBlockEntity.D_TOTAL)) + " mB", ProcessLayout.textY(2));
        var all = FuelingPumpBlockEntity.Status.values();
        var st = all[Math.max(0, Math.min(all.length - 1, menu.get(FuelingPumpBlockEntity.D_STATUS)))];
        String name = switch (st) {
            case IDLE -> "Idle (powered)";
            case NO_POWER -> "No power";
            case PUMPING -> "Pumping";
        };
        text(g, Component.translatable("screen.spacexworks.processing.status", name).getString(), ProcessLayout.STATUS_Y);
    }

    private void text(GuiGraphics g, String value, int y) {
        int available = ProcessLayout.RIGHT - ProcessLayout.LEFT;
        if (font.width(value) > available) value = font.plainSubstrByWidth(value, available - font.width("...")) + "...";
        g.drawString(font, value, ProcessLayout.LEFT, y, DARK, false);
    }
}
