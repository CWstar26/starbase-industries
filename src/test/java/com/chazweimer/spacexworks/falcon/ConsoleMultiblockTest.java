package com.chazweimer.spacexworks.falcon;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** 2x2 launch console: Chaz's model boxes, per-cell shapes and rotation, placement/break rules, strongback link. */
class ConsoleMultiblockTest {
    private static final String RES = "src/main/resources/";

    private static String read(String path) throws Exception {
        return Files.readString(Path.of(path));
    }

    private static String src(String path) throws Exception {
        return read("src/main/java/com/chazweimer/spacexworks/" + path);
    }

    private static double volume(List<double[]> boxes) {
        double v = 0;
        for (double[] b : boxes) v += (b[3] - b[0]) * (b[4] - b[1]) * (b[5] - b[2]);
        return v;
    }

    @Test
    void boxesAreChazsModelElementsAndTheModelIsUnchanged() throws Exception {
        String model = read(RES + "assets/spacexworks/models/block/launch_console_2x2.json").replaceAll("\\s+", "");
        assertTrue(model.contains("\"0\":\"spacexworks:block/launch_console_model\""));
        assertTrue(Files.exists(Path.of(RES + "assets/spacexworks/textures/block/launch_console_model.png")));
        Matcher m = Pattern.compile("\"from\":\\[([^\\]]*)\\],\"to\":\\[([^\\]]*)\\]").matcher(model);
        List<double[]> elements = new ArrayList<>();
        while (m.find()) {
            String[] a = (m.group(1) + "," + m.group(2)).split(",");
            double[] b = new double[6];
            for (int i = 0; i < 6; i++) b[i] = Double.parseDouble(a[i]);
            elements.add(b);
        }
        assertEquals(35, elements.size());
        assertEquals(35, ConsoleMultiblock.MODEL_BOXES.length);
        for (int i = 0; i < 35; i++) {
            assertArrayEquals(elements.get(i), ConsoleMultiblock.MODEL_BOXES[i], 1e-9, "element " + i);
            double[] b = elements.get(i);
            for (int k = 0; k < 6; k++) assertTrue(b[k] >= -16 && b[k] <= 32, "loadable element range");
        }
        assertFalse(model.contains("\"rotation\":{\"angle\":"), "no rotated elements: the boxes are the exact shapes");
    }

    @Test
    void cellsSplitTheModelWithoutLosingAnything() {
        double total = volume(List.of(ConsoleMultiblock.MODEL_BOXES));
        double split = 0;
        for (int[] c : ConsoleMultiblock.CELLS) {
            List<double[]> boxes = ConsoleMultiblock.cellBoxes(c[0], c[1]);
            assertFalse(boxes.isEmpty(), "cell " + c[0] + "," + c[1] + " has geometry");
            for (double[] b : boxes) {
                assertTrue(b[0] >= 0 && b[3] <= 16 && b[1] >= 0 && b[4] <= 16, "x/y inside the cell");
                assertTrue(b[2] >= 2 && b[5] <= 26, "z is the model's 2..26");
            }
            split += volume(boxes);
        }
        assertEquals(total, split, 1e-6);
        assertTrue(ConsoleMultiblock.isMain(0, 0) && !ConsoleMultiblock.isMain(1, 0));
        assertTrue(ConsoleMultiblock.isBottom(0) && !ConsoleMultiblock.isBottom(1));
    }

    private static double[] bounds(List<double[]> boxes) {
        double[] r = {1e9, 1e9, 1e9, -1e9, -1e9, -1e9};
        for (double[] b : boxes) {
            for (int i = 0; i < 3; i++) {
                r[i] = Math.min(r[i], b[i]);
                r[i + 3] = Math.max(r[i + 3], b[i + 3]);
            }
        }
        return r;
    }

