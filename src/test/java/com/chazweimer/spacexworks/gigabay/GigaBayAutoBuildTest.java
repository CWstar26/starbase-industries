package com.chazweimer.spacexworks.gigabay;

import com.chazweimer.spacexworks.gigabay.GigaBayAutoBuild.Part;
import com.chazweimer.spacexworks.gigabay.GigaBayAutoBuild.Step;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** vis-5 survival Giga Bay auto-build: counting, the missing list, the creative bypass, nothing taken when short. */
class GigaBayAutoBuildTest {
    private static final List<Step> ALL = GigaBayAutoBuild.steps();
    /** 12 edges of a 9x9x18 box: 4 x 18 vertical + 8 x 7 horizontal (corners counted on the verticals). */
    private static final int FRAMES = 4 * 18 + 8 * 7;
    private static final int SHELL = 9 * 9 * 18 - 7 * 7 * 16;

    private static Map<Part, Integer> map(Object... kv) {
        Map<Part, Integer> m = new EnumMap<>(Part.class);
        for (int i = 0; i < kv.length; i += 2) m.put((Part) kv[i], (Integer) kv[i + 1]);
        return m;
    }

    private static final Map<Part, Integer> FULL = GigaBayAutoBuild.required(ALL);

    @Test
    void fullBuildCountsEveryShellBlockButTheController() {
        assertEquals(SHELL - 1, ALL.size());
        assertEquals(FRAMES, FULL.get(Part.FRAME));
        assertEquals(1, FULL.get(Part.ENERGY_PORT));
        assertEquals(1, FULL.get(Part.ITEM_PORT));
        assertEquals(1, FULL.get(Part.FLUID_PORT));
        assertEquals(SHELL - 1 - FRAMES - 3, FULL.get(Part.CASING));
        assertEquals(7 * 7 * 16, GigaBayAutoBuild.inside().size());
        for (Step s : ALL) {
            assertFalse(GigaBayAutoBuild.isController(s.x(), s.y(), s.z()), "the placed controller is not charged");
        }
        // bottom layer first, one block per tick
        for (int i = 1; i < ALL.size(); i++) assertTrue(ALL.get(i).y() >= ALL.get(i - 1).y());
    }

    @Test
    void layoutIsTheLockedOneAroundTheController() {
        assertEquals(4, GigaBayAutoBuild.CONTROLLER_X, "middle of the 9-wide front wall");
        assertEquals(1, GigaBayAutoBuild.PORT_Y, "one block up");
        assertTrue(GigaBayAutoBuild.ENERGY_PORT_X < GigaBayAutoBuild.CONTROLLER_X && GigaBayAutoBuild.ITEM_PORT_X < GigaBayAutoBuild.CONTROLLER_X);
        assertTrue(GigaBayAutoBuild.FLUID_PORT_X > GigaBayAutoBuild.CONTROLLER_X);
        assertEquals(GigaBayMath.Zone.WALL, GigaBayMath.classify(GigaBayAutoBuild.CONTROLLER_X, 1, 0));
        for (Step s : ALL) {
            GigaBayMath.Zone z = GigaBayMath.classify(s.x(), s.y(), s.z());
            switch (s.part()) {
                case FRAME -> assertEquals(GigaBayMath.Zone.EDGE, z);
                case CASING -> assertTrue(z == GigaBayMath.Zone.WALL || z == GigaBayMath.Zone.FLOOR_ROOF);
                default -> { assertEquals(GigaBayMath.Zone.WALL, z); assertEquals(0, s.z(), "ports on the front wall"); }
            }
        }
        // Left/right as seen from the front: bay x runs along inward.getClockWise(), the same axis buildall uses.
        String builder = read("src/main/java/com/chazweimer/spacexworks/gigabay/GigaBayBuilder.java");
        assertTrue(builder.contains("return inward(facing).getClockWise();"));
        assertTrue(read("src/main/java/com/chazweimer/spacexworks/dev/BuildAllLayout.java").contains("GigaBayAutoBuild.steps()"), "buildall shares the layout");
    }

