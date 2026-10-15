package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.falcon.StrongbackBlockEntity;
import com.chazweimer.spacexworks.falcon.StrongbackMenu;
import com.chazweimer.spacexworks.propellant.PropellantId;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * Cleanup: strongback screen. PLACEHOLDER background (no strongback art exists yet): flat panel and wells in the
 * atlas-suggested colours (0xFFC4C8CE / 0xFF4E525A) with the widgets.png bars. Layout numbers here are placeholders.
 */
public final class StrongbackScreen extends AbstractContainerScreen<StrongbackMenu> {
    private static final ResourceLocation WIDGETS = SpaceXWorks.id("textures/gui/widgets.png");
    private static final int PANEL = 0xFFC4C8CE, WELL = 0xFF4E525A, TEXT = 0x404040;
    static final int LOX_X = 8, RP1_X = 30, POWER_X = 52, BAR_Y = 15, FLUID_W = 18, POWER_W = 12, BAR_H = 72, TEXT_X = 72;

    public StrongbackScreen(StrongbackMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 194;
        this.inventoryLabelY = StrongbackMenu.INV_Y - 11;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        String tip = null;
        if (over(mouseX, mouseY, LOX_X, FLUID_W)) {
            tip = Component.translatable("gui.spacexworks.strongback.lox_bar", fmt(menu.lox()), fmt(menu.loxRequired())).getString();
        } else if (over(mouseX, mouseY, RP1_X, FLUID_W)) {
            tip = Component.translatable("gui.spacexworks.strongback.rp1_bar", fmt(menu.rp1()), fmt(menu.rp1Required())).getString();
        } else if (over(mouseX, mouseY, POWER_X, POWER_W)) {
            tip = Component.translatable("gui.spacexworks.strongback.power_bar", fmt(menu.energy()), fmt(StrongbackBlockEntity.POWER_CAPACITY)).getString();
        }
        if (tip != null) {
            graphics.renderTooltip(font, Component.literal(tip), mouseX, mouseY);
        }
    }

    private boolean over(int mx, int my, int x, int w) {
        return mx >= leftPos + x && mx < leftPos + x + w && my >= topPos + BAR_Y && my < topPos + BAR_Y + BAR_H;
    }