    @Test
    void deskOverhangsTenPixelsOutOfTheFrontForEveryFacing() {
        // turns: south 0, west 1, north 2, east 3 (Direction.get2DDataValue order); the front faces the facing direction.
        for (int[] c : new int[][] {{0, 0}, {1, 0}}) {
            double[] s = bounds(ConsoleMultiblock.shape(c[0], c[1], 0));
            assertEquals(26, s[5], 1e-9, "south: desk to z 26");
            assertEquals(2, s[2], 1e-9, "back 2 px in from the north face");
            double[] w = bounds(ConsoleMultiblock.shape(c[0], c[1], 1));
            assertEquals(-10, w[0], 1e-9, "west: desk out to x -10");
            double[] n = bounds(ConsoleMultiblock.shape(c[0], c[1], 2));
            assertEquals(-10, n[2], 1e-9, "north: desk out to z -10");
            double[] e = bounds(ConsoleMultiblock.shape(c[0], c[1], 3));
            assertEquals(26, e[3], 1e-9, "east: desk out to x 26");
        }
        assertEquals(10, ConsoleMultiblock.FRONT_OVERHANG_PX);
        double[] top = bounds(ConsoleMultiblock.shape(0, 1, 0));
        assertTrue(top[5] <= 16, "the upper cells (screen) stay inside their cells");
    }

    @Test
    void rotationIsAQuarterTurnAboutTheCellCentre() {
        double[] b = {1, 2, 3, 5, 6, 9};
        assertArrayEquals(b, ConsoleMultiblock.rotate(b, 4), 1e-9);
        assertArrayEquals(new double[] {7, 2, 1, 13, 6, 5}, ConsoleMultiblock.rotate(b, 1), 1e-9, "(x,z) -> (16-z, x)");
        assertArrayEquals(ConsoleMultiblock.rotate(ConsoleMultiblock.rotate(b, 1), 1), ConsoleMultiblock.rotate(b, 2), 1e-9);
        double[] full = {0, 0, 0, 16, 16, 16};
        for (int t = 0; t < 4; t++) assertArrayEquals(full, ConsoleMultiblock.rotate(full, t), 1e-9);
        for (int[] c : ConsoleMultiblock.CELLS) {
            for (int t = 0; t < 4; t++) {
                assertEquals(volume(ConsoleMultiblock.cellBoxes(c[0], c[1])), volume(ConsoleMultiblock.shape(c[0], c[1], t)), 1e-6);
            }
        }
    }

    @Test
    void placementNeedsAllFourCellsAndBreakingDropsOneItem() throws Exception {
        assertNull(ConsoleMultiblock.refusal(true, true, true, true));
        assertEquals("message.spacexworks.console.no_room", ConsoleMultiblock.refusal(false, true, true, true));
        assertEquals("message.spacexworks.console.no_room", ConsoleMultiblock.refusal(true, true, false, true));
        assertEquals("message.spacexworks.console.no_room_height", ConsoleMultiblock.refusal(true, true, true, false));
        String lang = read(RES + "assets/spacexworks/lang/en_us.json");
        assertTrue(lang.contains("\"message.spacexworks.console.no_room\"") && lang.contains("\"message.spacexworks.console.no_room_height\""));
        assertTrue(ConsoleMultiblock.breakingDropsViaMain(1, 0, false), "survival part break drops via the main cell");
        assertFalse(ConsoleMultiblock.breakingDropsViaMain(1, 1, true), "creative: nothing drops");
        assertFalse(ConsoleMultiblock.breakingDropsViaMain(0, 0, false), "main drops its own loot");

        String block = src("falcon/LaunchConsoleBlock.java");
        assertTrue(block.contains("return null;\n        }\n        return defaultBlockState().setValue(FACING, facing)"), "refuses without room");
        assertTrue(block.contains("displayClientMessage(Component.translatable(refusal), true)"));
        assertTrue(block.contains("placeParts(level, pos, state);"), "placing puts all four");
        assertTrue(block.contains(".pushReaction(PushReaction.BLOCK)"), "parts are not pushable");
        assertTrue(block.contains("level.destroyBlock(main, true);"), "a part breaks the main cell with drops");
        assertTrue(block.contains("Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS"), "parts go silently");
        assertTrue(block.contains("? RenderShape.MODEL : RenderShape.INVISIBLE"));
        assertTrue(block.contains("state.getValue(PART) == ConsolePart.MAIN ? new LaunchConsoleBlockEntity(pos, state) : null"));
        assertTrue(block.contains("return facing.getCounterClockWise();"), "model +x = the viewer's right");
        String loot = read(RES + "data/spacexworks/loot_table/blocks/launch_console.json").replaceAll("\\s+", "");
        assertTrue(loot.contains("\"properties\":{\"part\":\"main\"}"), "only the main cell drops the item");
        assertEquals(1, loot.split("\"name\":\"spacexworks:launch_console\"").length - 1, "one item entry");
    }

