package com.chazweimer.spacexworks.starship;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** After a successful booster catch the carriage rises on its own to the ship catch height, inside the 60 s hold. */
class Phase4CarriageAutoRaiseTest {
    private static int run(CarriageSequence seq, int[] y, int maxTicks) {
        int ticks = 0;
        while (seq.moving() && ticks < maxTicks) {
            int n = seq.tick(y[0]);
            if (n != Integer.MIN_VALUE) y[0] = n;
            ticks++;
        }
        return ticks;
    }

    @Test
    void risesFromBoosterCatchToShipCatchWellWithinTheHold() {
        CarriageSequence seq = new CarriageSequence();
        int[] y = {PadLayout.boosterCatchY()};
        assertTrue(seq.start(y[0]));
        int ticks = run(seq, y, 100000);
        assertEquals(PadLayout.SHIP_CATCH_Y, y[0]);
        assertFalse(seq.moving());
        assertEquals(48 * CarriageSequence.TICKS_PER_BLOCK, ticks);
        assertTrue(ticks < StarshipFlightEntity.SHIP_HOLD_TICKS / 2, "arrives well within the 60 s hold: " + ticks);
        // stays put afterwards
        assertEquals(Integer.MIN_VALUE, seq.tick(y[0]));
        assertEquals(PadLayout.SHIP_CATCH_Y, y[0]);
    }

    @Test
    void staysInCarriageRangeAndMovesOneBlockAtATime() {
        CarriageSequence seq = new CarriageSequence();
        seq.start(PadLayout.CARRIAGE_MIN);
        int prev = PadLayout.CARRIAGE_MIN;
        int y = prev;
        while (seq.moving()) {
            int n = seq.tick(y);
            if (n != Integer.MIN_VALUE) {
                assertEquals(1, Math.abs(n - prev));
                assertTrue(n >= PadLayout.CARRIAGE_MIN && n <= PadLayout.CARRIAGE_MAX);
                prev = n;
                y = n;
            }
        }
        assertEquals(PadLayout.SHIP_CATCH_Y, y);
    }

    @Test
    void idleSequenceNeverMoves() {
        // Booster catch failed: nothing starts the sequence, so the carriage stays where it is.
        CarriageSequence seq = new CarriageSequence();
        for (int i = 0; i < 2000; i++) assertEquals(Integer.MIN_VALUE, seq.tick(92));
        assertFalse(seq.moving());
    }

    @Test
    void alreadyAtShipCatchDoesNotStart() {
        CarriageSequence seq = new CarriageSequence();
        assertFalse(seq.start(PadLayout.SHIP_CATCH_Y));
        assertFalse(seq.moving());
    }

    @Test
    void manualCancelStopsTheRise() {
        CarriageSequence seq = new CarriageSequence();
        seq.start(92);
        seq.tick(92);
        seq.cancel();
        assertFalse(seq.moving());
        assertEquals(Integer.MIN_VALUE, seq.tick(92));
    }

    @Test
    void onlyASuccessfulBoosterCatchStartsTheRaise() throws Exception {
        String t = Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/starship/TowerCatch.java"));
        int success = t.indexOf("Booster caught by the chopsticks at Y+");
        int start = t.indexOf("pad.startShipCatchRaise();");
        assertTrue(success > 0 && start > success, "raise starts after the booster catch succeeds");
        assertEquals(start, t.lastIndexOf("pad.startShipCatchRaise();"), "only one start point");
        // every failure path returns before the success announcement
        int firstFail = t.indexOf("return false;");
        assertTrue(firstFail < start);
    }
}
