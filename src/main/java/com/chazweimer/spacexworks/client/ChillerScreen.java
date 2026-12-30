package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.oil.ChillerBlockEntity;
import com.chazweimer.spacexworks.oil.ChillerMenu;
import com.chazweimer.spacexworks.oil.ChillerSpec;
import com.chazweimer.spacexworks.oil.VanillaFixTuning;
import com.chazweimer.spacexworks.processing.ProcessLayout;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

/** LN2 chiller GUI: power, propellant input, liquid nitrogen, chilled output, status. */
public final class ChillerScreen extends AbstractContainerScreen<ChillerMenu> {
    private static final int DARK = 0xFF20242A;
    /** Wider than the other machine screens so the long densified fluid names fit without being cut off. */
    static final int WIDTH = 300;
    private static final int LEFT = ProcessLayout.LEFT, RIGHT = WIDTH - ProcessLayout.LEFT;

    public ChillerScreen(ChillerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = ProcessLayout.HEIGHT;
    }

    private static String n(int value) { return String.format(Locale.ROOT, "%,d", value); }

    static String fluidName(int id) {
        if (id < 0) return "";
        Fluid fluid = BuiltInRegistries.FLUID.byId(id);
        return fluid == null ? "" : new FluidStack(fluid, 1).getHoverName().getString();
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
        int cap = VanillaFixTuning.CHILLER_TANK_CAPACITY;
        bar(g, 0, menu.get(ChillerBlockEntity.D_ENERGY), VanillaFixTuning.CHILLER_ENERGY_CAPACITY, 0xFFD9362B);
        bar(g, 1, menu.get(ChillerBlockEntity.D_INPUT), cap, 0xFFE0A030);
        bar(g, 2, menu.get(ChillerBlockEntity.D_LN2), cap, 0xFFBFE8F5);
        bar(g, 3, menu.get(ChillerBlockEntity.D_OUTPUT), cap, 0xFF4FC3F7);
    }

    private void bar(GuiGraphics g, int row, int value, int max, int color) {
        int x1 = leftPos + LEFT, x2 = leftPos + RIGHT;
        int y1 = topPos + ProcessLayout.barY(row), y2 = y1 + ProcessLayout.BAR_HEIGHT;
        g.fill(x1, y1, x2, y2, 0xFF30363D);
        int w = (int) ((long) (x2 - x1 - 2) * Math.max(0, Math.min(value, max)) / Math.max(1, max));
        if (w > 0) g.fill(x1 + 1, y1 + 1, x1 + 1 + w, y2 - 1, color);
    }

    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        text(g, title.getString(), ProcessLayout.TITLE_Y);
        int cap = VanillaFixTuning.CHILLER_TANK_CAPACITY;
        text(g, Component.translatable("screen.spacexworks.processing.power", n(menu.get(ChillerBlockEntity.D_ENERGY)),
                n(VanillaFixTuning.CHILLER_ENERGY_CAPACITY), n(VanillaFixTuning.CHILLER_RF_PER_TICK)).getString(),
                ProcessLayout.textY(0));
        int input = menu.get(ChillerBlockEntity.D_INPUT);
        String inName = input == 0 ? "Propellant" : fluidName(menu.get(ChillerBlockEntity.D_INPUT_FLUID));
        text(g, Component.translatable("screen.spacexworks.processing.input", inName, n(input), n(cap)).getString(),
                ProcessLayout.textY(1));
        text(g, Component.translatable("screen.spacexworks.chiller.ln2", n(menu.get(ChillerBlockEntity.D_LN2)), n(cap),
                n(VanillaFixTuning.CHILLER_LN2_PER_BATCH), n(VanillaFixTuning.CHILLER_PROPELLANT_PER_BATCH)).getString(),
                ProcessLayout.textY(2));
        int output = menu.get(ChillerBlockEntity.D_OUTPUT);
        String outName = output == 0 ? "Chilled propellant" : fluidName(menu.get(ChillerBlockEntity.D_OUTPUT_FLUID));
        text(g, Component.translatable("screen.spacexworks.processing.output", outName, n(output), n(cap)).getString(),
                ProcessLayout.textY(3));
        ChillerSpec.Status[] all = ChillerSpec.Status.values();
        int st = menu.get(ChillerBlockEntity.D_STATUS);
        ChillerSpec.Status status = all[Math.max(0, Math.min(all.length - 1, st))];
        text(g, Component.translatable("screen.spacexworks.processing.status",
                Component.translatable("screen.spacexworks.chiller.status." + status.name().toLowerCase(Locale.ROOT))).getString(),
                ProcessLayout.STATUS_Y);
    }

    private void text(GuiGraphics g, String value, int y) {
        int available = RIGHT - LEFT;
        if (font.width(value) > available) value = font.plainSubstrByWidth(value, available - font.width("...")) + "...";
        g.drawString(font, value, LEFT, y, DARK, false);
    }
}
