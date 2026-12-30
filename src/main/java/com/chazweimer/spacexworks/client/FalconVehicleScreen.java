package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.falcon.FalconVehicleMenu;
import com.chazweimer.spacexworks.propellant.PropellantTier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class FalconVehicleScreen extends AbstractContainerScreen<FalconVehicleMenu> {
    /** B3b art (art/GUI_ATLAS.md): slot wells, readout recess and button panel at the menu's coordinates. */
    private static final net.minecraft.resources.ResourceLocation TEXTURE =
            com.chazweimer.spacexworks.SpaceXWorks.id("textures/gui/falcon_vehicle.png");

    private final SideConfigPanel sideConfig;

    public FalconVehicleScreen(FalconVehicleMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.sideConfig = new SideConfigPanel(() -> menu.vehicle() == null ? java.util.List.of()
                : java.util.List.of(SideConfigPanel.of(title.getString(), menu.vehicle())), this::click);
        this.imageWidth = 176;
        this.imageHeight = 222;
        this.inventoryLabelY = 127;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Button.builder(Component.translatable("gui.spacexworks.mate"), button -> click(FalconVehicleMenu.BUTTON_MATE))
                .bounds(leftPos + 98, topPos + 74, 70, 20)
                .build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        sideConfig.layout(leftPos, topPos, imageWidth);
        sideConfig.render(graphics, mouseX, mouseY);
        if (!sideConfig.isOver(mouseX, mouseY)) {
            renderTooltip(graphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 6, 0x404040, false);
        graphics.drawString(font, Component.translatable("gui.spacexworks.mvac"), 78, 24, 0x404040, false);
        graphics.drawString(font, tierLine("LOX", menu.loxAmount(), menu.loxTier()), 13, 98, 0x404040, false);
        graphics.drawString(font, tierLine("RP-1", menu.rp1Amount(), menu.rp1Tier()), 13, 108, 0x404040, false);
        String mated = menu.mated() ? "yes" : "no";
        graphics.drawString(font, Component.translatable("gui.spacexworks.mated", mated), 8, 78, 0x404040, false);
        graphics.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0x404040, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (sideConfig.mouseClicked(mouseX, mouseY)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void click(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    private static String tierLine(String name, int amount, int tier) {
        String tierName = tier >= 0 && tier < PropellantTier.values().length ? PropellantTier.values()[tier].name().toLowerCase() : "-";
        return name + " " + amount + " mB " + tierName;
    }
}
