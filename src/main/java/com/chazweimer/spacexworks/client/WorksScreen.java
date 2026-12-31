package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.works.Phase3Tuning;
import com.chazweimer.spacexworks.works.WorksBlockEntity;
import com.chazweimer.spacexworks.works.WorksKind;
import com.chazweimer.spacexworks.works.WorksMenu;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Phase 3 machine GUI: power, progress, status and slots, laid out so no text overlaps a slot. */
public final class WorksScreen extends AbstractContainerScreen<WorksMenu> {
    private static final int DARK = 0xFF20242A;
    private static final int LEFT = 10;

    public WorksScreen(WorksMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WorksMenu.WIDTH;
        imageHeight = WorksMenu.HEIGHT;
        inventoryLabelX = WorksMenu.INV_X;
        inventoryLabelY = WorksMenu.INV_Y - 11;
    }

    private static String n(int value) { return String.format(Locale.ROOT, "%,d", value); }

    private boolean hasModeButton() {
        return menu.kind() == WorksKind.ROLLING_MILL || menu.kind() == WorksKind.ENGINE_BAY;
    }

    private static final int SF_X = 150, SF_Y = 72, SF_W = 80, SF_H = 16;

    private static final int BTN_X = 104, BTN_Y = 76, BTN_W = 62, BTN_H = 12;

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (menu.kind() == WorksKind.STATIC_FIRE_SITE && button == 0
                && mx >= leftPos + SF_X && mx < leftPos + SF_X + SF_W && my >= topPos + SF_Y && my < topPos + SF_Y + SF_H) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, WorksMenu.BUTTON_STATIC_FIRE);
            return true;
        }
        if (hasModeButton() && button == 0
                && mx >= leftPos + BTN_X && mx < leftPos + BTN_X + BTN_W && my >= topPos + BTN_Y && my < topPos + BTN_Y + BTN_H) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, WorksMenu.BUTTON_MODE);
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
        int cap = menu.kind().role == WorksKind.Role.GENERATOR
                ? Phase3Tuning.GENERATOR_ENERGY_CAPACITY : Phase3Tuning.ENERGY_CAPACITY;
        bar(g, 34, menu.get(WorksBlockEntity.D_ENERGY), cap, 0xFFD9362B);
        int total = menu.get(WorksBlockEntity.D_TOTAL);
        if (menu.kind().role == WorksKind.Role.GENERATOR) {
            bar(g, 62, menu.get(WorksBlockEntity.D_BURN_LEFT), Math.max(1, menu.get(WorksBlockEntity.D_BURN_TOTAL)), 0xFFE08A1E);
        } else {
            bar(g, 62, menu.get(WorksBlockEntity.D_PROGRESS), Math.max(1, total), 0xFF4FAE61);
        }
        // slot frames
        for (int i = 0; i < menu.slots.size() - 36; i++) {
            var slot = menu.slots.get(i);
            g.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xFF6D7780);
            g.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, 0xFF8B949E);
        }
        if (hasModeButton()) {
            g.fill(x + BTN_X, y + BTN_Y, x + BTN_X + BTN_W, y + BTN_Y + BTN_H, 0xFF30363D);
            g.fill(x + BTN_X + 1, y + BTN_Y + 1, x + BTN_X + BTN_W - 1, y + BTN_Y + BTN_H - 1, 0xFF5A6670);
            int m = menu.get(WorksBlockEntity.D_MODE);
            String key = menu.kind() == WorksKind.ENGINE_BAY
                    ? (m == 1 ? "screen.spacexworks.works.mode.mvac" : m == 2 ? "screen.spacexworks.works.mode.raptor"
                        : "screen.spacexworks.works.mode.merlin")
                    : (m == 1 ? "screen.spacexworks.works.mode.rods" : "screen.spacexworks.works.mode.plates");
            String label = Component.translatable(key).getString();
            g.drawString(font, label, x + BTN_X + (BTN_W - font.width(label)) / 2, y + BTN_Y + 2, 0xFFFFFFFF, false);
        }
        if (menu.kind() == WorksKind.STATIC_FIRE_SITE) {
            g.fill(x + SF_X, y + SF_Y, x + SF_X + SF_W, y + SF_Y + SF_H, 0xFF30363D);
            g.fill(x + SF_X + 1, y + SF_Y + 1, x + SF_X + SF_W - 1, y + SF_Y + SF_H - 1, 0xFFB04A2A);
            String label = Component.translatable("screen.spacexworks.works.static_fire.button").getString();
            g.drawString(font, label, x + SF_X + (SF_W - font.width(label)) / 2, y + SF_Y + 4, 0xFFFFFFFF, false);
        }
        for (int i = menu.slots.size() - 36; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            g.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xFF8B949E);
        }
    }

    private void bar(GuiGraphics g, int y, int value, int max, int color) {
        int x1 = leftPos + LEFT, x2 = leftPos + imageWidth - LEFT;
        int y1 = topPos + y, y2 = y1 + 7;
        g.fill(x1, y1, x2, y2, 0xFF30363D);
        int w = (int) ((long) (x2 - x1 - 2) * Math.max(0, Math.min(value, max)) / Math.max(1, max));
        if (w > 0) g.fill(x1 + 1, y1 + 1, x1 + 1 + w, y2 - 1, color);
    }

    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        WorksKind kind = menu.kind();
        text(g, title.getString(), 7);
        int cap = kind.role == WorksKind.Role.GENERATOR ? Phase3Tuning.GENERATOR_ENERGY_CAPACITY : Phase3Tuning.ENERGY_CAPACITY;
        String power = kind.role == WorksKind.Role.GENERATOR
                ? Component.translatable("screen.spacexworks.works.power_out", n(menu.get(WorksBlockEntity.D_ENERGY)), n(cap),
                    n(kind.rfPerTick)).getString()
                : Component.translatable("screen.spacexworks.processing.power", n(menu.get(WorksBlockEntity.D_ENERGY)), n(cap),
                    n(kind.rfPerTick)).getString();
        if (kind.role != WorksKind.Role.TANK) text(g, power, 23);
        if (kind.role == WorksKind.Role.GENERATOR) {
            text(g, Component.translatable("screen.spacexworks.works.burn", n(menu.get(WorksBlockEntity.D_BURN_LEFT) / 20)).getString(), 51);
            text(g, Component.translatable("screen.spacexworks.works.fuel_slot").getString(), 76);
        } else if (kind.role == WorksKind.Role.TANK) {
            boolean ln2 = kind == WorksKind.DELUGE_PRESSURIZER;
            text(g, Component.translatable(ln2 ? "screen.spacexworks.works.deluge.ln2" : "screen.spacexworks.works.deluge.water",
                    n(menu.extra()), n(menu.get(WorksBlockEntity.D_EXTRA2))).getString(), 51);
            text(g, Component.translatable("screen.spacexworks.works.deluge.use",
                    n(Phase3Tuning.DELUGE_WATER_PER_LAUNCH), n(Phase3Tuning.DELUGE_LN2_PER_LAUNCH)).getString(), 76);
        } else if (kind.role == WorksKind.Role.STATIC_FIRE) {
            int code = menu.get(WorksBlockEntity.D_EXTRA2);
            text(g, Component.translatable("screen.spacexworks.works.static_fire.result." + Math.max(0, Math.min(7, code))).getString(), 51);
            text(g, Component.translatable("screen.spacexworks.works.static_fire.slot").getString(), 76);
        } else if (kind.role == WorksKind.Role.DISPLAY) {
            boolean linked = menu.extra() > 0 || menu.get(WorksBlockEntity.D_STATUS) != WorksBlockEntity.Status.NO_LINK.ordinal();
            text(g, Component.translatable(linked ? "screen.spacexworks.works.display.linked" : "screen.spacexworks.works.display.unlinked").getString(), 51);
            text(g, Component.translatable("screen.spacexworks.works.telemetry.flight", n(menu.get(WorksBlockEntity.D_EXTRA2)),
                    n(menu.get(WorksBlockEntity.D_BURN_LEFT))).getString() + (menu.get(WorksBlockEntity.D_MODE) > 0 ? " (in flight)" : ""), 76);
        } else if (kind.role == WorksKind.Role.TELEMETRY) {
            text(g, Component.translatable("screen.spacexworks.works.telemetry.consoles", n(menu.extra()),
                    n(menu.get(WorksBlockEntity.D_MODE)), n(Phase3Tuning.TELEMETRY_RANGE)).getString(), 51);
            text(g, Component.translatable("screen.spacexworks.works.telemetry.flight", n(menu.get(WorksBlockEntity.D_EXTRA2)),
                    n(menu.get(WorksBlockEntity.D_BURN_LEFT))).getString(), 76);
        } else if (kind.role == WorksKind.Role.STANDBY) {
            int e = menu.extra();
            String line = e == 0 ? Component.translatable("screen.spacexworks.works.recovery.empty").getString()
                    : e == 1 ? Component.translatable("screen.spacexworks.works.recovery.unflown").getString()
                    : Component.translatable("screen.spacexworks.works.recovery.held", n(e - 1)).getString();
            text(g, line, 51);
            text(g, Component.translatable("screen.spacexworks.works.recovery.slot").getString(), 76);
        } else if (kind.role == WorksKind.Role.PROCESS) {
            int total = menu.get(WorksBlockEntity.D_TOTAL);
            int pct = total <= 0 ? 0 : menu.get(WorksBlockEntity.D_PROGRESS) * 100 / total;
            text(g, Component.translatable("screen.spacexworks.works.progress", n(pct),
                    n(total / Phase3Tuning.TICKS_PER_SECOND)).getString(), 51);
            text(g, Component.translatable("screen.spacexworks.works.inputs").getString(), 80);
            if (kind == WorksKind.PRINTER_3D) g.drawString(font, Component.translatable("screen.spacexworks.works.template"),
                    112, 80, DARK, false);
            String out = Component.translatable("screen.spacexworks.works.output").getString();
            g.drawString(font, out, 188 - font.width(out) / 2, 80, DARK, false);
        }
        WorksBlockEntity.Status[] all = WorksBlockEntity.Status.values();
        int st = menu.get(WorksBlockEntity.D_STATUS);
        WorksBlockEntity.Status status = all[Math.max(0, Math.min(all.length - 1, st))];
        text(g, Component.translatable("screen.spacexworks.processing.status",
                Component.translatable("screen.spacexworks.works.status." + status.name().toLowerCase(Locale.ROOT))).getString(), 116);
    }

    private void text(GuiGraphics g, String value, int y) {
        int available = imageWidth - 2 * LEFT;
        if (font.width(value) > available) value = font.plainSubstrByWidth(value, available - font.width("...")) + "...";
        g.drawString(font, value, LEFT, y, DARK, false);
    }
}
