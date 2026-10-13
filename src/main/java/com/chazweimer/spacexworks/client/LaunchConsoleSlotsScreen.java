package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.falcon.LaunchConsoleSlotsMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** Console slot screen. The five checklist lights in the texture stay unlit for now. */
public final class LaunchConsoleSlotsScreen extends AbstractContainerScreen<LaunchConsoleSlotsMenu> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SpaceXWorks.MOD_ID, "textures/gui/launch_console.png");

    public LaunchConsoleSlotsScreen(LaunchConsoleSlotsMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.inventoryLabelY = imageHeight - 94;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
    }
}