    @Test
    void missingListNamesEachShortPartAndHowMany() {
        Map<Part, Integer> have = map(Part.FRAME, FRAMES - 12, Part.CASING, FULL.get(Part.CASING), Part.ENERGY_PORT, 1, Part.ITEM_PORT, 0);
        Map<Part, Integer> miss = GigaBayAutoBuild.missing(FULL, have);
        assertEquals(List.of(Part.FRAME, Part.ITEM_PORT, Part.FLUID_PORT), List.copyOf(miss.keySet()));
        assertEquals(12, miss.get(Part.FRAME));
        assertEquals(1, miss.get(Part.ITEM_PORT));
        assertEquals(1, miss.get(Part.FLUID_PORT));
        Map<Part, String> names = map2();
        assertEquals("12 Giga Bay Frame, 1 Giga Bay Item Port, 1 Giga Bay Fluid Port", GigaBayAutoBuild.describe(miss, names));
        assertTrue(GigaBayAutoBuild.missing(FULL, map(Part.FRAME, 999, Part.CASING, 9999, Part.ENERGY_PORT, 5, Part.ITEM_PORT, 5, Part.FLUID_PORT, 5)).isEmpty(), "extra is fine");
    }

    private static Map<Part, String> map2() {
        Map<Part, String> n = new EnumMap<>(Part.class);
        n.put(Part.FRAME, "Giga Bay Frame"); n.put(Part.CASING, "Giga Bay Casing");
        n.put(Part.ENERGY_PORT, "Giga Bay Energy Port"); n.put(Part.ITEM_PORT, "Giga Bay Item Port"); n.put(Part.FLUID_PORT, "Giga Bay Fluid Port");
        return n;
    }

    @Test
    void shortInventoryTakesNothingAndPlacesNothing() {
        Map<Part, Integer> oneShort = new EnumMap<>(FULL);
        oneShort.put(Part.CASING, FULL.get(Part.CASING) - 1);
        GigaBayAutoBuild.Plan plan = GigaBayAutoBuild.plan(FULL, oneShort, false);
        assertFalse(plan.start());
        assertTrue(plan.take().isEmpty(), "nothing taken when anything is short");
        assertEquals(Map.of(Part.CASING, 1), plan.missing());
        assertFalse(GigaBayAutoBuild.plan(FULL, Map.of(), false).start());
        assertTrue(GigaBayAutoBuild.plan(FULL, Map.of(), false).take().isEmpty());
    }

    @Test
    void enoughBlocksTakesExactlyWhatIsPlaced() {
        Map<Part, Integer> plenty = map(Part.FRAME, 500, Part.CASING, 2000, Part.ENERGY_PORT, 3, Part.ITEM_PORT, 3, Part.FLUID_PORT, 3);
        GigaBayAutoBuild.Plan plan = GigaBayAutoBuild.plan(FULL, plenty, false);
        assertTrue(plan.start());
        assertEquals(FULL, plan.take());
        // Blocks already standing are skipped and not charged: only the remaining steps count.
        List<Step> rest = ALL.stream().filter(s -> s.y() > 0).toList();
        Map<Part, Integer> partial = GigaBayAutoBuild.required(rest);
        assertTrue(partial.get(Part.CASING) < FULL.get(Part.CASING));
        assertEquals(partial, GigaBayAutoBuild.plan(partial, plenty, false).take());
    }

    @Test
    void creativeIsFreeAndNeverShort() {
        GigaBayAutoBuild.Plan plan = GigaBayAutoBuild.plan(FULL, Map.of(), true);
        assertTrue(plan.start());
        assertTrue(plan.take().isEmpty());
        assertTrue(plan.missing().isEmpty());
        String builder = read("src/main/java/com/chazweimer/spacexworks/gigabay/GigaBayBuilder.java");
        assertTrue(builder.contains("player.getAbilities().instabuild"), "creative = instabuild");
        assertTrue(builder.indexOf("take(player, plan.take())") > builder.indexOf("if (!plan.start())"), "taken only after the full check");
    }

    @Test
    void interruptedBuildsNeitherDuplicateNorLose() {
        String be = read("src/main/java/com/chazweimer/spacexworks/gigabay/GigaBayControllerBlockEntity.java");
        assertTrue(be.contains("tag.put(\"AutoBuild\", b)") && be.contains("tag.contains(\"AutoBuild\")"), "queue survives a chunk unload");
        assertTrue(be.contains("if (!level.isLoaded(p)) return;"), "waits for unloaded target chunks");
        assertTrue(be.contains("buildQueue.remove(0)"));
        assertTrue(read("src/main/java/com/chazweimer/spacexworks/gigabay/GigaBayControllerBlock.java").contains("bay.refundBuild()"), "broken controller refunds unplaced blocks");
        assertTrue(be.contains("GigaBayBuilder.action(level, p, st); // re-checked") && be.contains("} else if (buildPaid) {"), "an occupied spot refunds instead of placing twice");
    }

