package com.chazweimer.spacexworks.starship;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class PadClearRulesTest {
    @Test
    void clearsAnyBreakableBlockAndFluidButNotStorageOrUnbreakableBlocks() {
        assertTrue(PadClearRules.canClear(false, 2.0F, false));   // logs, ice, player blocks
        assertTrue(PadClearRules.canClear(false, 0.0F, false));   // flowers, replaceables
        assertTrue(PadClearRules.canClear(false, 50.0F, false));  // obsidian is still breakable
        assertTrue(PadClearRules.canClear(false, 100.0F, true));  // water and lava
        assertTrue(PadClearRules.canClear(false, -1.0F, true));   // fluids never stop later segments
        assertFalse(PadClearRules.canClear(true, 2.5F, false));   // chests and machines
        assertFalse(PadClearRules.canClear(true, 100.0F, true));
        assertFalse(PadClearRules.canClear(false, -1.0F, false)); // bedrock and barrier
    }

    @Test
    void reportsCountAndOnlyTheFirstFiveBlockers() {
        assertNull(PadClearRules.message("trench_pit", 0, List.of(), null));
        List<String> listed = new java.util.ArrayList<>();
        for (int i = 1; i <= 7; i++) listed.add(PadClearRules.blocker("Chest" + i, i, 60, -i));
        String m = PadClearRules.message("trench_pit", 7, listed, null);
        assertTrue(m.startsWith("7 blocks in the way of trench_pit: Chest1 at (1, 60, -1)"));
        for (int i = 1; i <= 5; i++) assertTrue(m.contains("Chest" + i));
        assertFalse(m.contains("Chest6"));
        assertTrue(m.contains("and 2 more"));
        String one = PadClearRules.message("olm_mount", 1, List.of(listed.get(0)), null);
        assertTrue(one.startsWith("1 block in the way of olm_mount"));
        assertFalse(one.contains("more"));
    }

    @Test
    void bedrockStillSaysBuildHigher() {
        String m = PadClearRules.message("trench_pit", 1,
                List.of(PadClearRules.blocker("Bedrock", 0, -60, 0)), "0, -60, 0");
        assertTrue(m.contains("would hit bedrock or another unbreakable block at 0, -60, 0. Build the fabricator higher."));
        assertTrue(m.contains("Bedrock at (0, -60, 0)"));
    }

    @Test
    void highlightOutlinesBlocksForTenSeconds() {
        assertEquals(20, PadClearRules.outline(true).size());
        assertEquals(8, PadClearRules.outline(false).size());
        assertEquals(200, PadBlockerHighlight.DURATION_TICKS);
        assertTrue(PadBlockerHighlight.MAX_BLOCKS > 0);
    }

    @Test
    void fabricatorValidationAndPlacementShareTheRules() throws Exception {
        String be = Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/starship/PadFabricatorBlockEntity.java"));
        assertTrue(be.contains("PadClearRules.canClear("));
        assertFalse(be.contains("BlockTags.BASE_STONE_OVERWORLD"));
        assertTrue(be.contains("PadBlockerHighlight.show("));
        assertTrue(be.contains("Build the fabricator higher."));
    }

    @Test
    void openSpaceInsideMountAndAboveTrenchIsIncluded() {
        java.util.Set<List<Integer>> mount = new java.util.HashSet<>();
        for (int[] a : PadLayout.aboveGradeAir(PadLayout.Segment.OLM_MOUNT)) mount.add(List.of(a[0], a[1], a[2]));
        assertTrue(mount.contains(List.of(0, 0, 0)));
        assertTrue(mount.contains(List.of(0, PadLayout.OLM_TOP - 1, 0)));
        assertTrue(mount.contains(List.of(10, 0, 0)));
        for (PadLayout.Voxel v : PadLayout.voxels(PadLayout.Segment.OLM_MOUNT)) {
            assertFalse(mount.contains(List.of(v.x(), v.y(), v.z())));
        }
        var trench = PadLayout.aboveGradeAir(PadLayout.Segment.TRENCH_PIT);
        assertFalse(trench.isEmpty());
        for (int[] a : trench) {
            assertTrue(a[1] >= 0 && a[1] < PadLayout.OLM_TOP);
            assertTrue(a[2] >= PadLayout.FLAME_TRENCH_START_Z && a[2] <= PadLayout.FLAME_TRENCH_END_Z);
        }
        assertTrue(PadLayout.aboveGradeAir(PadLayout.Segment.TOWER_MODULE_1).isEmpty());
    }
}
