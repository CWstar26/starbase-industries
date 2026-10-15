package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.gigabay.GigaBayMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public final class GigaBayScreen extends AbstractContainerScreen<GigaBayMenu> {
    private static final ResourceLocation TEXTURE = SpaceXWorks.id("textures/gui/giga_bay.png");
    private static final int ARROW_X = 101, ARROW_Y = 37, ARROW_W = 23, ARROW_H = 16;
    /**
     * Cleanup: the bar is widened to the atlas 18x72 {@code fluid_bar_*} sprite (16x70 inner). Placement (chosen, not
     * in the atlas): right edge and top/bottom kept on the background's existing 12-wide well (x 157..170, y 17..88),
     * so the 18-wide frame spans x 153..170 and meets the output slot's connector line at x 152.
     */
    private static final net.minecraft.resources.ResourceLocation WIDGETS = SpaceXWorks.id("textures/gui/widgets.png");
    static final int FRAME_X = 153, FRAME_Y = 17, FRAME_W = 18, FRAME_H = 72;
    private static final int BAR_X = FRAME_X + 1, BAR_Y = FRAME_Y + 1, BAR_W = 16, BAR_H = 70;
    /** Fill tint sampled from the bay's original bar art (giga_bay.png u176 v16 sprite, mid row). */
    private static final int FILL_RGB = 0xEA211A;

    private final SideConfigPanel sideConfig;

    public GigaBayScreen(GigaBayMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.sideConfig = new SideConfigPanel(this::portTargets, this::sendButton);
        this.imageWidth = 176;
        this.imageHeight = 184;
        this.inventoryLabelY = imageHeight - 94;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        sideConfig.layout(leftPos, topPos, imageWidth);
        sideConfig.render(graphics, mouseX, mouseY);
        if (!sideConfig.isOver(mouseX, mouseY)) {
            renderTooltip(graphics, mouseX, mouseY);
        }
        // Chaz lock: hovering the RF bar shows "X / 5,000,000 RF" with thousands separators.
        if (!sideConfig.isOpen() && mouseX >= leftPos + FRAME_X && mouseX < leftPos + FRAME_X + FRAME_W && mouseY >= topPos + FRAME_Y && mouseY < topPos + FRAME_Y + FRAME_H) {
            graphics.renderTooltip(font, Component.literal(energyText(menu.energy(), menu.capacity())), mouseX, mouseY);
        }
    }


    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (sideConfig.mouseClicked(mouseX, mouseY)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void sendButton(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    /** B1: the bay's ports are its fluid, item and energy connections; each port is configured on its own. */
    private java.util.List<SideConfigPanel.Target> portTargets() {
        java.util.List<SideConfigPanel.Target> out = new java.util.ArrayList<>();
        if (minecraft == null || minecraft.level == null) return out;
        for (net.minecraft.core.BlockPos p : menu.ports()) {
            var be = minecraft.level.getBlockEntity(p);
            if (be == null) continue;
            String kind = be.getBlockState().getBlock() instanceof com.chazweimer.spacexworks.gigabay.GigaBayPortBlock port
                    ? switch (port.kind()) { case ENERGY -> "Energy port"; case ITEM -> "Item port"; case FLUID -> "Fluid port"; }
                    : "Port";
            out.add(SideConfigPanel.of(kind, be));
        }
        return out;
    }

    static String energyText(int energy, int capacity) {
        return String.format(java.util.Locale.ROOT, "%,d / %,d RF", energy, capacity);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int time = menu.time();
        if (time > 0 && menu.progress() > 0) {
            int w = (int) Math.min(ARROW_W, (long) menu.progress() * ARROW_W / time);
            graphics.blit(TEXTURE, leftPos + ARROW_X, topPos + ARROW_Y, 176, 0, w, ARROW_H);
        }
        graphics.blit(WIDGETS, leftPos + FRAME_X, topPos + FRAME_Y, 0, 0, FRAME_W, FRAME_H, 256, 256); // fluid_bar_empty
        int cap = menu.capacity();
        if (cap > 0 && menu.energy() > 0) {
            int h = (int) Math.min(BAR_H, (long) menu.energy() * BAR_H / cap);
            graphics.setColor(((FILL_RGB >> 16) & 0xFF) / 255.0F, ((FILL_RGB >> 8) & 0xFF) / 255.0F, (FILL_RGB & 0xFF) / 255.0F, 1.0F);
            graphics.blit(WIDGETS, leftPos + BAR_X, topPos + BAR_Y + BAR_H - h, 36, BAR_H - h, BAR_W, h, 256, 256); // fluid_fill_overlay
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        graphics.blit(WIDGETS, leftPos + BAR_X, topPos + BAR_Y, 52, 0, 6, BAR_H, 256, 256); // fluid_gauge_ticks
    }
}