    static String fmt(int v) {
        return String.format(java.util.Locale.ROOT, "%,d", v);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, PANEL);
        graphics.fill(leftPos, topPos + 3, leftPos + imageWidth, topPos + 5, 0xFF1565C0); // header strip like the restyled panels
        well(graphics, StrongbackMenu.ROCKET_X, StrongbackMenu.ROCKET_Y);
        for (var slot : menu.slots) {
            if (slot.index > 0 || slot.container instanceof Inventory) well(graphics, slot.x, slot.y);
        }
        fluidBar(graphics, LOX_X, menu.lox(), menu.loxRequired(), PropellantId.DENSIFIED_LOX_EARLY.tint());
        fluidBar(graphics, RP1_X, menu.rp1(), menu.rp1Required(), PropellantId.DENSIFIED_RP1_MID.tint());
        graphics.blit(WIDGETS, leftPos + POWER_X, topPos + BAR_Y, 60, 0, POWER_W, BAR_H, 256, 256); // power_bar_empty
        int ph = (int) Math.min(70L, (long) menu.energy() * 70 / StrongbackBlockEntity.POWER_CAPACITY);
        if (ph > 0) {
            graphics.blit(WIDGETS, leftPos + POWER_X + 1, topPos + BAR_Y + 1 + 70 - ph, 73, 1 + 70 - ph, 10, ph, 256, 256); // power_bar_fill
        }
    }

    private void well(GuiGraphics g, int x, int y) {
        // 18x18 well: dark top/left edge, light bottom/right edge, slot grey inside (vanilla bevel, atlas colours).
        g.fill(leftPos + x - 1, topPos + y - 1, leftPos + x + 17, topPos + y + 17, 0xFF222428);
        g.fill(leftPos + x, topPos + y, leftPos + x + 17, topPos + y + 17, 0xFFECF0F4);
        g.fill(leftPos + x, topPos + y, leftPos + x + 16, topPos + y + 16, WELL);
    }

    private void fluidBar(GuiGraphics g, int x, int amount, int required, int tint) {
        g.blit(WIDGETS, leftPos + x, topPos + BAR_Y, 0, 0, FLUID_W, BAR_H, 256, 256); // fluid_bar_empty
        int h = required <= 0 ? 0 : (int) Math.min(70L, (long) amount * 70 / required);
        if (h > 0) {
            g.setColor(((tint >> 16) & 0xFF) / 255.0F, ((tint >> 8) & 0xFF) / 255.0F, (tint & 0xFF) / 255.0F, 1.0F);
            g.blit(WIDGETS, leftPos + x + 1, topPos + BAR_Y + 1 + 70 - h, 36, 70 - h, 16, h, 256, 256); // fluid_fill_overlay
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        g.blit(WIDGETS, leftPos + x + 1, topPos + BAR_Y + 1, 52, 0, 6, 70, 256, 256); // fluid_gauge_ticks
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 6, TEXT, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);
        caption(graphics, "LOX", LOX_X, FLUID_W);
        caption(graphics, "RP-1", RP1_X, FLUID_W);
        caption(graphics, "RF", POWER_X, POWER_W);
        int x = StrongbackMenu.ROCKET_X + 20;
        graphics.drawString(font, Component.translatable("gui.spacexworks.strongback.rocket"), x, StrongbackMenu.ROCKET_Y + 4, TEXT, false);
        String pad = "gui.spacexworks.strongback.pad." + menu.padState().name().toLowerCase(java.util.Locale.ROOT);
        line(graphics, 0, Component.translatable(pad));
        if (menu.flag(StrongbackMenu.F_MATED) && !menu.flag(StrongbackMenu.F_REMOVABLE)) {
            line(graphics, 1, Component.translatable("gui.spacexworks.strongback.locked"));
        } else {
            line(graphics, 1, Component.translatable(menu.flag(StrongbackMenu.F_FULL) ? "gui.spacexworks.strongback.full" : "gui.spacexworks.strongback.load",
                    pct(menu.lox() + menu.rp1(), menu.loxRequired() + menu.rp1Required())));
        }
        line(graphics, 2, Component.translatable(menu.flag(StrongbackMenu.F_UMBILICALS) ? "gui.spacexworks.strongback.umbilicals_on" : "gui.spacexworks.strongback.umbilicals_off"));
        if (!menu.flag(StrongbackMenu.F_BACK_KNOWN)) {
            line(graphics, 3, Component.translatable("gui.spacexworks.strongback.ports_no_pad"));
            return;
        }
        port(graphics, 3, "lox", StrongbackMenu.F_LOX_PIPED);
        port(graphics, 4, "rp1", StrongbackMenu.F_RP1_PIPED);
        port(graphics, 5, "power", StrongbackMenu.F_POWER_PIPED);
    }

    private void caption(GuiGraphics g, String text, int x, int w) {
        g.drawString(font, text, x + (w - font.width(text)) / 2, BAR_Y + BAR_H + 2, TEXT, false);
    }

    private static String pct(int have, int need) {
        return need <= 0 ? "0" : String.valueOf(Math.min(100L, (long) have * 100 / need));
    }

    private void port(GuiGraphics g, int row, String key, int flag) {
        line(g, row, Component.translatable("gui.spacexworks.strongback.port_" + key,
                Component.translatable(menu.flag(flag) ? "gui.spacexworks.strongback.connected" : "gui.spacexworks.strongback.open")));
    }

    private void line(GuiGraphics g, int row, Component text) {
        g.drawString(font, text, TEXT_X, 40 + row * 10, TEXT, false);
    }
}
