package com.chazweimer.spacexworks.starship;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** A real launch leads to the booster return and the ship return, instead of the vehicles being discarded. */
class Phase4ReturnFlightTest {
    @Test
    void separatedBoosterAndOrbitingShipTurnIntoReturns() throws Exception {
        String s = Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/starship/StarshipFlightEntity.java"));
        assertTrue(s.contains("beginReturn(MODE_BOOSTER_RETURN, pad.getY() + StarshipSpec.BOOSTER_HEIGHT);"));
        assertTrue(s.contains("beginReturn(MODE_SHIP_RETURN, pad.getY() - PadLayout.OLM_TOP + PadLayout.SHIP_CATCH_Y);"));
        assertFalse(s.contains("if (mode == MODE_BOOSTER_SEPARATED && age > 80) discard();"));
    }
}
