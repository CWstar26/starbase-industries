package com.chazweimer.spacexworks.starship;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The fabricator stands on the west side of the pad, never on the south side where the flame trench runs out. */
class Phase4FabricatorSideTest {
    static final Path SRC = Path.of("src/main/java/com/chazweimer/spacexworks");

    @Test
    void originIsToTheFabricatorsLeftSoItStandsOnTheWestSide() throws Exception {
        String be = Files.readString(SRC.resolve("starship/PadFabricatorBlockEntity.java"));
        assertTrue(be.contains("return worldPosition.relative(facing().getClockWise(), ORIGIN_DISTANCE);"));
        assertFalse(be.contains("return worldPosition.relative(facing(), ORIGIN_DISTANCE);"));
    }

    @Test
    void westSideIsClearOfTheTrenchTowerAndFuelingPorts() {
        // fabricator sits at layout (-14, 0, 0)
        int fx = -(PadLayout.PAD_HALF + 1);
        for (PadLayout.Voxel v : PadLayout.voxels(PadLayout.Segment.TRENCH_PIT)) {
            assertFalse(v.x() == fx && v.z() == 0, "trench reaches the fabricator");
        }
        for (PadLayout.Voxel v : PadLayout.voxels(PadLayout.Segment.TOWER_MODULE_1)) {
            assertFalse(v.x() == fx && v.z() == 0, "tower reaches the fabricator");
        }
        // flame trench is on the south side only
        assertTrue(PadLayout.FLAME_TRENCH_START_Z > PadLayout.PAD_HALF);
    }

    @Test
    void tooltipSaysWhereTheFabricatorGoes() throws Exception {
        String lang = Files.readString(Path.of("src/main/resources/assets/spacexworks/lang/en_us.json"));
        assertTrue(lang.contains("\"tooltip.spacexworks.pad_fabricator\""));
        assertTrue(lang.contains("west side of the pad"));
        assertTrue(Files.readString(SRC.resolve("registry/ModStarship.java")).contains("PadFabricatorItem"));
    }
}
