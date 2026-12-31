package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.client.gui.GuiDraw;
import com.chazweimer.spacexworks.client.gui.GuiText;
import com.chazweimer.spacexworks.starship.StarshipConsoleLogic;
import com.chazweimer.spacexworks.starship.StarshipConsoleLogic.Light;
import com.chazweimer.spacexworks.starship.StarshipConsoleMenu;
import com.chazweimer.spacexworks.starship.StarshipFlightEntity;
import com.chazweimer.spacexworks.starship.StarshipSpec;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/**
 * Starship launch console: a mission-control style screen drawn in code with the in-house GUI kit
 * ({@code client/gui}). Shows only values synced by {@link StarshipConsoleMenu}; the buttons send the existing
 * fueling start and launch actions.
 */
public final class StarshipConsoleScreen extends AbstractContainerScreen<StarshipConsoleMenu> {
    private static final int W = 316;
    private static final int H = 176;
    private static final float BOOT_SECONDS = 0.9f;
    private static final int HISTORY = 80;

    private long openedAt = -1;
    private long lastFrameNanos;
    private boolean bootSkipped;
    private float time;

    private final float[] loadHistory = new float[HISTORY];
    private final float[] altHistory = new float[HISTORY];
    private int historyCount;
    private int sampleTicker;

    private float shownEnergy = -1;
    private int lastEnergy = -1;
    private float energyTrend; // smoothed: >0 rising, <0 falling
    private final float[] shownFill = {-1, -1, -1, -1};

    private ConsoleButton fuelButton;
    private ConsoleButton launchButton;

    public StarshipConsoleScreen(StarshipConsoleMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = W;
        this.imageHeight = H;
    }

    @Override
    protected void init() {
        super.init();
        if (openedAt < 0) openedAt = System.nanoTime();
        fuelButton = addRenderableWidget(new ConsoleButton(leftPos + 6, topPos + 154, 70, 18, "FUEL", GuiDraw.ACCENT,
                () -> click(StarshipConsoleMenu.BUTTON_FUEL)));
        launchButton = addRenderableWidget(new ConsoleButton(leftPos + 80, topPos + 154, 76, 18, "LAUNCH", GuiDraw.GREEN,
                () -> click(StarshipConsoleMenu.BUTTON_LAUNCH)));
    }

