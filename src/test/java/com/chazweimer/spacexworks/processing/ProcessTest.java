package com.chazweimer.spacexworks.processing;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ProcessTest {
    @Test
    void refineryConvertsTwentyMbToTenMbForTwoHundredRf() {
        ProcessSpec r = ProcessSpec.REFINERY;
        assertEquals(6, r.height);
        var s = new ProcessSpec.State(r);
        s.energy = 1000;
        s.input = 100;
        for (int i = 0; i < 5; i++) assertEquals(ProcessSpec.Status.RUNNING, s.tick(true));
        assertEquals(0, s.energy);
        assertEquals(0, s.input);
        assertEquals(50, s.output);
        assertEquals(ProcessSpec.Status.NO_POWER, s.tick(true));
    }

    @Test
    void refineryStopsWithoutConsumingAnythingWhenBlocked() {
        var s = new ProcessSpec.State(ProcessSpec.REFINERY);
        s.energy = 199; s.input = 20;
        assertEquals(ProcessSpec.Status.NO_POWER, s.tick(true));
        s.energy = 200;
        assertEquals(ProcessSpec.Status.UNFORMED, s.tick(false));
        s.input = 19;
        assertEquals(ProcessSpec.Status.NO_INPUT, s.tick(true));
        s.input = 20; s.output = ProcessSpec.TANK_CAPACITY - 9;
        assertEquals(ProcessSpec.Status.OUTPUT_FULL, s.tick(true));
        assertEquals(200, s.energy);
        assertEquals(20, s.input);
        assertEquals(ProcessSpec.TANK_CAPACITY - 9, s.output);
    }

    @Test
    void refineryPortsReplaceAnyShellBlock() {
        checkPorts(ProcessSpec.REFINERY);
        assertEquals(50, ProcessSpec.REFINERY.shellBlocks());
    }

    static void checkPorts(ProcessSpec spec) {
        int shell = 0;
        for (int y = 0; y < spec.height; y++) for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
            if (spec.isInterior(x, y, z)) {
                assertTrue(spec.accepts(x, y, z, ProcessSpec.Cell.EMPTY));
                assertFalse(spec.accepts(x, y, z, ProcessSpec.Cell.CASING));
                assertFalse(spec.accepts(x, y, z, ProcessSpec.Cell.ENERGY));
                continue;
            }
            shell++;
            if (x == 1 && y == 0 && z == 0) {
                assertTrue(spec.accepts(x, y, z, ProcessSpec.Cell.CONTROLLER));
                assertFalse(spec.accepts(x, y, z, ProcessSpec.Cell.CASING));
                continue;
            }
            assertTrue(spec.accepts(x, y, z, ProcessSpec.Cell.CASING));
            assertTrue(spec.accepts(x, y, z, ProcessSpec.Cell.ENERGY));
            assertTrue(spec.accepts(x, y, z, ProcessSpec.Cell.FLUID_OUTPUT));
            assertEquals(spec.needsInput(), spec.accepts(x, y, z, ProcessSpec.Cell.FLUID_INPUT));
            assertFalse(spec.accepts(x, y, z, ProcessSpec.Cell.EMPTY));
            assertFalse(spec.accepts(x, y, z, ProcessSpec.Cell.CONTROLLER));
        }
        assertEquals(spec.shellBlocks(), shell);
    }

    @Test
    void refineryBlocksHaveAssets() throws Exception {
        for (String n : new String[] {"rp1_refinery_casing", "rp1_refinery_controller",
                "process_fluid_input", "process_fluid_output", "process_energy_port"}) assertBlock(n);
    }

    static void assertBlock(String n) throws Exception {
        Path res = Path.of("src/main/resources");
        JsonObject states = json(res.resolve("assets/spacexworks/blockstates/" + n + ".json")).getAsJsonObject("variants");
        assertTrue(states.size() > 0, n);
        for (var e : states.entrySet()) {
            String model = e.getValue().getAsJsonObject().get("model").getAsString().replace("spacexworks:", "");
            JsonObject m = json(res.resolve("assets/spacexworks/models/" + model + ".json"));
            for (var t : m.getAsJsonObject("textures").entrySet()) {
                String tex = t.getValue().getAsString().replace("spacexworks:", "");
                assertTrue(Files.exists(res.resolve("assets/spacexworks/textures/" + tex + ".png")), tex);
            }
        }
        assertTrue(Files.exists(res.resolve("assets/spacexworks/models/item/" + n + ".json")), n);
        assertTrue(Files.exists(res.resolve("data/spacexworks/loot_table/blocks/" + n + ".json")), n);
        assertTrue(json(res.resolve("assets/spacexworks/lang/en_us.json")).has("block.spacexworks." + n), n);
    }

    @Test
    void guiRowsDoNotOverlap() {
        assertTrue(ProcessLayout.TITLE_Y + 9 <= ProcessLayout.textY(0));
        for (int row = 0; row < 4; row++) {
            assertTrue(ProcessLayout.textY(row) + 9 <= ProcessLayout.barY(row));
            int end = ProcessLayout.barY(row) + ProcessLayout.BAR_HEIGHT;
            if (row < 3) assertTrue(end <= ProcessLayout.textY(row + 1));
            else assertTrue(end <= ProcessLayout.STATUS_Y);
        }
        assertTrue(ProcessLayout.STATUS_Y + 9 <= ProcessLayout.HEIGHT);
        assertTrue(ProcessLayout.HEIGHT <= 240);
    }

    @Test
    void airSeparationMakesTenMbLoxFromAirForFourHundredRf() throws Exception {
        ProcessSpec a = ProcessSpec.AIR_SEPARATION;
        assertEquals(5, a.height);
        assertEquals(42, a.shellBlocks());
        var s = new ProcessSpec.State(a);
        s.energy = 1200;
        for (int i = 0; i < 3; i++) assertEquals(ProcessSpec.Status.RUNNING, s.tick(true));
        assertEquals(0, s.energy);
        assertEquals(0, s.input);
        assertEquals(30, s.output);
        assertEquals(ProcessSpec.Status.NO_POWER, s.tick(true));
        s.energy = 400;
        s.output = ProcessSpec.TANK_CAPACITY;
        assertEquals(ProcessSpec.Status.OUTPUT_FULL, s.tick(true));
        assertEquals(400, s.energy);
        checkPorts(a);
        assertBlock("air_separation_unit_casing");
        assertBlock("air_separation_unit_controller");
        String src = Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/processing/ProcessControllerBlockEntity.java"));
        assertTrue(src.contains("PropellantId.DENSIFIED_LOX_EARLY"));
        assertTrue(src.contains("airByproductHook.accept"));
    }

    static JsonObject json(Path p) throws Exception {
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }
}
