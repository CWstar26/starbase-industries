package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.oil.PumpJackBlockEntity;
import com.chazweimer.spacexworks.oil.PumpJackMenu;
import com.chazweimer.spacexworks.oil.PumpJackSpec;
import com.chazweimer.spacexworks.oil.VanillaFixTuning;
import com.chazweimer.spacexworks.processing.ProcessLayout;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Pump jack GUI: power, deposit remaining, output tank, status. Same rows as the processing screens. */
public final class PumpJackScreen extends AbstractContainerScreen<PumpJackMenu> {
    private static final int DARK = 0xFF20242A;

    public PumpJackScreen(PumpJackMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = ProcessLayout.WIDTH;
        imageHeight = ProcessLayout.HEIGHT;
    }

    private static String n(int value) { return String.format(Locale.ROOT, "%,d", value); }

    private int depositRemaining() {
        int lo = menu.get(PumpJackBlockEntity.D_DEPOSIT_LO), hi = menu.get(PumpJackBlockEntity.D_DEPOSIT_HI);
        if (lo == 0x7FFF && hi == 0x7FFF) return -1;
        return PumpJackBlockEntity.join(lo, hi);
    }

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
        bar(g, 0, menu.get(PumpJackBlockEntity.D_ENERGY), VanillaFixTuning.PUMP_JACK_ENERGY_CAPACITY, 0xFFD9362B);
        int rem = depositRemaining();
        int cap = PumpJackBlockEntity.join(menu.get(PumpJackBlockEntity.D_CAPACITY_LO), menu.get(PumpJackBlockEntity.D_CAPACITY_HI));
        bar(g, 1, Math.max(0, rem), Math.max(1, cap), 0xFF4A3B2D);
        bar(g, 2, menu.get(PumpJackBlockEntity.D_OUTPUT), VanillaFixTuning.PUMP_JACK_TANK_CAPACITY, 0xFF2B2520);
        bar(g, 3, rem < 0 || cap <= 0 ? 0 : (int) ((long) Math.max(0, rem) * 1000 / cap), 1000, 0xFF4FAE61);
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
        text(g, Component.translatable("screen.spacexworks.processing.power", n(menu.get(PumpJackBlockEntity.D_ENERGY)),
                n(VanillaFixTuning.PUMP_JACK_ENERGY_CAPACITY), n(VanillaFixTuning.PUMP_JACK_RF_PER_TICK)).getString(),
                ProcessLayout.textY(0));
        int rem = depositRemaining();
        int cap = PumpJackBlockEntity.join(menu.get(PumpJackBlockEntity.D_CAPACITY_LO), menu.get(PumpJackBlockEntity.D_CAPACITY_HI));
        text(g, rem < 0 ? Component.translatable("screen.spacexworks.pump_jack.no_deposit").getString()
                : Component.translatable("screen.spacexworks.pump_jack.deposit", n(rem), n(cap)).getString(),
                ProcessLayout.textY(1));
        text(g, Component.translatable("screen.spacexworks.processing.output", "Crude Oil",
                n(menu.get(PumpJackBlockEntity.D_OUTPUT)), n(VanillaFixTuning.PUMP_JACK_TANK_CAPACITY)).getString(),
                ProcessLayout.textY(2));
        text(g, Component.translatable("screen.spacexworks.pump_jack.rate", n(VanillaFixTuning.PUMP_JACK_MB_PER_TICK)).getString(),
                ProcessLayout.textY(3));
        PumpJackSpec.Status[] all = PumpJackSpec.Status.values();
        int st = menu.get(PumpJackBlockEntity.D_STATUS);
        PumpJackSpec.Status status = all[Math.max(0, Math.min(all.length - 1, st))];
        text(g, Component.translatable("screen.spacexworks.processing.status",
                Component.translatable("screen.spacexworks.pump_jack.status." + status.name().toLowerCase(Locale.ROOT))).getString(),
                ProcessLayout.STATUS_Y);
    }

    private void text(GuiGraphics g, String value, int y) {
        int available = ProcessLayout.RIGHT - ProcessLayout.LEFT;
        if (font.width(value) > available) value = font.plainSubstrByWidth(value, available - font.width("...")) + "...";
        g.drawString(font, value, ProcessLayout.LEFT, y, DARK, false);
    }
}