    // vis-5 ground rule: Found(air, replaceable, correct, blockEntity, fluid, unbreakable, ore, terrain)
    private static final GigaBayAutoBuild.Found GRASS = new GigaBayAutoBuild.Found(false, false, false, false, false, false, false, true);
    private static GigaBayAutoBuild.Action at(int y, GigaBayAutoBuild.Found f) { return GigaBayAutoBuild.action(y, f); }

    @Test
    void groundIsDugOnlyInTheBottomLayer() {
        assertEquals(0, GigaBayAutoBuild.DIG_LAYER, "one below the controller (controller at bay y 1)");
        assertEquals(GigaBayAutoBuild.PORT_Y - 1, GigaBayAutoBuild.DIG_LAYER);
        assertEquals(GigaBayAutoBuild.Action.DIG_AND_PLACE, at(0, GRASS));
        for (int y = 1; y < GigaBayAutoBuild.HEIGHT; y++) {
            assertEquals(GigaBayAutoBuild.Action.BLOCKED, at(y, GRASS), "terrain above the bottom layer is in the way (y " + y + ")");
        }
        // The old way: a frame already under the controller is correct, so nothing is dug or charged there.
        assertEquals(GigaBayAutoBuild.Action.SKIP, at(0, new GigaBayAutoBuild.Found(false, false, true, false, false, false, false, false)));
        // Air and replaceable plants are placed over, in any layer.
        assertEquals(GigaBayAutoBuild.Action.PLACE, at(0, new GigaBayAutoBuild.Found(true, true, false, false, false, false, false, false)));
        assertEquals(GigaBayAutoBuild.Action.PLACE, at(5, new GigaBayAutoBuild.Found(false, true, false, false, false, false, false, false)));
    }

    @Test
    void bottomLayerRefusesBlockEntitiesOresUnbreakablesFluidsAndNonTerrain() {
        // blockEntity, fluid, unbreakable, ore: each refused even when the block also carries a terrain tag
        assertEquals(GigaBayAutoBuild.Action.BLOCKED, at(0, new GigaBayAutoBuild.Found(false, false, false, true, false, false, false, true)));
        assertEquals(GigaBayAutoBuild.Action.BLOCKED, at(0, new GigaBayAutoBuild.Found(false, false, false, false, true, false, false, true)));
        assertEquals(GigaBayAutoBuild.Action.BLOCKED, at(0, new GigaBayAutoBuild.Found(false, false, false, false, false, true, false, true)), "bedrock");
        assertEquals(GigaBayAutoBuild.Action.BLOCKED, at(0, new GigaBayAutoBuild.Found(false, false, false, false, false, false, true, true)), "ores");
        assertEquals(GigaBayAutoBuild.Action.BLOCKED, at(0, new GigaBayAutoBuild.Found(false, false, false, false, false, false, false, false)), "not ordinary terrain");
        // Water is replaceable but a fluid: refused, never silently deleted.
        assertEquals(GigaBayAutoBuild.Action.BLOCKED, at(0, new GigaBayAutoBuild.Found(false, true, false, false, true, false, false, false)));
        assertEquals(GigaBayAutoBuild.Action.BLOCKED, at(7, new GigaBayAutoBuild.Found(false, true, false, false, true, false, false, false)));
    }

    @Test
    void diggingUsesVanillaTerrainTagsAndDropsOnlyInSurvival() {
        String b = read("src/main/java/com/chazweimer/spacexworks/gigabay/GigaBayBuilder.java");
        for (String tag : new String[] {"BlockTags.DIRT", "BlockTags.BASE_STONE_OVERWORLD", "BlockTags.SAND", "BlockTags.MINEABLE_WITH_SHOVEL", "Tags.Blocks.ORES"}) {
            assertTrue(b.contains(tag), tag);
        }
        assertTrue(b.contains("getDestroySpeed(level, p) < 0"), "unbreakable");
        assertTrue(b.contains("if (drops) {") && b.contains("Block.getDrops(s, level, p, null)"), "dropped as if mined");
        assertTrue(b.contains("!player.getAbilities().instabuild, player.getUUID()"), "creative digs without drops");
        String be = read("src/main/java/com/chazweimer/spacexworks/gigabay/GigaBayControllerBlockEntity.java");
        assertTrue(be.contains("GigaBayBuilder.dig(server, p, worldPosition.relative(buildFacing), buildDrops)"));
        assertTrue(be.contains("b.putBoolean(\"Drops\", buildDrops)"), "survives unloads");
    }

    private static String read(String p) {
        try { return Files.readString(Path.of(p)); } catch (Exception e) { throw new RuntimeException(e); }
    }
}
