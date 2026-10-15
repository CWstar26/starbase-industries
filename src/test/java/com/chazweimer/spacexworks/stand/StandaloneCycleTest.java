package com.chazweimer.spacexworks.stand;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Spec Keeper lock: the stand's own 5 s cycle (no controller) is a short test on both stands. */
class StandaloneCycleTest {
    private static String standSource() throws java.io.IOException {
        return java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/java/com/chazweimer/spacexworks/stand/TestStandBlockEntity.java"));
    }

    @Test
    void cycleIsAFiveSecondShortTest() {
        assertEquals(100, StandaloneCycle.DURATION_TICKS);
        assertEquals(5, StandaloneCycle.SECONDS);
        assertFalse(StandaloneCycle.appliesRoll());
        assertTrue(StandaloneCycle.SECONDS < TestProgram.ROLL_MIN_SECONDS);
        assertEquals(StandaloneCycle.DURATION_TICKS, TestStandBlockEntity.DURATION);
    }

    @Test
    void healthReportOnlyMatchesTheControllersShortTest() {
        assertEquals(ControllerStatus.STATUS_SHORT, StandaloneCycle.resultStatus(false));
        assertEquals(ControllerStatus.STATUS_SHORT_TESTED, StandaloneCycle.resultStatus(true));
        assertEquals(ControllerStatus.shortTestStatus(true), StandaloneCycle.resultStatus(true));
    }

    @Test
    void burnsTheLocked267PerSecondAtFullThrottle() {
        assertEquals(1_335, StandaloneCycle.propellant());
        assertEquals(TestProgram.PROPELLANT_MB_PER_SECOND * StandaloneCycle.SECONDS, StandaloneCycle.propellant());
        assertEquals(TestProgram.propellantFor(5), StandaloneCycle.propellant());
        assertEquals(828, TestProgram.loxPart(StandaloneCycle.propellant()));
        assertEquals(507, TestProgram.rp1Part(StandaloneCycle.propellant()));
    }

    @Test
    void perTickDrawAddsUpToTheStartCheckSplit() {
        int drawn = 0, lox = 0, rp1 = 0;
        for (int tick = 1; tick <= StandaloneCycle.DURATION_TICKS; tick++) {
            int target = StandaloneCycle.drawnBy(tick);
            assertTrue(target >= drawn);
            PropellantDraw step = PropellantDraw.step(drawn, target);
            lox += step.lox;
            rp1 += step.rp1;
            drawn = target;
        }
        assertEquals(1_335, drawn);
        assertEquals(828, lox);
        assertEquals(507, rp1);
    }

    @Test
    void needsTheFullAmountBeforeItStarts() {
        int need = StandaloneCycle.propellant();
        assertNotNull(PropellantDraw.plan(need, 828, 507));
        assertNull(PropellantDraw.plan(need, 827, 507));
        assertNull(PropellantDraw.plan(need, 828, 506));
        assertNull(PropellantDraw.plan(need, 100_000, 0));
    }

    @Test
    void standCycleNeverRollsOrExplodes() throws Exception {
        String src = standSource();
        String finish = src.substring(src.indexOf("private void finish()"), src.indexOf("public int lastStatus()"));
        assertFalse(finish.contains("resolveEngine"), finish);
        assertFalse(finish.contains("EXPLOSION_PERCENT"), finish);
        assertFalse(finish.contains("rollFreshEfficiency"), finish);
        assertTrue(finish.contains("StandaloneCycle.resultStatus"), finish);
        assertTrue(src.contains("hasPropellant(StandaloneCycle.propellant())"));
        assertFalse(src.contains("PROPELLANT_MB"), "the old 100 mB cycle draw must be gone");
    }
}
