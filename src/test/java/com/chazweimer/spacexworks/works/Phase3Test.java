package com.chazweimer.spacexworks.works;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class Phase3Test {
    static final Path RES = Path.of("src/main/resources");

    static JsonObject json(String rel) throws Exception {
        return JsonParser.parseString(Files.readString(RES.resolve(rel))).getAsJsonObject();
    }

    @Test
    void lockedSteelForgeNumbers() {
        assertEquals(3, WorksKind.STEEL_FORGE.width);
        assertEquals(3, WorksKind.STEEL_FORGE.depth);
        assertEquals(3, WorksKind.STEEL_FORGE.height);
        assertEquals(100, Phase3Tuning.STEEL_FORGE_RF_PER_TICK);
        assertEquals(10, Phase3Tuning.STEEL_FORGE_SECONDS);
        assertEquals(20_000, Phase3Tuning.ENERGY_CAPACITY);
    }

    @Test
    void solidBoxAcceptsCasingAndPortsButOnlyItsOwnController() {
        WorksKind k = WorksKind.STEEL_FORGE;
        for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
            boolean controllerCell = x == 1 && y == 0 && z == 0;
            assertEquals(controllerCell, WorksLayout.accepts(k, x, y, z, WorksLayout.Cell.CONTROLLER), x + "," + y + "," + z);
            if (!controllerCell) {
                assertTrue(WorksLayout.accepts(k, x, y, z, WorksLayout.Cell.CASING));
                assertTrue(WorksLayout.accepts(k, x, y, z, WorksLayout.Cell.ENERGY_PORT));
                assertTrue(WorksLayout.accepts(k, x, y, z, WorksLayout.Cell.FLUID_PORT));
                assertFalse(WorksLayout.accepts(k, x, y, z, WorksLayout.Cell.AIR));
                assertFalse(WorksLayout.accepts(k, x, y, z, WorksLayout.Cell.OTHER));
            }
        }
        assertEquals(27, WorksLayout.blocks(k));
    }

    @Test
    void steelForgeRecipeIsTwoIronAndOneCoal() {
        var recipes = WorksRecipes.forKind(WorksKind.STEEL_FORGE);
        assertEquals(1, recipes.size());
        var r = recipes.get(0);
        assertEquals("spacexworks:steel_ingot", r.output());
        assertEquals(1, r.outputCount());
        assertEquals(10, r.seconds());
        assertEquals(2, r.inputs().size());
        assertEquals("c:ingots/iron", r.inputs().get(0).id());
        assertTrue(r.inputs().get(0).tag());
        assertEquals(2, r.inputs().get(0).count());
        assertEquals("minecraft:coal", r.inputs().get(1).id());
        assertEquals(1, r.inputs().get(1).count());
    }

    @Test
    void steelIngotIsInTheCommonSteelTagAndCraftingFallbacksStay() throws Exception {
        var tag = json("data/c/tags/item/ingots/steel.json").getAsJsonArray("values");
        assertTrue(tag.toString().contains("spacexworks:steel_ingot"));
        assertTrue(Files.exists(RES.resolve("data/spacexworks/recipe/parts/steel_plate.json")));
        assertTrue(Files.exists(RES.resolve("data/spacexworks/recipe/parts/steel_rod.json")));
        assertTrue(Files.exists(RES.resolve("data/spacexworks/recipe/works/steel_forge_controller.json")));
        assertTrue(Files.exists(RES.resolve("data/spacexworks/recipe/works/steel_forge_casing.json")));
    }

    @Test
    void steelForgeAssetsExist() {
        for (String p : new String[] {
                "assets/spacexworks/blockstates/steel_forge_controller.json",
                "assets/spacexworks/blockstates/steel_forge_casing.json",
                "assets/spacexworks/models/block/steel_forge_controller.json",
                "assets/spacexworks/textures/block/steel_forge_controller.png",
                "assets/spacexworks/textures/block/steel_forge_casing.png",
                "assets/spacexworks/textures/item/steel_ingot.png",
                "data/spacexworks/loot_table/blocks/steel_forge_controller.json",
                "data/spacexworks/loot_table/blocks/steel_forge_casing.json"}) {
            assertTrue(Files.exists(RES.resolve(p)), p);
        }
    }

    @Test
    void lockedRollingMillNumbersAndRecipes() {
        assertEquals(3, WorksKind.ROLLING_MILL.width);
        assertEquals(2, WorksKind.ROLLING_MILL.depth);
        assertEquals(2, WorksKind.ROLLING_MILL.height);
        assertEquals(80, Phase3Tuning.ROLLING_MILL_RF_PER_TICK);
        assertEquals(5, Phase3Tuning.ROLLING_MILL_SECONDS);
        var recipes = WorksRecipes.forKind(WorksKind.ROLLING_MILL);
        assertEquals(3, recipes.size());
        assertEquals("spacexworks:steel_plate", recipes.get(0).output());
        assertEquals(2, recipes.get(0).outputCount());
        assertEquals("spacexworks:steel_rod", recipes.get(1).output());
        assertEquals(4, recipes.get(1).outputCount());
        assertEquals("spacexworks:copper_plate", recipes.get(2).output());
        for (var r : recipes) assertEquals(5, r.seconds());
        assertTrue(Files.exists(RES.resolve("assets/spacexworks/blockstates/rolling_mill_controller.json")));
        assertTrue(Files.exists(RES.resolve("data/spacexworks/recipe/works/rolling_mill_controller.json")));
    }

    @Test
    void lockedGeneratorNumbersAndComboCheckUsesItForVanillaPower() throws Exception {
        assertEquals(3, WorksKind.GENERATOR.width);
        assertEquals(3, WorksKind.GENERATOR.depth);
        assertEquals(3, WorksKind.GENERATOR.height);
        assertEquals(400, Phase3Tuning.GENERATOR_RF_PER_TICK);
        String combo = Files.readString(Path.of("tools/recipe_combo_check.py"));
        assertFalse(combo.contains("ASSUME_FE ="), "combo check must not assume outside FE any more");
        assertTrue(combo.contains("<= base"), "combo check treats the generator as the vanilla FE source");
        assertTrue(combo.contains("<= base"), "combo check treats the generator as the vanilla FE source");
        assertTrue(Files.exists(RES.resolve("data/spacexworks/recipe/works/ground_support_generator_controller.json")));
        assertTrue(Files.exists(RES.resolve("assets/spacexworks/blockstates/ground_support_generator_controller.json")));
    }

    @Test
    void lockedMachiningAndEngineBayNumbers() {
        assertEquals(3, WorksKind.MACHINING_CENTER.width);
        assertEquals(2, WorksKind.MACHINING_CENTER.height);
        assertEquals(150, Phase3Tuning.MACHINING_RF_PER_TICK);
        assertEquals(15, Phase3Tuning.MACHINING_SECONDS);
        assertEquals(4, WorksRecipes.forKind(WorksKind.MACHINING_CENTER).size());
        assertEquals(5, WorksKind.ENGINE_BAY.width);
        assertEquals(5, WorksKind.ENGINE_BAY.depth);
        assertEquals(4, WorksKind.ENGINE_BAY.height);
        assertEquals(300, Phase3Tuning.ENGINE_BAY_RF_PER_TICK);
        var bay = WorksRecipes.forKind(WorksKind.ENGINE_BAY);
        assertEquals(3, bay.size());
        assertEquals(60, bay.get(0).seconds());
        assertEquals(60, bay.get(1).seconds());
        assertEquals(120, bay.get(2).seconds());
        assertEquals("spacexworks:raptor_placeholder", bay.get(2).output());
        assertEquals(9, bay.get(0).inputs().size());
        assertEquals(9, WorksBlockEntity.INPUT_SLOTS);
        assertTrue(Files.exists(RES.resolve("assets/spacexworks/textures/item/raptor_placeholder.png")));
    }

    @Test
    void lockedDelugeNumbersAndSootOneStageSlower() {
        assertEquals(100_000, Phase3Tuning.DELUGE_TANK_CAPACITY);
        assertEquals(50_000, Phase3Tuning.DELUGE_WATER_PER_LAUNCH);
        assertEquals(5_000, Phase3Tuning.DELUGE_LN2_PER_LAUNCH);
        assertEquals(3, WorksKind.DELUGE_TANK.width);
        assertEquals(4, WorksKind.DELUGE_TANK.height);
        for (int stage = 0; stage <= 4; stage++) {
            assertEquals(Math.max(0, stage - 1), Phase3Tuning.delugeSootStage(stage, true));
            assertEquals(stage, Phase3Tuning.delugeSootStage(stage, false));
        }
    }

    @Test
    void lockedSizesOfTheRest() {
        assertEquals(60, Phase3Tuning.FAIRING_SECONDS);
        assertEquals(150, Phase3Tuning.FAIRING_RF_PER_TICK);
        assertEquals(30, Phase3Tuning.AVIONICS_SECONDS);
        assertEquals(80, Phase3Tuning.AVIONICS_RF_PER_TICK);
        assertEquals(512, Phase3Tuning.TELEMETRY_RANGE);
        assertEquals(60, Phase3Tuning.TELEMETRY_RF_PER_TICK);
        assertEquals(42, WorksLayout.staticFireTowerHeight());
        assertTrue(WorksLayout.missionControlSizeOk(3, 2));
        assertTrue(WorksLayout.missionControlSizeOk(7, 4));
        assertFalse(WorksLayout.missionControlSizeOk(2, 2));
        assertFalse(WorksLayout.missionControlSizeOk(7, 5));
        assertEquals(128, Phase3Tuning.MISSION_CONTROL_LINK_RANGE);
        assertEquals(20, Phase3Tuning.MISSION_CONTROL_RF_PER_TICK);
        assertEquals(50, Phase3Tuning.RECOVERY_RF_PER_TICK);
        assertEquals(30, Phase3Tuning.PRINTER_SECONDS);
        assertEquals(200, Phase3Tuning.PRINTER_RF_PER_TICK);
        assertEquals(20, Phase3Tuning.CHEM_LAB_SECONDS);
        assertEquals(120, Phase3Tuning.CHEM_LAB_RF_PER_TICK);
        assertEquals(30, Phase3Tuning.PAYLOAD_SECONDS);
        assertEquals(200, Phase3Tuning.PAYLOAD_RF_PER_TICK);
    }
}
