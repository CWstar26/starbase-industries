package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.stand.TestProgram;
import com.chazweimer.spacexworks.stand.TestStandControllerBlockEntity;
import com.chazweimer.spacexworks.stand.TestStandControllerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** Layout from textures/gui/test_stand_controller.png (176x166). */
public final class TestStandControllerScreen extends AbstractContainerScreen<TestStandControllerMenu> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SpaceXWorks.MOD_ID, "textures/gui/test_stand_controller.png");
    private static final int GREEN = 0xFF3CFF5A;
    private static final int READOUT_X = 31, READOUT_Y = 17, READOUT_W = 82, READOUT_H = 38;
    private static final int PRESET_X = 121, PRESET_Y = 17, PRESET_W = 47, PRESET_H = 12;
    private static final int TRACK_X = 8, DURATION_Y = 59, THROTTLE_Y = 67, TRACK_W = 118, TRACK_H = 4;
    private static final int KNOB_U = 176, KNOB_V = 40, KNOB_W = 6, KNOB_H = 10;
    private static final int START_X = 131, START_Y = 58, START_W = 38, START_H = 20;
    private static final String[] PRESET_NAMES = {"Ignition", "Accept.", "Sweep"};

    /** 0 none, 1 duration, 2 throttle. */
    private int dragging;
    private int dragValue;
    private boolean startPressed;

    public TestStandControllerScreen(TestStandControllerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.inventoryLabelY = 72; // clears sliders; inventory slots at y=84
        this.titleLabelY = 6;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    private boolean over(int x, int y, int w, int h, double mx, double my) {
        return mx >= leftPos + x && mx < leftPos + x + w && my >= topPos + y && my < topPos + y + h;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int selected = menu.data(TestStandControllerBlockEntity.D_PRESET);
        for (int i = 0; i < PRESET_NAMES.length; i++) {
            int y = PRESET_Y + i * PRESET_H;
            int v = selected == i ? 24 : over(PRESET_X, y, PRESET_W, PRESET_H, mouseX, mouseY) ? 12 : 0;
            graphics.blit(TEXTURE, leftPos + PRESET_X, topPos + y, 176, v, PRESET_W, PRESET_H);
        }
        int sv = startPressed ? 24 : over(START_X, START_Y, START_W, START_H, mouseX, mouseY) ? 12 : 0;
        graphics.blit(TEXTURE, leftPos + START_X, topPos + START_Y, START_W, START_H, 176, sv, PRESET_W, PRESET_H, 256, 256);
        int seconds = dragging == 1 ? dragValue : menu.data(TestStandControllerBlockEntity.D_SECONDS);
        int throttle = dragging == 2 ? dragValue : menu.data(TestStandControllerBlockEntity.D_THROTTLE_END);
        knob(graphics, DURATION_Y, TestProgram.MIN_DURATION, TestProgram.MAX_DURATION, seconds);
        knob(graphics, THROTTLE_Y, TestProgram.MIN_THROTTLE, TestProgram.MAX_THROTTLE, throttle);
    }

    private void knob(GuiGraphics graphics, int trackY, int min, int max, int value) {
        int x = TRACK_X + TestProgram.sliderPos(min, max, value, TRACK_W - KNOB_W);
        graphics.blit(TEXTURE, leftPos + x, topPos + trackY - (KNOB_H - TRACK_H) / 2, KNOB_U, KNOB_V, KNOB_W, KNOB_H);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0x404040, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x404040, false);
        for (int i = 0; i < PRESET_NAMES.length; i++) {
            graphics.drawCenteredString(font, PRESET_NAMES[i], PRESET_X + PRESET_W / 2, PRESET_Y + i * PRESET_H + 2, 0xFFFFFF);
        }
        graphics.drawCenteredString(font, "Start", START_X + START_W / 2, START_Y + 6, 0xFFFFFF);
        String[] lines = readout();
        for (int i = 0; i < lines.length; i++) {
            // 0.75 scale, shrunk further for a line that would run past the readout (e.g. "Not enough propellant").
            float scale = Math.min(0.75F, (READOUT_W - 4) / (float) Math.max(1, font.width(lines[i])));
            graphics.pose().pushPose();
            graphics.pose().translate(READOUT_X + 2, READOUT_Y + 2 + i * 11 * 0.75F, 0);
            graphics.pose().scale(scale, scale, 1.0F);
            graphics.drawString(font, lines[i], 0, 0, GREEN, false);
            graphics.pose().popPose();
        }
    }

    private String[] readout() {
        int link = menu.data(TestStandControllerBlockEntity.D_LINK);
        int seconds = menu.data(TestStandControllerBlockEntity.D_SECONDS);
        int t0 = menu.data(TestStandControllerBlockEntity.D_THROTTLE_START);
        int t1 = menu.data(TestStandControllerBlockEntity.D_THROTTLE_END);
        int status = menu.data(TestStandControllerBlockEntity.D_STATUS);
        int elapsed = menu.data(TestStandControllerBlockEntity.D_ELAPSED);
        String stand = link == 0 ? "Not linked" : link == 2 ? "Stand: engine in" : "Stand: no engine";
        String program = seconds + "s @ " + (t0 == t1 ? t1 + "%" : t0 + "-" + t1 + "%");
        String state = switch (status) {
            case TestStandControllerBlockEntity.STATUS_RUNNING -> "T+" + (elapsed / 20) + "s  " + menu.data(TestStandControllerBlockEntity.D_THROTTLE_NOW) + "%";
            case TestStandControllerBlockEntity.STATUS_PASSED -> "PASSED eff " + menu.data(TestStandControllerBlockEntity.D_RESULT) + "%";
            case TestStandControllerBlockEntity.STATUS_SHORT -> "Done. Engine untested";
            case TestStandControllerBlockEntity.STATUS_SHORT_TESTED -> "Done. Eff " + menu.data(TestStandControllerBlockEntity.D_RESULT) + "%";
            case TestStandControllerBlockEntity.STATUS_LOST -> "ENGINE LOST";
            case TestStandControllerBlockEntity.STATUS_NOT_LINKED -> "No stand linked";
            case TestStandControllerBlockEntity.STATUS_NO_ENGINE -> "No engine on stand";
            case TestStandControllerBlockEntity.STATUS_NO_CARTRIDGE -> "Load a TEA-TEB";
            case TestStandControllerBlockEntity.STATUS_OUTPUT_FULL -> "Stand output full";
            case TestStandControllerBlockEntity.STATUS_ABORTED -> "Aborted: stand lost";
            case TestStandControllerBlockEntity.STATUS_NO_PROPELLANT -> "Not enough propellant";
            default -> "Ready";
        };
        String rolls = TestProgram.appliesRoll(seconds) ? "Eff. roll: yes" : "Eff. roll: no";
        return new String[] {stand, program, rolls, state};
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            for (int i = 0; i < PRESET_NAMES.length; i++) {
                if (over(PRESET_X, PRESET_Y + i * PRESET_H, PRESET_W, PRESET_H, mx, my)) {
                    send(TestStandControllerMenu.BUTTON_PRESET + i);
                    return true;
                }
            }
            if (over(START_X, START_Y, START_W, START_H, mx, my)) {
                startPressed = true;
                send(TestStandControllerMenu.BUTTON_START);
                return true;
            }
            if (over(TRACK_X, DURATION_Y - (KNOB_H - TRACK_H) / 2, TRACK_W, KNOB_H, mx, my)) {
                dragging = 1;
                drag(mx);
                return true;
            }
            if (over(TRACK_X, THROTTLE_Y - (KNOB_H - TRACK_H) / 2, TRACK_W, KNOB_H, mx, my)) {
                dragging = 2;
                drag(mx);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging != 0) {
            drag(mx);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        startPressed = false;
        if (dragging != 0) {
            send(dragging == 1 ? TestStandControllerMenu.BUTTON_DURATION + dragValue : TestStandControllerMenu.BUTTON_THROTTLE + dragValue);
            dragging = 0;
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    private void drag(double mx) {
        int pos = (int) Math.round(mx - leftPos - TRACK_X - KNOB_W / 2.0D);
        dragValue = dragging == 1
                ? TestProgram.sliderValue(TestProgram.MIN_DURATION, TestProgram.MAX_DURATION, pos, TRACK_W - KNOB_W)
                : TestProgram.sliderValue(TestProgram.MIN_THROTTLE, TestProgram.MAX_THROTTLE, pos, TRACK_W - KNOB_W);
    }

    private void send(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }
}