    private void click(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    private float sinceOpen() {
        return openedAt < 0 ? 0 : (System.nanoTime() - openedAt) / 1.0e9f;
    }

    private boolean booting() {
        return !bootSkipped && sinceOpen() < BOOT_SECONDS;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (booting()) {
            bootSkipped = true;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (booting() && keyCode != 256) {
            bootSkipped = true;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (++sampleTicker >= 5) {
            sampleTicker = 0;
            pushSample();
        }
        int e = menu.energy();
        if (lastEnergy >= 0 && e != lastEnergy) {
            energyTrend = Mth.clamp(energyTrend + (e > lastEnergy ? 0.5f : -0.5f), -1f, 1f);
        } else {
            energyTrend *= 0.9f;
        }
        lastEnergy = e;
        if (fuelButton != null) {
            int step = menu.step();
            fuelButton.active = step == StarshipConsoleLogic.STEP_IDLE && menu.countdown() < 0 && menu.boosterPresent();
            launchButton.active = step == StarshipConsoleLogic.STEP_READY && menu.countdown() < 0
                    && menu.boosterPresent() && menu.shipPresent();
        }
    }

    private void pushSample() {
        float load = totalLoadPercent();
        float alt = menu.inFlight() ? Math.max(0, menu.altitude()) : 0;
        if (historyCount < HISTORY) {
            loadHistory[historyCount] = load;
            altHistory[historyCount] = alt;
            historyCount++;
        } else {
            System.arraycopy(loadHistory, 1, loadHistory, 0, HISTORY - 1);
            System.arraycopy(altHistory, 1, altHistory, 0, HISTORY - 1);
            loadHistory[HISTORY - 1] = load;
            altHistory[HISTORY - 1] = alt;
        }
    }

    private float totalLoadPercent() {
        long have = (long) menu.boosterLox() + menu.boosterCh4() + menu.shipLox() + menu.shipCh4();
        return have * 100f / StarshipSpec.STACK_PROPELLANT_MB;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = System.nanoTime();
        float dt = lastFrameNanos == 0 ? 0.016f : Math.min(0.1f, (now - lastFrameNanos) / 1.0e9f);
        lastFrameNanos = now;
        time += dt;
        renderBackground(g, mouseX, mouseY, partialTick);
        boolean boot = booting();
        for (var w : renderables) {
            if (w instanceof ConsoleButton b) b.hidden = boot;
        }
        if (fuelButton != null) fuelButton.frame(dt, mouseX, mouseY);
        if (launchButton != null) launchButton.frame(dt, mouseX, mouseY);
        int x = leftPos, y = topPos;
        float t = sinceOpen();
        GuiDraw.backdrop(g, x, y, W, H, 1f);
        if (boot) {
            drawBoot(g, x, y, t);
            return;
        }
        float after = bootSkipped ? Math.max(0.3f, t) : t - BOOT_SECONDS;
        drawHeader(g, x, y, StarshipConsoleLogic.staggered(after, 0, 0f, 0.06f, 0.35f));
        drawChecklist(g, x, y, StarshipConsoleLogic.staggered(after, 1, 0f, 0.06f, 0.35f), dt);
        drawStack(g, x, y, StarshipConsoleLogic.staggered(after, 2, 0f, 0.06f, 0.35f), dt);
        drawRight(g, x, y, StarshipConsoleLogic.staggered(after, 3, 0f, 0.06f, 0.35f), dt);
        for (var r : renderables) r.render(g, mouseX, mouseY, partialTick);
        drawFooterStatus(g, x, y, StarshipConsoleLogic.staggered(after, 4, 0f, 0.06f, 0.35f));
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
    }

    // ---- boot ----
    private void drawBoot(GuiGraphics g, int x, int y, float t) {
        float p = StarshipConsoleLogic.clamp01(t / (BOOT_SECONDS - 0.15f));
        GuiText.scaledCenter(g, font, "STARBASE OS", x + W / 2, y + 62, 2f, GuiDraw.ACCENT, 1f);
        GuiText.center(g, font, "STARSHIP LAUNCH CONSOLE", x + W / 2, y + 84, GuiDraw.TEXT_DIM, 1f);
        int bw = 160, bx = x + W / 2 - bw / 2, by = y + 100;
        g.fill(bx, by, bx + bw, by + 6, 0xFF0C121B);
        GuiDraw.outline(g, bx, by, bw, 6, GuiDraw.BORDER);
        int fill = Math.round((bw - 2) * StarshipConsoleLogic.easeInOutQuad(p));
        g.fill(bx + 1, by + 1, bx + 1 + fill, by + 5, GuiDraw.ACCENT);
        String[] msgs = {"LINKING PAD B", "SYNCING TELEMETRY", "LOADING CHECKLIST", "READY"};
        GuiText.center(g, font, msgs[Math.min(3, (int) (p * 4))], x + W / 2, y + 112, GuiDraw.TEXT, 1f);
        GuiText.center(g, font, "click to skip", x + W / 2, y + H - 14, GuiDraw.TEXT_DIM, 0.8f);
        GuiDraw.scanlines(g, x + 1, y + 1, W - 2, H - 2, 0.25f);
        int sweep = y + 1 + (int) ((t * 140) % (H - 2));
        g.fill(x + 1, sweep, x + W - 1, sweep + 1, GuiDraw.withAlpha(GuiDraw.ACCENT, 0.25f));
    }

    // ---- header ----
    private String stateText() {
        int cd = menu.countdown();
        if (menu.inFlight()) return "IN FLIGHT";
        if (cd >= 0) return "COUNTDOWN";
        if (menu.scrub() != 0 && menu.step() == 0) return "SCRUB";
        int step = menu.step();
        if (step >= 1 && step <= 4) return "FUELING";
        if (step == 5) return "READY";
        if (menu.boosterCatch() == 1 || menu.shipCatch() == 1) return "RECOVERED";
        return "STANDBY";
    }

    private int stateColor() {
        return switch (stateText()) {
            case "IN FLIGHT", "COUNTDOWN" -> GuiDraw.AMBER;
            case "SCRUB" -> GuiDraw.RED;
            case "READY", "RECOVERED" -> GuiDraw.GREEN;
            case "FUELING" -> GuiDraw.ACCENT;
            default -> GuiDraw.TEXT_DIM;
        };
    }

    private void drawHeader(GuiGraphics g, int x, int y, float a) {
        if (a <= 0) return;
        g.fill(x + 2, y + 2, x + W - 2, y + 15, GuiDraw.withAlpha(0xFF0E1620, a));
        g.fill(x + 2, y + 15, x + W - 2, y + 16, GuiDraw.withAlpha(GuiDraw.ACCENT_DIM, a));
        GuiText.shadow(g, font, "STARBASE OS", x + 7, y + 5, GuiDraw.ACCENT, a);
        GuiText.draw(g, font, "// STARSHIP LAUNCH CONSOLE", x + 7 + font.width("STARBASE OS") + 4, y + 5, GuiDraw.TEXT, a);
        String st = stateText();
        int col = stateColor();
        int tw = font.width(st);
        int px = x + W - 8 - tw - 10;
        g.fill(px, y + 3, x + W - 5, y + 14, GuiDraw.withAlpha(GuiDraw.mix(col, 0xFF000000, 0.75f), a));
        GuiDraw.outline(g, px, y + 3, x + W - 5 - px, 11, GuiDraw.withAlpha(col, a * 0.8f));
        float pulse = 0.5f + 0.5f * Mth.sin(time * 6f);
        GuiDraw.light(g, px + 3, y + 6, col, true, pulse, a);
        GuiText.draw(g, font, st, px + 10, y + 5, col, a);
    }

    // ---- left: checklist ----
    private void drawChecklist(GuiGraphics g, int x, int y, float a, float dt) {
        if (a <= 0) return;
        int px = x + 4, py = y + 18, pw = 106, ph = 132;
        GuiDraw.panel(g, px, py, pw, ph, GuiDraw.ACCENT, a);
        GuiText.draw(g, font, "SEQUENCE", px + 5, py + 4, GuiDraw.ACCENT, a);
        GuiText.right(g, font, "190 s", px + pw - 5, py + 4, GuiDraw.TEXT_DIM, a);

        int step = menu.step();
        int cd = menu.countdown();
        int scrubStep = menu.scrub() != 0 ? menu.scrubStep() : 0;
        boolean flight = menu.inFlight();
        float pulse = 0.5f + 0.5f * Mth.sin(time * 6f);
        for (int i = 0; i < 5; i++) {
            int ry = py + 16 + i * 15;
            Light l = StarshipConsoleLogic.rowState(i, step, scrubStep, cd, flight);
            int col = switch (l) {
                case DONE -> GuiDraw.GREEN;
                case ACTIVE -> GuiDraw.ACCENT;
                case SCRUB -> GuiDraw.RED;
                case PENDING -> GuiDraw.TEXT_DIM;
            };
            if (l == Light.ACTIVE) g.fill(px + 2, ry - 2, px + pw - 2, ry + 12, GuiDraw.withAlpha(GuiDraw.ACCENT, a * 0.08f));
            GuiDraw.light(g, px + 5, ry, col, l != Light.PENDING, l == Light.ACTIVE ? pulse : 1f, a);
            GuiText.draw(g, font, StarshipConsoleLogic.ROWS[i], px + 14, ry - 1, l == Light.PENDING ? GuiDraw.TEXT_DIM : GuiDraw.TEXT, a);
            String tag = switch (l) {
                case DONE -> "DONE";
                case ACTIVE -> "";
                case SCRUB -> "SCRUB";
                case PENDING -> StarshipConsoleLogic.ROW_SECONDS[i] + "s";
            };
            GuiText.right(g, font, tag, px + pw - 5, ry - 1, col, a);
            if (l == Light.ACTIVE) {
                float prog = StarshipConsoleLogic.rowProgress(i, step, menu.ticks(), cd);
                g.fill(px + 14, ry + 9, px + pw - 5, ry + 10, GuiDraw.withAlpha(0xFF1C2632, a));
                g.fill(px + 14, ry + 9, px + 14 + Math.round((pw - 19) * prog), ry + 10, GuiDraw.withAlpha(GuiDraw.ACCENT, a));
            }
        }
        // clock
        int cy = py + 94;
        g.fill(px + 4, cy, px + pw - 4, cy + 1, GuiDraw.withAlpha(GuiDraw.BORDER, a));
        int secs = flight ? -1 : StarshipConsoleLogic.tMinusSeconds(step, menu.ticks(), cd);
        String clock = flight ? "T+" : StarshipConsoleLogic.clock(secs);
        int ccol = cd >= 0 ? (cd <= 60 ? GuiDraw.RED : GuiDraw.AMBER) : secs >= 0 ? GuiDraw.ACCENT : GuiDraw.TEXT_DIM;
        if (flight) {
            clock = "FLIGHT";
            ccol = GuiDraw.AMBER;
        } else if (step == 5 && cd < 0) {
            clock = "T-00:10";
            ccol = GuiDraw.GREEN;
        }
        GuiText.scaledCenter(g, font, clock, px + pw / 2, cy + 5, 2f, ccol, a);
        String sub;
        if (flight) sub = flightModeName(menu.flightMode());
        else if (cd >= 0) sub = "LAUNCH COUNTDOWN";
        else if (step >= 1 && step <= 4) sub = com.chazweimer.spacexworks.fueling.FuelingSequence.Step.values()[step].label().toUpperCase(java.util.Locale.ROOT);
        else if (step == 5) sub = "GO FOR LAUNCH";
        else if (menu.scrub() != 0) sub = "SCRUB: " + StarshipConsoleLogic.scrubLabel(menu.scrub()).toUpperCase(java.util.Locale.ROOT);
        else sub = "HOLD";
        GuiText.fit(g, font, sub, px + 5 + Math.max(0, (pw - 10 - font.width(sub)) / 2), cy + 25, pw - 10,
                menu.scrub() != 0 && step == 0 ? GuiDraw.RED : GuiDraw.TEXT_DIM, a);
    }

    private static String flightModeName(int mode) {
        return switch (mode) {
            case StarshipFlightEntity.MODE_STACK -> "ASCENT";
            case StarshipFlightEntity.MODE_SHIP -> "SHIP TO ORBIT";
            case StarshipFlightEntity.MODE_BOOSTER_RETURN -> "BOOSTER RETURN";
            case StarshipFlightEntity.MODE_SHIP_RETURN -> "SHIP RETURN";
            case StarshipFlightEntity.MODE_BOOSTER_SEPARATED -> "HOT STAGING";
            default -> "IN FLIGHT";
        };
    }

    // ---- center: stack schematic and tanks ----
    private void drawStack(GuiGraphics g, int x, int y, float a, float dt) {
        if (a <= 0) return;
        int px = x + 112, py = y + 18, pw = 100, ph = 132;
        GuiDraw.panel(g, px, py, pw, ph, GuiDraw.ACCENT, a);
        GuiText.draw(g, font, "VEHICLE", px + 5, py + 4, GuiDraw.ACCENT, a);
        String stacked = menu.boosterPresent() && menu.shipPresent() ? "STACKED" : menu.boosterPresent() ? "BOOSTER" : "NO STACK";
        GuiText.right(g, font, stacked, px + pw - 5, py + 4, stacked.equals("STACKED") ? GuiDraw.GREEN : GuiDraw.TEXT_DIM, a);

        // geometry
        int cx = px + 46;
        int top = py + 16;
        int shipH = 44, boostH = 56;
        int halfW = 7;
        int shipTop = top + 8;
        int sep = shipTop + shipH;
        int boostBottom = sep + boostH;
        boolean booster = menu.boosterPresent();
        boolean ship = menu.shipPresent();
        boolean flight = menu.inFlight();

        // tower on the left
        int tx = px + 11;
        int towerCol = GuiDraw.withAlpha(0xFF4A5968, a);
        g.fill(tx, py + 15, tx + 2, boostBottom + 6, towerCol);
        g.fill(tx + 6, py + 15, tx + 8, boostBottom + 6, towerCol);
        for (int ty = py + 18; ty < boostBottom + 4; ty += 6) {
            g.fill(tx + 2, ty, tx + 6, ty + 1, GuiDraw.withAlpha(0xFF35424F, a));
            g.fill(tx + 2, ty, tx + 3, ty + 5, GuiDraw.withAlpha(0xFF35424F, a));
        }
        // carriage + chopsticks at the synced carriage height (range +85..+148)
        int carY = menu.carriageY();
        float cf = Mth.clamp((carY - 85) / 63f, 0f, 1f);
        int chy = (boostBottom - 4) - Math.round(cf * (boostBottom - 4 - (py + 18)));
        g.fill(tx + 1, chy, tx + 8, chy + 3, GuiDraw.withAlpha(GuiDraw.AMBER, a * 0.9f));
        boolean closed = menu.arm(0) == 2 || menu.arm(1) == 2;
        int armEnd = closed ? cx - halfW : cx - halfW - 6;
        g.fill(tx + 8, chy + 1, Math.max(tx + 9, armEnd), chy + 2, GuiDraw.withAlpha(closed ? GuiDraw.GREEN : 0xFF8A98A6, a));

        // OLM: deck and legs
        int olmY = boostBottom;
        g.fill(cx - 20, olmY, cx + 20, olmY + 3, GuiDraw.withAlpha(0xFF5C6A78, a));
        g.fill(cx - 17, olmY + 3, cx - 14, olmY + 8, GuiDraw.withAlpha(0xFF465360, a));
        g.fill(cx + 14, olmY + 3, cx + 17, olmY + 8, GuiDraw.withAlpha(0xFF465360, a));
        g.fill(cx - 22, olmY + 8, cx + 22, olmY + 9, GuiDraw.withAlpha(0xFF2E3945, a));

        float ghost = flight ? 0.25f : 1f;
        // ship
        if (ship || flight) {
            int body = GuiDraw.withAlpha(GuiDraw.STEEL, a * ghost);
            int dark = GuiDraw.withAlpha(GuiDraw.STEEL_DARK, a * ghost);
            // nose cone
            for (int i = 0; i < 8; i++) {
                int hw = Math.max(1, Math.round(halfW * (i + 1) / 8f));
                g.fill(cx - hw, shipTop - 8 + i, cx + hw, shipTop - 7 + i, body);
            }
            g.fill(cx - halfW, shipTop, cx + halfW, sep, body);
            g.fill(cx + halfW - 2, shipTop, cx + halfW, sep, dark);
            g.fill(cx - halfW, shipTop, cx - halfW + 1, sep, GuiDraw.withAlpha(0xFFE6EDF3, a * ghost));
            // flaps
            g.fill(cx - halfW - 3, shipTop + 1, cx - halfW, shipTop + 8, dark);
            g.fill(cx + halfW, shipTop + 1, cx + halfW + 3, shipTop + 8, dark);
            g.fill(cx - halfW - 3, sep - 12, cx - halfW, sep - 2, dark);
            g.fill(cx + halfW, sep - 12, cx + halfW, sep - 2, dark);
            // tiles on the left half
            g.fill(cx - halfW + 1, shipTop, cx - 2, sep, GuiDraw.withAlpha(0xFF2B3138, a * ghost * 0.85f));
        } else {
            GuiDraw.outline(g, cx - halfW, shipTop, halfW * 2, shipH, GuiDraw.withAlpha(GuiDraw.TEXT_DIM, a * 0.5f));
        }
        // booster
        if (booster || flight) {
            int body = GuiDraw.withAlpha(GuiDraw.STEEL, a * ghost);
            int dark = GuiDraw.withAlpha(GuiDraw.STEEL_DARK, a * ghost);
            g.fill(cx - halfW, sep, cx + halfW, boostBottom, body);
            g.fill(cx + halfW - 2, sep, cx + halfW, boostBottom, dark);
            g.fill(cx - halfW, sep, cx - halfW + 1, boostBottom, GuiDraw.withAlpha(0xFFE6EDF3, a * ghost));
            g.fill(cx - halfW, sep, cx + halfW, sep + 2, GuiDraw.withAlpha(0xFF3A424B, a * ghost)); // hot staging ring
            // grid fins
            g.fill(cx - halfW - 3, sep + 4, cx - halfW, sep + 8, dark);
            g.fill(cx + halfW, sep + 4, cx + halfW + 3, sep + 8, dark);
            // engines
            for (int i = -2; i <= 2; i++) {
                g.fill(cx + i * 3 - 1, boostBottom, cx + i * 3 + 1, boostBottom + 2, GuiDraw.withAlpha(0xFF3A424B, a * ghost));
            }
            if (menu.countdown() >= 0 && menu.countdown() < 60) {
                int fl = 3 + (int) (pulse01() * 4);
                g.fill(cx - 5, boostBottom + 2, cx + 5, boostBottom + 2 + fl, GuiDraw.withAlpha(0xFFFF8A2A, a * 0.8f));
                g.fill(cx - 2, boostBottom + 2, cx + 2, boostBottom + 1 + fl, GuiDraw.withAlpha(0xFFFFE08A, a * 0.9f));
            }
        } else {
            GuiDraw.outline(g, cx - halfW, sep, halfW * 2, boostH, GuiDraw.withAlpha(GuiDraw.TEXT_DIM, a * 0.5f));
        }

        // tank bars to the right of the stack: ship LOX/CH4 on top, booster LOX/CH4 below
        int b1 = px + 66, b2 = px + 76, bw = 7;
        int sTop = shipTop - 2, sBot = sep - 2;
        int bTop = sep + 3, bBot = boostBottom;
        float[] target = {
                ship ? frac(menu.shipLox(), StarshipSpec.loxShare(StarshipSpec.SHIP_PROPELLANT_MB)) : 0,
                ship ? frac(menu.shipCh4(), StarshipSpec.ch4Share(StarshipSpec.SHIP_PROPELLANT_MB)) : 0,
                booster ? frac(menu.boosterLox(), StarshipSpec.loxShare(StarshipSpec.BOOSTER_PROPELLANT_MB)) : 0,
                booster ? frac(menu.boosterCh4(), StarshipSpec.ch4Share(StarshipSpec.BOOSTER_PROPELLANT_MB)) : 0,
        };
        for (int i = 0; i < 4; i++) {
            shownFill[i] = shownFill[i] < 0 ? target[i] : StarshipConsoleLogic.approach(shownFill[i], target[i], dt, 6f);
        }
        GuiDraw.tank(g, b1, sTop, bw, sBot - sTop, shownFill[0], GuiDraw.LOX, time, a);
        GuiDraw.tank(g, b2, sTop, bw, sBot - sTop, shownFill[1], GuiDraw.CH4, time + 1.3f, a);
        GuiDraw.tank(g, b1, bTop, bw, bBot - bTop, shownFill[2], GuiDraw.LOX, time + 0.6f, a);
        GuiDraw.tank(g, b2, bTop, bw, bBot - bTop, shownFill[3], GuiDraw.CH4, time + 2.1f, a);
        GuiText.center(g, font, "L", b1 + bw / 2, sTop - 9, GuiDraw.LOX, a);
        GuiText.center(g, font, "C", b2 + bw / 2, sTop - 9, GuiDraw.CH4, a);
        // percentages under vehicle label area: small text next to bars is too narrow; show totals at left bottom
    }

    private float pulse01() {
        return 0.5f + 0.5f * Mth.sin(time * 12f);
    }

    private static float frac(int v, int max) {
        return max <= 0 ? 0 : Mth.clamp(v / (float) max, 0f, 1f);
    }

    private static String pct(float f) {
        return Math.round(f * 100) + "%";
    }

    // ---- right: power, telemetry, state ----
    private void drawRight(GuiGraphics g, int x, int y, float a, float dt) {
        if (a <= 0) return;
        int px = x + 214, py = y + 18, pw = 98, ph = 132;
        GuiDraw.panel(g, px, py, pw, ph, GuiDraw.ACCENT, a);
        // power
        GuiText.draw(g, font, "POWER", px + 5, py + 4, GuiDraw.ACCENT, a);
        int energy = menu.energy();
        float ef = frac(energy, StarshipSpec.LAUNCH_RF);
        shownEnergy = shownEnergy < 0 ? ef : StarshipConsoleLogic.approach(shownEnergy, ef, dt, 5f);
        boolean enough = energy >= StarshipSpec.LAUNCH_RF;
        int pcol = enough ? GuiDraw.GREEN : energyTrend < -0.1f ? GuiDraw.AMBER : energyTrend > 0.1f ? GuiDraw.ACCENT : GuiDraw.AMBER;
        if (!enough && energyTrend > 0.1f) pcol = GuiDraw.ACCENT;
        GuiText.right(g, font, StarshipConsoleLogic.percent(energy, StarshipSpec.LAUNCH_RF) + "%", px + pw - 5, py + 4, pcol, a);
        GuiDraw.segments(g, px + 5, py + 14, pw - 10, 6, shownEnergy, 20, pcol, a);
        GuiText.draw(g, font, fmtM(energy) + " / 10.0M RF", px + 5, py + 22, GuiDraw.TEXT, a);
        String trend = enough ? "LAUNCH POWER OK" : energyTrend > 0.1f ? "CHARGING" : energyTrend < -0.1f ? "DRAINING" : "BELOW 10M RF";
        GuiText.draw(g, font, trend, px + 5, py + 31, enough ? GuiDraw.GREEN : GuiDraw.TEXT_DIM, a);

        // telemetry chart
        g.fill(px + 4, py + 41, px + pw - 4, py + 42, GuiDraw.withAlpha(GuiDraw.BORDER, a));
        boolean flight = menu.inFlight();
        GuiText.draw(g, font, flight ? "ALTITUDE" : "LOAD %", px + 5, py + 45, GuiDraw.ACCENT, a);
        int cx0 = px + 5, cy0 = py + 55, cw = pw - 10, ch = 30;
        if (flight) {
            float max = 240f;
            GuiDraw.chart(g, cx0, cy0, cw, ch, altHistory, historyCount, HISTORY, max, GuiDraw.AMBER, a);
            GuiText.right(g, font, menu.altitude() + " m", px + pw - 5, py + 45, GuiDraw.TEXT, a);
        } else {
            GuiDraw.chart(g, cx0, cy0, cw, ch, loadHistory, historyCount, HISTORY, 100f, GuiDraw.ACCENT, a);
            GuiText.right(g, font, Math.round(totalLoadPercent()) + "%", px + pw - 5, py + 45, GuiDraw.TEXT, a);
        }

        // vehicle state
        g.fill(px + 4, py + 88, px + pw - 4, py + 89, GuiDraw.withAlpha(GuiDraw.BORDER, a));
        int ly = py + 92;
        String raptors = "R " + (menu.boosterPresent() ? menu.boosterEngines() + "" : "-") + "/33 "
                + (menu.shipPresent() ? menu.shipEngines() + "" : "-") + "/6";
        GuiText.draw(g, font, raptors, px + 5, ly, GuiDraw.TEXT, a);
        if (flight) {
            GuiText.draw(g, font, "SPD " + String.format(java.util.Locale.ROOT, "%.1f", menu.speedTenths() / 10f) + " m/s", px + 5, ly + 10, GuiDraw.TEXT, a);
        } else {
            GuiText.draw(g, font, "CARR +" + menu.carriageY() + " " + PadArm(menu.arm(0)), px + 5, ly + 10, GuiDraw.TEXT, a);
        }
        int sl = StarshipSpec.loxShare(StarshipSpec.SHIP_PROPELLANT_MB), sc4 = StarshipSpec.ch4Share(StarshipSpec.SHIP_PROPELLANT_MB);
        int bl = StarshipSpec.loxShare(StarshipSpec.BOOSTER_PROPELLANT_MB), bc4 = StarshipSpec.ch4Share(StarshipSpec.BOOSTER_PROPELLANT_MB);
        String shipFill = menu.shipPresent() ? pct(frac(menu.shipLox(), sl)) + "/" + pct(frac(menu.shipCh4(), sc4)) : "--";
        String boostFill = menu.boosterPresent() ? pct(frac(menu.boosterLox(), bl)) + "/" + pct(frac(menu.boosterCh4(), bc4)) : "--";
        GuiText.draw(g, font, "S", px + 5, ly + 20, GuiDraw.TEXT_DIM, a);
        GuiText.draw(g, font, shipFill, px + 14, ly + 20, GuiDraw.TEXT, a);
        GuiText.draw(g, font, "B", px + 5, ly + 29, GuiDraw.TEXT_DIM, a);
        GuiText.draw(g, font, boostFill, px + 14, ly + 29, GuiDraw.TEXT, a);
        String bc = catchText(menu.boosterCatch(), 92);
        String sc = catchText(menu.shipCatch(), 140);
        GuiText.fit(g, font, "BC " + bc, px + 5, ly + 38, 46, catchColor(menu.boosterCatch()), a);
        GuiText.right(g, font, "SC " + sc, px + pw - 5, ly + 38, catchColor(menu.shipCatch()), a);
    }

    private static String PadArm(int s) {
        return s == 2 ? "CLSD" : s == 1 ? "PART" : "OPEN";
    }

    private static String catchText(int c, int height) {
        return c == 1 ? "+" + height : c == 2 ? "MISS" : "--";
    }

    private static int catchColor(int c) {
        return c == 1 ? GuiDraw.GREEN : c == 2 ? GuiDraw.RED : GuiDraw.TEXT_DIM;
    }

    private static String fmtM(int rf) {
        return String.format(java.util.Locale.ROOT, "%.2fM", rf / 1_000_000f);
    }

    private void drawFooterStatus(GuiGraphics g, int x, int y, float a) {
        if (a <= 0) return;
        int px = x + 160;
        String pad = "PAD B " + menu.built() + "/13";
        GuiText.draw(g, font, pad, px, y + 155, (menu.flags() & StarshipConsoleMenu.F_COMPLETE) != 0 ? GuiDraw.GREEN : GuiDraw.AMBER, a);
        String line2 = menu.scrub() != 0 && menu.step() == 0 ? "Scrub: " + StarshipConsoleLogic.scrubLabel(menu.scrub()) + ", kept"
                : "Payload: n/a";
        GuiText.fit(g, font, line2, px, y + 165, W - 164, GuiDraw.TEXT_DIM, a);
    }

    /** Flat button with an eased hover glow. */
    private final class ConsoleButton extends Button {
        private final String label;
        private final int accent;
        private float hover;
        boolean hidden;

        ConsoleButton(int x, int y, int w, int h, String label, int accent, Runnable action) {
            super(x, y, w, h, Component.literal(label), b -> action.run(), DEFAULT_NARRATION);
            this.label = label;
            this.accent = accent;
        }

        void frame(float dt, int mx, int my) {
            boolean over = active && isHoveredOrFocused() && !hidden;
            hover = StarshipConsoleLogic.approach(hover, over ? 1f : 0f, dt, 14f);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float partialTick) {
            if (hidden) return;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            int col = active ? accent : GuiDraw.TEXT_DIM;
            int bg = GuiDraw.mix(0xFF0E1620, GuiDraw.mix(accent, 0xFF000000, 0.55f), active ? 0.25f + 0.6f * hover : 0f);
            g.fill(x, y, x + w, y + h, bg);
            GuiDraw.outline(g, x, y, w, h, GuiDraw.mix(GuiDraw.BORDER, col, active ? 0.4f + 0.6f * hover : 0.2f));
            g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, GuiDraw.withAlpha(col, active ? 0.5f + 0.5f * hover : 0.3f));
            int lift = Math.round(hover);
            GuiText.center(g, font, label, x + w / 2, y + (h - 8) / 2 - lift + (hover > 0.5f ? 0 : 0), active ? GuiDraw.mix(col, 0xFFFFFFFF, 0.3f * hover) : col, 1f);
        }
    }
}
