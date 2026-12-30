package com.chazweimer.spacexworks.oil;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class VanillaFixTest {
    @Test
    void depositsAreAboutOnePerEightChunksBelowZeroAndSizedAsProposed() {
        long seed = 123456789L;
        int deposits = 0, chunks = 0;
        Set<Integer> sizes = new HashSet<>();
        for (int cx = -60; cx < 60; cx++) for (int cz = -60; cz < 60; cz++) {
            chunks++;
            var d = OilDepositMath.depositInChunk(seed, cx, cz);
            if (d == null) continue;
            deposits++;
            assertTrue(d.y() < 0, "deposit must be below Y 0");
            assertTrue(d.y() >= VanillaFixTuning.DEPOSIT_MIN_Y && d.y() <= VanillaFixTuning.DEPOSIT_MAX_Y);
            assertTrue(d.capacity() >= VanillaFixTuning.DEPOSIT_MIN_MB && d.capacity() <= VanillaFixTuning.DEPOSIT_MAX_MB);
            assertEquals(cx, d.x() >> 4);
            assertEquals(cz, d.z() >> 4);
            sizes.add(d.capacity());
            assertEquals(d, OilDepositMath.depositInChunk(seed, cx, cz), "deterministic");
        }
        double per = (double) chunks / deposits;
        assertTrue(per > 7.0 && per < 9.0, "chunks per deposit: " + per);
        assertTrue(sizes.size() > 50, "deposit sizes vary");
        for (int rx = -10; rx < 10; rx++) for (int rz = -10; rz < 10; rz++) {
            int n = 0;
            for (int dx = 0; dx < 4; dx++) for (int dz = 0; dz < 2; dz++)
                if (OilDepositMath.depositInChunk(seed, rx * 4 + dx, rz * 2 + dz) != null) n++;
            assertEquals(1, n);
        }
    }

    @Test
    void pumpJackPumpsTwentyMbPerTickAndStopsWhenDryOrUnpowered() {
        var s = new PumpJackSpec.State();
        assertEquals(PumpJackSpec.Status.UNFORMED, s.tick(false, 1000));
        assertEquals(PumpJackSpec.Status.NO_DEPOSIT, s.tick(true, -1));
        s.energy = 99;
        assertEquals(PumpJackSpec.Status.NO_POWER, s.tick(true, 1000));
        s.energy = 1000;
        for (int i = 0; i < 10; i++) assertEquals(PumpJackSpec.Status.RUNNING, s.tick(true, 1000));
        assertEquals(0, s.energy);
        assertEquals(200, s.output);
        assertEquals(PumpJackSpec.Status.DEPOSIT_EMPTY, s.tick(true, 0));
        s.energy = 1000;
        s.output = VanillaFixTuning.PUMP_JACK_TANK_CAPACITY - 5;
        assertEquals(PumpJackSpec.Status.RUNNING, s.tick(true, 5));
        assertEquals(5, s.lastPumped);
        assertEquals(VanillaFixTuning.PUMP_JACK_TANK_CAPACITY, s.output);
        assertEquals(PumpJackSpec.Status.OUTPUT_FULL, s.tick(true, 1000));
    }

    /** The chiller's state uses Minecraft fluid ids, so check its grade chain and ratios from the source. */
    @Test
    void chillerGradeChainAndRatiosAreAsProposed() throws Exception {
        String src = Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/oil/ChillerSpec.java"));
        assertTrue(src.contains("case DENSIFIED_RP1_EARLY -> PropellantId.DENSIFIED_RP1_MID;"));
        assertTrue(src.contains("case DENSIFIED_RP1_MID -> PropellantId.DENSIFIED_RP1_LATE;"));
        assertTrue(src.contains("case DENSIFIED_LOX_EARLY -> PropellantId.DENSIFIED_LOX_MID;"));
        assertTrue(src.contains("case DENSIFIED_LOX_MID -> PropellantId.DENSIFIED_LOX_LATE;"));
        assertEquals(100, VanillaFixTuning.CHILLER_RF_PER_TICK);
        assertEquals(1, VanillaFixTuning.CHILLER_LN2_PER_BATCH);
        assertEquals(10, VanillaFixTuning.CHILLER_PROPELLANT_PER_BATCH);
        assertEquals(400, VanillaFixTuning.ASU_LN2_RF_PER_TICK);
        assertEquals(10, VanillaFixTuning.ASU_LN2_MB_PER_TICK);
        assertEquals(64, VanillaFixTuning.SURVEY_RANGE);
    }

    @Test
    void surveyDirectionsAreCompassDirections() {
        assertEquals("north", OilDepositMath.direction(new OilDepositMath.Deposit(0, -20, -30, 300_000), 0, 0));
        assertEquals("south", OilDepositMath.direction(new OilDepositMath.Deposit(0, -20, 30, 1), 0, 0));
        assertEquals("east", OilDepositMath.direction(new OilDepositMath.Deposit(30, -20, 0, 1), 0, 0));
        assertEquals("west", OilDepositMath.direction(new OilDepositMath.Deposit(-30, -20, 0, 1), 0, 0));
        assertEquals("north_east", OilDepositMath.direction(new OilDepositMath.Deposit(30, -20, -30, 1), 0, 0));
    }

    @Test
    void newBlocksAndItemsHaveAssetsRecipesAndNames() throws Exception {
        Path res = Path.of("src/main/resources");
        for (String n : new String[] {"pump_jack_casing", "pump_jack_controller", "ln2_chiller"}) {
            assertTrue(Files.exists(res.resolve("assets/spacexworks/blockstates/" + n + ".json")), n);
            assertTrue(Files.exists(res.resolve("assets/spacexworks/models/item/" + n + ".json")), n);
            assertTrue(Files.exists(res.resolve("data/spacexworks/loot_table/blocks/" + n + ".json")), n);
        }
        for (String n : new String[] {"oil_survey_tool", "liquid_nitrogen_bucket"})
            assertTrue(Files.exists(res.resolve("assets/spacexworks/models/item/" + n + ".json")), n);
        JsonObject lang = JsonParser.parseString(Files.readString(res.resolve("assets/spacexworks/lang/en_us.json"))).getAsJsonObject();
        for (String k : new String[] {"block.spacexworks.pump_jack_controller", "block.spacexworks.ln2_chiller",
                "item.spacexworks.oil_survey_tool", "fluid.spacexworks.liquid_nitrogen", "item.spacexworks.liquid_nitrogen_bucket"})
            assertTrue(lang.has(k), k);
        for (String n : new String[] {"pump_jack_casing", "pump_jack_controller", "oil_survey_tool", "ln2_chiller"}) {
            JsonObject r = JsonParser.parseString(Files.readString(res.resolve("data/spacexworks/recipe/oil/" + n + ".json"))).getAsJsonObject();
            assertFalse(r.has("neoforge:conditions"), n + " must be available in every pack");
        }
    }
}
