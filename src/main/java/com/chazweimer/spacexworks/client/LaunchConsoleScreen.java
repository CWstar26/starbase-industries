package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.falcon.FalconFlightMath;
import com.chazweimer.spacexworks.falcon.LaunchConsoleMenu;
import com.chazweimer.spacexworks.falcon.MountedEngine;
import com.chazweimer.spacexworks.propellant.PropellantTier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class LaunchConsoleScreen extends AbstractContainerScreen<LaunchConsoleMenu> {
    /** B3b art (art/GUI_ATLAS.md): 176x222 on a 256x256 canvas. */
    private static final net.minecraft.resources.ResourceLocation TEXTURE =
            com.chazweimer.spacexworks.SpaceXWorks.id("textures/gui/launch_console_screen.png");

    public LaunchConsoleScreen(LaunchConsoleMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 222;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Button.builder(Component.translatable("gui.spacexworks.umbilicals"), button -> click(LaunchConsoleMenu.BUTTON_UMBILICAL))
                .bounds(leftPos + 8, topPos + 168, 78, 20)
                .build());
        addRenderableWidget(Button.builder(Component.translatable("gui.spacexworks.start_countdown"), button -> click(LaunchConsoleMenu.BUTTON_COUNTDOWN))
                .bounds(leftPos + 90, topPos + 168, 78, 20)
                .build());
        staticFire = addRenderableWidget(Button.builder(Component.translatable("gui.spacexworks.static_fire"), button -> click(LaunchConsoleMenu.BUTTON_STATIC_FIRE))
                .bounds(leftPos + 8, topPos + 192, 66, 20)
                .build());
        staticFire.active = (menu.flags() & 16384) != 0;
        addRenderableWidget(Button.builder(Component.translatable("gui.spacexworks.abort"), button -> click(LaunchConsoleMenu.BUTTON_ABORT))
                .bounds(leftPos + 76, topPos + 192, 44, 20)
                .build());
        addRenderableWidget(Button.builder(Component.translatable("gui.spacexworks.clear_record"), button -> click(LaunchConsoleMenu.BUTTON_CLEAR))
                .bounds(leftPos + 122, topPos + 192, 46, 20)
                .build());
    }

    private Button staticFire;

    @Override
    protected void containerTick() {
        super.containerTick();
        if (staticFire != null) {
            staticFire.active = (menu.flags() & 16384) != 0;
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        int flags = menu.flags();
        int y = com.chazweimer.spacexworks.falcon.ConsoleLayout.TEXT_TOP;
        // Wrench link: an unlinked console says so in place of the mated status.
        y = line(graphics, title.getString() + ((flags & 32768) != 0 ? "  Mated: " + yes(flags, 1)
                : "  " + Component.translatable("screen.spacexworks.console.not_linked").getString())
                + ((flags & 65536) != 0 ? "  Payload: yes" : ""), y);
        // Idea 7: the locked 5-step checklist (step 1 includes the TEA-TEB cartridge; step 5 always passes).
        boolean[] steps = {(flags & 1024) != 0, (flags & 2048) != 0, (flags & 2) != 0, (flags & 4) != 0, true};
        for (int i = 0; i < steps.length; i++) {
            y = line(graphics, (i + 1) + ". " + com.chazweimer.spacexworks.falcon.LaunchChecklist.STEP_NAMES[i] + ": "
                    + (steps[i] ? "GO" : "NO-GO"), y);
        }
        // Weather and countdown share a line so the 5 checklist steps fit above the buttons.
        int seconds = menu.countdownTicks() == 0 ? 0 : (menu.countdownTicks() + 19) / 20;
        y = line(graphics, ((flags & 256) != 0 ? "Weather NO-GO" : "Weather: GO") + "  Countdown: " + seconds, y);
        String fuelLine = fuelingLine();
        y = line(graphics, (flags & 8192) != 0
                ? net.minecraft.network.chat.Component.translatable("screen.spacexworks.console.static_fire_running").getString()
                : (flags & 4096) != 0
                ? "Flight: " + net.minecraft.network.chat.Component.translatable("screen.spacexworks.console.scrubbed_static_fire").getString()
                : (flags & 512) != 0
                ? "Flight: " + net.minecraft.network.chat.Component.translatable("screen.spacexworks.console.scrubbed_pad_abort").getString()
                : (flags & 16) != 0
                ? "Flight: " + com.chazweimer.spacexworks.falcon.FlightTimeline.clock(menu.flightSeconds()) + " " + phaseName(menu.flightPhase(), menu.flightSeconds())
                : fuelLine != null ? fuelLine : "Liftoff: no", y);
        y = line(graphics, "LOX " + menu.loxAmount() + " mB " + tier(menu.loxTier()), y);
        y = line(graphics, "RP-1 " + menu.rp1Amount() + " mB " + tier(menu.rp1Tier()), y);
        y = line(graphics, com.chazweimer.spacexworks.falcon.ConsoleLayout.altitudeLine(menu.altitude(), menu.velocity()), y);
        String why = com.chazweimer.spacexworks.falcon.ConsoleLayout.reasons(menu.reasons());
        if (!why.isEmpty()) {
            y = wrapped(graphics, why, y);
        }
        y = wrapped(graphics, com.chazweimer.spacexworks.falcon.ConsoleLayout.remainingLine(menu.remaining(), recovery(menu.recovery())), y);
        y = wrapped(graphics, "Engines: " + engines(), y);
        // Landing zone last, so it never displaces existing text (wrapped() clips at TEXT_BOTTOM, above the buttons).
        wrapped(graphics, (flags & 32) != 0
                ? Component.translatable("screen.spacexworks.console.landing_zone", menu.zoneX() + " " + menu.zoneY() + " " + menu.zoneZ()).getString()
                : Component.translatable("screen.spacexworks.console.landing_zone_auto").getString(), y);
    }

    /**
     * Phase 2 fueling status for the flight line while no flight is shown: step and time left, or the scrub reason.
     * Null when fueling is idle with no scrub, so the old "Liftoff: no" stays.
     */
    private String fuelingLine() {
        var steps = com.chazweimer.spacexworks.fueling.FuelingSequence.Step.values();
        var scrubs = com.chazweimer.spacexworks.fueling.FuelingSequence.Scrub.values();
        int raw = menu.fuelingStep();
        var step = steps[Math.max(0, Math.min(steps.length - 1, raw & 15))];
        boolean paused = (raw & 16) != 0;
        var scrub = scrubs[Math.max(0, Math.min(scrubs.length - 1, menu.fuelingScrub()))];
        if (step.active()) {
            return "Fuel: " + step.label() + " " + com.chazweimer.spacexworks.fueling.FuelingSequence.secondsLeft(step, menu.fuelingTicks()) + "s";
        }
        if (scrub != com.chazweimer.spacexworks.fueling.FuelingSequence.Scrub.NONE) {
            return "Scrub: " + scrub.label();
        }
        if (step == com.chazweimer.spacexworks.fueling.FuelingSequence.Step.READY) return "Fuel: loaded, ready";
        if (paused) return "Fuel: paused (press Countdown)";
        return null;
    }

    /** Draws text wrapped to the panel width (the 10-engine status line is wider than the 176 px panel). */
    private int wrapped(GuiGraphics graphics, String text, int y) {
        for (net.minecraft.util.FormattedCharSequence part : font.split(Component.literal(text), imageWidth - 16)) {
            if (y + com.chazweimer.spacexworks.falcon.ConsoleLayout.LINE_HEIGHT <= com.chazweimer.spacexworks.falcon.ConsoleLayout.TEXT_BOTTOM) {
                graphics.drawString(font, part, 8, y, 0x404040, false);
            }
            y += com.chazweimer.spacexworks.falcon.ConsoleLayout.LINE_HEIGHT;
        }
        return y;
    }

    private String engines() {
        StringBuilder text = new StringBuilder();
        for (int slot = 0; slot < 10; slot++) {
            if (slot > 0) {
                text.append(' ');
            }
            text.append(engineName(menu.engineCode(slot)));
        }
        return text.toString();
    }

    private int line(GuiGraphics graphics, String text, int y) {
        if (y + com.chazweimer.spacexworks.falcon.ConsoleLayout.LINE_HEIGHT <= com.chazweimer.spacexworks.falcon.ConsoleLayout.TEXT_BOTTOM) {
            graphics.drawString(font, text, 8, y, 0x404040, false);
        }
        return y + com.chazweimer.spacexworks.falcon.ConsoleLayout.LINE_HEIGHT;
    }

    private void click(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    private static String phaseName(int phase, int seconds) {
        return switch (phase) {
            case 1 -> "climb";
            case 2 -> phaseDetail(seconds);
            case 3 -> "landing burn";
            default -> "ended";
        };
    }

    private static String phaseDetail(int seconds) {
        int n = com.chazweimer.spacexworks.falcon.FlightTimeline.reachedCount((long) seconds * 20L);
        String[] names = {"climb", "Max-Q", "MECO", "stage sep", "boostback", "coast/entry", "landing"};
        return n == 0 ? "off-screen" : names[Math.min(n, names.length - 1)];
    }

    private static String yes(int flags, int bit) {
        return (flags & bit) != 0 ? "yes" : "no";
    }

    private static String tier(int ordinal) {
        if (ordinal < 0 || ordinal >= PropellantTier.values().length) {
            return "-";
        }
        return PropellantTier.values()[ordinal].name().toLowerCase();
    }

    private static String recovery(int state) {
        if (state == 1) {
            return "recovered";
        }
        if (state == 2) {
            return "lost";
        }
        if (state == 3) {
            return Component.translatable("screen.spacexworks.console.expended").getString();
        }
        return "-";
    }

    private static String engineName(int code) {
        return switch (code) {
            case MountedEngine.NOMINAL -> "ok";
            case MountedEngine.DEGRADED -> "deg";
            case MountedEngine.SHUTDOWN -> "shut";
            case MountedEngine.FAILURE -> "fail";
            case MountedEngine.LOST -> "lost";
            default -> "-";
        };
    }
}