    @Test
    void blockstateRotatesTheModelFromTheMainCellOnly() throws Exception {
        String bs = read(RES + "assets/spacexworks/blockstates/launch_console.json").replaceAll("\\s+", "");
        assertTrue(bs.contains("\"facing=south,part=main\":{\"model\":\"spacexworks:block/launch_console_2x2\"}"), "unrotated model faces south");
        assertTrue(bs.contains("\"facing=west,part=main\":{\"model\":\"spacexworks:block/launch_console_2x2\",\"y\":90}"));
        assertTrue(bs.contains("\"facing=north,part=main\":{\"model\":\"spacexworks:block/launch_console_2x2\",\"y\":180}"));
        assertTrue(bs.contains("\"facing=east,part=main\":{\"model\":\"spacexworks:block/launch_console_2x2\",\"y\":270}"));
        assertEquals(12, bs.split("launch_console_part").length - 1, "3 invisible parts x 4 facings");
        String part = read(RES + "assets/spacexworks/models/block/launch_console_part.json");
        assertFalse(part.contains("elements"), "parts have no geometry");
        assertTrue(read(RES + "assets/spacexworks/models/item/launch_console.json").contains("spacexworks:block/launch_console_2x2"));
    }

    @Test
    void adjacencyNoLongerLinksButRedstoneStillUsesEitherBottomCell() throws Exception {
        String be = src("falcon/LaunchConsoleBlockEntity.java");
        assertTrue(be.contains("LaunchConsoleBlock.cellPos(worldPosition, state.getValue(LaunchConsoleBlock.FACING), ConsolePart.RIGHT)"));
        assertFalse(be.contains("instanceof StrongbackBlockEntity strongback && StrongbackBlock.base(level, n).equals(n)"), "no touch link");
        assertFalse(be.contains("Direction.Plane.HORIZONTAL"), "console never scans its neighbours for a strongback");
        assertTrue(be.contains("BlockPos base = linkedBase();"), "strongback() is the wrench link");
        assertTrue(be.contains("boolean powered = redstonePowered();"), "redstone into either bottom cell");
        assertFalse(be.contains("level.hasNeighborSignal(worldPosition)"));
        String sb = src("falcon/StrongbackBlockEntity.java");
        assertFalse(sb.contains("bottomConsoleAt"), "strongback no longer finds touching consoles");
        assertTrue(sb.contains("return ConsoleIndex.linkedTo(server, StrongbackBlock.base(level, worldPosition));"));
        assertFalse(src("falcon/LaunchConsoleBlock.java").contains("bottomConsoleAt"));
        String dev = src("dev/DevTestCommands.java");
        assertEquals(3, dev.split("LaunchConsoleBlock.consoleAt\\(source.getLevel\\(\\), pos\\)").length - 1, "staticfire, launch, timeline resolve any cell");
        assertFalse(dev.contains("source.getLevel().getBlockEntity(pos) instanceof com.chazweimer.spacexworks.falcon.LaunchConsoleBlockEntity"));
    }

    @Test
    void oldSingleBlockConsolesLoadAsTheMainCell() throws Exception {
        String block = src("falcon/LaunchConsoleBlock.java");
        assertTrue(block.contains("setValue(FACING, Direction.NORTH).setValue(PART, ConsolePart.MAIN)"), "old states (no part) load as MAIN");
        assertTrue(src("falcon/LaunchConsoleBlockEntity.java").contains("LaunchConsoleBlock.formPartsIfMissing(level, pos, state);"));
        assertTrue(src("registry/ModFalcon.java").contains("ITEMS.register(\"launch_console\""), "same item id");
    }
}
