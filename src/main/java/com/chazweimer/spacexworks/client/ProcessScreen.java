package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.processing.ProcessControllerBlockEntity;
import com.chazweimer.spacexworks.processing.ProcessLayout;
import com.chazweimer.spacexworks.processing.ProcessMenu;
import com.chazweimer.spacexworks.processing.ProcessSpec;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

public final class ProcessScreen extends AbstractContainerScreen<ProcessMenu> {
    private static final int DARK = 0xFF20242A;

    public ProcessScreen(ProcessMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = ProcessLayout.WIDTH;
        imageHeight = ProcessLayout.HEIGHT;
    }

    private static String n(int value) { return String.format(Locale.ROOT, "%,d", value); }

    private static String fluidName(int id) {
        if (id < 0) return "";
        Fluid fluid = BuiltInRegistries.FLUID.byId(id);
        return fluid == null ? "" : new FluidStack(fluid, 1).getHoverName().getString();
    }

    private static final int BTN_W = 92, BTN_H = 14;

    private int btnX() { return leftPos + ProcessLayout.RIGHT - BTN_W; }
    /** On the status row, right side, so it never covers the title (my choice, not locked). */
    private int btnY() { return topPos + ProcessLayout.STATUS_Y - 3; }

    private boolean nitrogen() { return menu.get(ProcessControllerBlockEntity.D_NITROGEN) == 1; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && menu.spec == ProcessSpec.AIR_SEPARATION && mx >= btnX() && mx < btnX() + BTN_W
                && my >= btnY() && my < btnY() + BTN_H && minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ProcessControllerBlockEntity.BUTTON_TOGGLE_NITROGEN);
            return true;
        }
        return super.mouseClicked(mx, my, button);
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

        ProcessSpec s = menu.spec;
        int energy = menu.get(ProcessControllerBlockEntity.D_ENERGY);
        int input = menu.get(ProcessControllerBlockEntity.D_INPUT);
        int output = menu.get(ProcessControllerBlockEntity.D_OUTPUT);
        int progress = menu.get(ProcessControllerBlockEntity.D_PROGRESS);
        bar(g, 0, energy, ProcessSpec.ENERGY_CAPACITY, 0xFFD9362B);
        if (s.needsInput()) {
            int id = menu.get(ProcessControllerBlockEntity.D_INPUT_FLUID);
            Fluid f = id < 0 ? null : BuiltInRegistries.FLUID.byId(id);
            int color = f == com.chazweimer.spacexworks.registry.ModFluids.CRUDE_OIL.still().get() ? 0xFF4A3B2D : 0xFF8B7D58;
            bar(g, 1, input, ProcessSpec.TANK_CAPACITY, color);
        } else {
            bar(g, 1, 1, 1, 0xFFDCEEF2);
        }
        bar(g, 2, output, ProcessSpec.TANK_CAPACITY, s == ProcessSpec.REFINERY ? 0xFFE0A030
                : nitrogen() ? 0xFFBFE8F5 : 0xFF4FC3F7);
        if (s == ProcessSpec.AIR_SEPARATION) {
            boolean hover = mouseX >= btnX() && mouseX < btnX() + BTN_W && mouseY >= btnY() && mouseY < btnY() + BTN_H;
            g.fill(btnX(), btnY(), btnX() + BTN_W, btnY() + BTN_H, 0xFF15181C);
            g.fill(btnX() + 1, btnY() + 1, btnX() + BTN_W - 1, btnY() + BTN_H - 1, hover ? 0xFF8FB8C8 : 0xFF6D8A99);
            String label = Component.translatable(nitrogen() ? "screen.spacexworks.processing.mode_ln2"
                    : "screen.spacexworks.processing.mode_lox").getString();
            g.drawString(font, label, btnX() + (BTN_W - font.width(label)) / 2, btnY() + 3, 0xFFFFFFFF, false);
        }
        bar(g, 3, progress, ProcessSpec.CYCLE, 0xFF4FAE61);
    }

    private void bar(GuiGraphics g, int row, int value, int max, int color) {
        int x1 = leftPos + ProcessLayout.LEFT, x2 = leftPos + ProcessLayout.RIGHT;
        int y1 = topPos + ProcessLayout.barY(row), y2 = y1 + ProcessLayout.BAR_HEIGHT;
        g.fill(x1, y1, x2, y2, 0xFF30363D);
        int w = (int) ((long) (x2 - x1 - 2) * Math.max(0, Math.min(value, max)) / max);
        if (w > 0) g.fill(x1 + 1, y1 + 1, x1 + 1 + w, y2 - 1, color);
    }

    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ProcessSpec s = menu.spec;
        text(g, title.getString(), ProcessLayout.TITLE_Y);
        int cap = ProcessSpec.TANK_CAPACITY;
        int input = menu.get(ProcessControllerBlockEntity.D_INPUT);
        int output = menu.get(ProcessControllerBlockEntity.D_OUTPUT);

        text(g, Component.translatable("screen.spacexworks.processing.power",
                n(menu.get(ProcessControllerBlockEntity.D_ENERGY)), n(ProcessSpec.ENERGY_CAPACITY), n(s.power)).getString(),
                ProcessLayout.textY(0));
        String in;
        if (!s.needsInput()) in = Component.translatable(nitrogen() ? "screen.spacexworks.processing.air_ln2"
                : "screen.spacexworks.processing.air",
                n(com.chazweimer.spacexworks.oil.VanillaFixTuning.ASU_LN2_RF_PER_TICK),
                n(com.chazweimer.spacexworks.oil.VanillaFixTuning.ASU_LN2_MB_PER_TICK)).getString();
        else if (input == 0) in = Component.translatable("screen.spacexworks.processing.input_empty", "0", n(cap)).getString();
        else in = Component.translatable("screen.spacexworks.processing.input",
                fluidName(menu.get(ProcessControllerBlockEntity.D_INPUT_FLUID)), n(input), n(cap)).getString();
        text(g, in, ProcessLayout.textY(1));
        text(g, Component.translatable("screen.spacexworks.processing.output",
                Component.translatable(s == ProcessSpec.REFINERY ? "screen.spacexworks.processing.rp1"
                        : nitrogen() ? "screen.spacexworks.processing.ln2" : "screen.spacexworks.processing.lox"),
                n(output), n(cap)).getString(), ProcessLayout.textY(2));
        int progress = menu.get(ProcessControllerBlockEntity.D_PROGRESS);
        text(g, Component.translatable("screen.spacexworks.processing.progress",
                n(progress * 100 / ProcessSpec.CYCLE), n(s.outputPerTick)).getString(), ProcessLayout.textY(3));
        int st = menu.get(ProcessControllerBlockEntity.D_STATUS);
        ProcessSpec.Status[] all = ProcessSpec.Status.values();
        ProcessSpec.Status status = all[Math.max(0, Math.min(all.length - 1, st))];
        text(g, Component.translatable("screen.spacexworks.processing.status",
                Component.translatable("screen.spacexworks.processing.status." + status.name().toLowerCase(Locale.ROOT))).getString(),
                ProcessLayout.STATUS_Y);
    }

    private void text(GuiGraphics g, String value, int y) {
        int available = ProcessLayout.RIGHT - ProcessLayout.LEFT;
        // Only other mods' unusually long fluid names can exceed the width; trim those rather than overflow.
        if (font.width(value) > available) value = font.plainSubstrByWidth(value, available - font.width("...")) + "...";
        g.drawString(font, value, ProcessLayout.LEFT, y, DARK, false);
    }
}
