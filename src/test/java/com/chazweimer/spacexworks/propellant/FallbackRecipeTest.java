package com.chazweimer.spacexworks.propellant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Create / Mekanism are optional: every recipe gated on a mod has a vanilla fallback gated on exactly the opposite
 * condition, so each pack loads one of the two and never both.
 */
class FallbackRecipeTest {
    private static final Path RECIPES = Path.of("src", "main", "resources", "data", "spacexworks", "recipe");
    private static final Path FALLBACK = RECIPES.resolve("fallback");

    /**
     * Mid and late RP-1 have no crafting fallback on purpose: in vanilla the LN2 chiller raises early RP-1 to mid
     * and mid to late (Chaz, Dec 30). The Create + Oritech mixing recipes stay as the faster route.
     */
    private static final java.util.Set<String> NO_FALLBACK = java.util.Set.of(
            "densified_rp1_mid", "densified_rp1_late");

    /** Early RP-1 has no crafting fallback: every pack makes it in the RP-1 Refinery. */
    private static final java.util.Set<String> MACHINE_FALLBACK = java.util.Set.of("densified_rp1_early");

    @Test
    void vanillaFixMachinesAreCraftableWithoutOtherMods() throws Exception {
        var have = CustomPartsTest.obtainableWithoutMods();
        for (String item : java.util.List.of("pump_jack_controller", "pump_jack_casing", "oil_survey_tool", "ln2_chiller",
                "air_separation_unit_controller", "rp1_refinery_controller", "process_energy_port", "process_fluid_output")) {
            assertTrue(have.contains("spacexworks:" + item), item + " is not craftable without mods");
        }
    }

    @Test
    void everyModGatedRecipeHasAnExactlyOppositeFallback() throws IOException {
        List<Path> gated = new ArrayList<>();
        try (Stream<Path> files = Files.list(RECIPES)) {
            files.filter(p -> p.toString().endsWith(".json")).sorted().forEach(p -> {
                if (read(p).has("neoforge:conditions")) gated.add(p);
            });
        }
        assertFalse(gated.isEmpty());
        for (Path original : gated) {
            String name = original.getFileName().toString().replace(".json", "");
            Path fallback = FALLBACK.resolve(name + ".json");
            if (!Files.exists(fallback)) fallback = FALLBACK.resolve(name + "_bucket.json");
            if (MACHINE_FALLBACK.contains(name)) {
                assertFalse(Files.exists(fallback), "RP-1 early is made by the refinery: " + fallback);
                assertTrue(assertDoesNotThrow(CustomPartsTest::obtainableWithoutMods).contains("spacexworks:rp1_refinery_controller"));
                continue;
            }
            if (NO_FALLBACK.contains(name)) {
                assertFalse(Files.exists(fallback), "removed fallback is back: " + fallback);
                continue;
            }
            assertTrue(Files.exists(fallback), "no fallback for " + name);
            TreeSet<String> mods = mods(read(original).getAsJsonArray("neoforge:conditions"));
            JsonArray fb = read(fallback).getAsJsonArray("neoforge:conditions");
            assertEquals(1, fb.size(), fallback.toString());
            JsonObject not = fb.get(0).getAsJsonObject();
            assertEquals("neoforge:not", not.get("type").getAsString(), fallback.toString());
            JsonObject inner = not.getAsJsonObject("value");
            JsonArray innerList = new JsonArray();
            if ("neoforge:and".equals(inner.get("type").getAsString())) innerList = inner.getAsJsonArray("values");
            else innerList.add(inner);
            assertEquals(mods, mods(innerList), fallback + " must negate exactly " + mods);
        }
    }

    @Test
    void falconComesFromTheUngatedGigaBayRecipesInEveryPack() throws IOException {
        assertFalse(Files.exists(RECIPES.resolve("falcon_vehicle.json")));
        assertFalse(Files.exists(FALLBACK.resolve("falcon_vehicle.json")));
        for (String name : List.of("falcon_vehicle_giga_bay", "falcon_vehicle_expendable_giga_bay")) {
            JsonObject r = read(RECIPES.resolve(name + ".json"));
            assertEquals("spacexworks:giga_bay", r.get("type").getAsString(), name);
            assertEquals("spacexworks:falcon_vehicle", r.getAsJsonObject("result").get("id").getAsString(), name);
            assertFalse(r.has("neoforge:conditions"), name);
        }
    }

    @Test
    void fallbacksUseOnlyVanillaAndSpacexworksContent() throws IOException {
        Pattern ref = Pattern.compile("\"(?:item|tag|id|items)\"\\s*:\\s*\"([a-z0-9_.-]+):");
        try (Stream<Path> files = Files.list(FALLBACK)) {
            for (Path p : files.toList()) {
                Matcher m = ref.matcher(Files.readString(p));
                while (m.find()) {
                    String ns = m.group(1);
                    assertTrue(ns.equals("minecraft") || ns.equals("spacexworks") || ns.equals("c"), p + " references " + ns);
                }
                // Common tags are allowed only when spacexworks or NeoForge fills them, so no pack dead-ends.
                Matcher tags = Pattern.compile("\"tag\"\\s*:\\s*\"c:([a-z0-9_/]+)\"").matcher(Files.readString(p));
                while (tags.find()) {
                    String tag = "c:" + tags.group(1);
                    assertTrue(List.of("c:ingots/iron", "c:ingots/copper", "c:ingots/gold", "c:dusts/redstone", "c:slime_balls").contains(tag)
                                    || Files.exists(Path.of("src/main/resources/data/c/tags/item/" + tags.group(1) + ".json")),
                            p + " uses an unfilled " + tag);
                }
            }
        }
    }

    private static TreeSet<String> mods(JsonArray conditions) {
        TreeSet<String> mods = new TreeSet<>();
        for (JsonElement e : conditions) {
            JsonObject c = e.getAsJsonObject();
            assertEquals("neoforge:mod_loaded", c.get("type").getAsString());
            mods.add(c.get("modid").getAsString());
        }
        return mods;
    }

    private static JsonObject read(Path p) {
        try {
            return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
