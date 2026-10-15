package com.chazweimer.spacexworks.falcon;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Cleanup: strongback back-face ports and the rocket slot rules. */
class StrongbackPortsTest {
    @Test
    void portsStackUpTheBackFromTheBase() {
        assertEquals(StrongbackPorts.Port.LOX, StrongbackPorts.portAt(0));
        assertEquals(StrongbackPorts.Port.RP1, StrongbackPorts.portAt(3));
        assertEquals(StrongbackPorts.Port.POWER, StrongbackPorts.portAt(6));
        for (int dy : new int[] {1, 2, 4, 5, 7, 9, 39, 51}) {
            assertNull(StrongbackPorts.portAt(dy), "plain block " + (dy + 1));
        }
        assertEquals(0, StrongbackPorts.dy(StrongbackPorts.Port.LOX), "LOX on block 1");
        assertEquals(3, StrongbackPorts.dy(StrongbackPorts.Port.RP1), "RP-1 on block 4");
        assertEquals(6, StrongbackPorts.dy(StrongbackPorts.Port.POWER), "power on block 7");
        assertNull(StrongbackPorts.portAt(-1));
        for (StrongbackPorts.Port p : StrongbackPorts.Port.values()) {
            assertEquals(p, StrongbackPorts.portAt(StrongbackPorts.dy(p)));
        }
    }

    @Test
    void eachFluidPortTakesOnlyItsFamily() {
        assertTrue(StrongbackPorts.accepts(StrongbackPorts.Port.LOX, true, true));
        assertFalse(StrongbackPorts.accepts(StrongbackPorts.Port.LOX, true, false), "RP-1 refused at the LOX port");
        assertTrue(StrongbackPorts.accepts(StrongbackPorts.Port.RP1, true, false));
        assertFalse(StrongbackPorts.accepts(StrongbackPorts.Port.RP1, true, true), "LOX refused at the RP-1 port");
        assertFalse(StrongbackPorts.accepts(StrongbackPorts.Port.LOX, false, true), "coolant/catalyst never");
        assertFalse(StrongbackPorts.accepts(StrongbackPorts.Port.RP1, false, false));
        assertFalse(StrongbackPorts.accepts(StrongbackPorts.Port.POWER, true, true));
        assertFalse(StrongbackPorts.accepts(null, true, true));
    }

    @Test
    void fillIsCappedByNeedAndTheTransferBudget() {
        assertEquals(500, StrongbackPorts.fillAmount(1000, 300_000, 500));
        assertEquals(120, StrongbackPorts.fillAmount(1000, 120, 500), "never past the full load");
        assertEquals(0, StrongbackPorts.fillAmount(1000, 0, 500));
        assertEquals(0, StrongbackPorts.fillAmount(1000, 5000, 0), "budget used up this tick");
        assertEquals(40, StrongbackPorts.fillAmount(40, 5000, 500));
        assertEquals(0, StrongbackPorts.fillAmount(-5, 5000, 500));
    }

    @Test
    void rocketComesBackOnlyWhenEmptyOfPropellant() {
        assertTrue(StrongbackPorts.removable(0, 0));
        assertFalse(StrongbackPorts.removable(1, 0));
        assertFalse(StrongbackPorts.removable(0, 1));
    }

    @Test
    void padStates() {
        assertEquals(StrongbackPorts.PadState.MATED, StrongbackPorts.padState(true, true, false));
        assertEquals(StrongbackPorts.PadState.NO_STRUCTURE, StrongbackPorts.padState(false, false, true));
        assertEquals(StrongbackPorts.PadState.CENTRE_BLOCKED, StrongbackPorts.padState(false, true, false));
        assertEquals(StrongbackPorts.PadState.READY, StrongbackPorts.padState(false, true, true));
    }

    @Test
    void portsAreSpreadAndClearOfTheArms() {
        StrongbackPorts.Port[] ports = StrongbackPorts.Port.values();
        for (int i = 1; i < ports.length; i++) {
            assertEquals(3, StrongbackPorts.dy(ports[i]) - StrongbackPorts.dy(ports[i - 1]), "two plain blocks between ports");
        }
        for (StrongbackPorts.Port p : ports) {
            for (int arm : LaunchStructure.UMBILICAL_BLOCKS) {
                assertNotEquals(arm, StrongbackPorts.dy(p) + 1, "port block clear of arm block " + arm);
                assertNotEquals(arm, StrongbackPorts.dy(p), "port offset clear of arm block " + arm);
            }
        }
    }
}
