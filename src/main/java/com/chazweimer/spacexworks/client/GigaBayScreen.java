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
    private static final int BAR_X = 158, BAR_Y = 18, BAR_W = 12, BAR_H = 70;

    public GigaBayScreen(GigaBayMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 184;
        this.inventoryLabelY = imageHeight - 94;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        // Chaz lock: hovering the RF bar shows "X / 5,000,000 RF" with thousands separators.
        if (mouseX >= leftPos + BAR_X && mouseX < leftPos + BAR_X + BAR_W && mouseY >= topPos + BAR_Y && mouseY < topPos + BAR_Y + BAR_H) {
            graphics.renderTooltip(font, Component.literal(energyText(menu.energy(), menu.capacity())), mouseX, mouseY);
        }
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
        int cap = menu.capacity();
        if (cap > 0 && menu.energy() > 0) {
            int h = (int) Math.min(BAR_H, (long) menu.energy() * BAR_H / cap);
            graphics.blit(TEXTURE, leftPos + BAR_X, topPos + BAR_Y + BAR_H - h, 176, 16 + BAR_H - h, BAR_W, h);
        }
    }
}
