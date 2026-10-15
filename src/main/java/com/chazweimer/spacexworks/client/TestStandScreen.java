package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.stand.TestStandBlockEntity;
import com.chazweimer.spacexworks.stand.TestStandMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public final class TestStandScreen extends AbstractContainerScreen<TestStandMenu> {
    private static final ResourceLocation TEXTURE = com.chazweimer.spacexworks.SpaceXWorks.id("textures/gui/test_stand.png"); // B3b art; full arrow kept at u176 v14

    private final SideConfigPanel sideConfig;

    public TestStandScreen(TestStandMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.sideConfig = new SideConfigPanel(() -> menu.stand() == null ? java.util.List.of()
                : java.util.List.of(SideConfigPanel.of(title.getString(), menu.stand())), this::sendButton);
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
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(TEXTURE, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
        int width = this.menu.progress() * 24 / TestStandBlockEntity.DURATION;
        if (width > 0) {
            graphics.blit(TEXTURE, x + 79, y + 34, 176.0F, 14.0F, width, 16, 256, 256);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        graphics.drawString(this.font, "LOX " + this.menu.loxAmount() + " mB", 80, 54, 0x404040, false);
        graphics.drawString(this.font, "RP-1 " + this.menu.rp1Amount() + " mB", 80, 63, 0x404040, false);
        // Standalone 5 s cycle = short test: health report only (same wording as the controller readout).
        String report = switch (this.menu.lastStatus()) {
            case com.chazweimer.spacexworks.stand.ControllerStatus.STATUS_SHORT -> "Health: untested";
            case com.chazweimer.spacexworks.stand.ControllerStatus.STATUS_SHORT_TESTED -> "Health: eff " + this.menu.lastEfficiency() + "%";
            default -> null;
        };
        if (report != null) {
            graphics.drawString(this.font, report, 80, 20, 0x404040, false);
        }
    }
}
