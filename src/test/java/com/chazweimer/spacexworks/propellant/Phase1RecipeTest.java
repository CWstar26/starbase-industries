package com.chazweimer.spacexworks.propellant;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** Phase 1 recipe changes (Chaz, Dec 29). */
class Phase1RecipeTest {
    private static final Path RECIPES = Path.of("src/main/resources/data/spacexworks/recipe");

    private static JsonObject read(String name) throws Exception {
        return JsonParser.parseString(Files.readString(RECIPES.resolve(name))).getAsJsonObject();
    }

    private static Map<String, JsonObject> all() throws Exception {
        Map<String, JsonObject> out = new TreeMap<>();
        try (var files = Files.walk(Path.of("src/main/resources/data"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json") && f.toString().contains("/recipe/")).toList()) {
                out.put(p.toString(), JsonParser.parseString(Files.readString(p)).getAsJsonObject());
            }
        }
        return out;
    }

    /** Output ids from result, results or output. */
    private static List<String> outputs(JsonObject recipe) {
        List<String> out = new ArrayList<>();
        for (String key : List.of("result", "results", "output")) {
            if (!recipe.has(key)) continue;
            JsonElement e = recipe.get(key);
            List<JsonElement> list = new ArrayList<>();
            if (e.isJsonArray()) e.getAsJsonArray().forEach(list::add);
            else list.add(e);
            for (JsonElement x : list) {
                if (x.isJsonObject() && x.getAsJsonObject().has("id")) out.add(x.getAsJsonObject().get("id").getAsString());
            }
        }
        return out;
    }

    @Test
    void wrenchUsesTwoSteelPlatesOneSteelGearAndTwoSteelRods() throws Exception {
        JsonObject r = read("wrench.json");
        assertEquals("minecraft:crafting_shaped", r.get("type").getAsString());
        assertFalse(r.has("neoforge:conditions"), "one wrench recipe for every pack");
        JsonObject key = r.getAsJsonObject("key");
        Map<String, Integer> counts = new HashMap<>();
        for (JsonElement row : r.getAsJsonArray("pattern")) {
            for (char c : row.getAsString().toCharArray()) {
                if (c == ' ') continue;
                JsonObject ing = key.getAsJsonObject(String.valueOf(c));
                assertNotNull(ing);
                assertTrue(ing.has("tag"), ing.toString());
                counts.merge(ing.get("tag").getAsString(), 1, Integer::sum);
            }
        }
        assertEquals(Map.of("c:plates/steel", 2, "c:gears/steel", 1, "c:rods/steel", 2), counts);
        assertEquals("spacexworks:wrench", r.getAsJsonObject("result").get("id").getAsString());
        assertEquals(1, r.getAsJsonObject("result").get("count").getAsInt());
        int wrenchRecipes = 0;
        for (var e : all().entrySet()) {
            if (outputs(e.getValue()).contains("spacexworks:wrench")) wrenchRecipes++;
        }
        assertEquals(1, wrenchRecipes, "the old iron recipe is replaced");
    }

    @Test
    void falconIsMadeOnlyInTheGigaBay() throws Exception {
        assertFalse(Files.exists(RECIPES.resolve("fallback/falcon_vehicle.json")));
        assertFalse(Files.exists(RECIPES.resolve("falcon_vehicle.json")));
        assertEquals("spacexworks:giga_bay", read("falcon_vehicle_giga_bay.json").get("type").getAsString());
        assertEquals("spacexworks:giga_bay", read("falcon_vehicle_expendable_giga_bay.json").get("type").getAsString());
        List<String> outside = new ArrayList<>();
        for (var e : all().entrySet()) {
            JsonObject r = e.getValue();
            if (outputs(r).contains("spacexworks:falcon_vehicle")
                    && !"spacexworks:giga_bay".equals(r.get("type").getAsString())) {
                outside.add(Path.of(e.getKey()).toString().replace('\\', '/'));
            }
        }
        assertEquals(List.of(), outside, "every Falcon 9 comes only from the Giga Bay");
    }

    @Test
    void noCraftingRecipeOutputsFalconVehicle() throws Exception {
        List<String> crafting = new ArrayList<>();
        List<String> gigaBay = new ArrayList<>();
        for (var e : all().entrySet()) {
            JsonObject r = e.getValue();
            JsonObject inputs = r.deepCopy();
            // Cover crafting results and any other recipe that yields the vehicle item.
            boolean yields = outputs(r).contains("spacexworks:falcon_vehicle");
            for (String key : List.of("result", "results", "output", "outputs")) {
                if (inputs.has(key) && inputs.get(key).toString().contains("\"spacexworks:falcon_vehicle\"")) yields = true;
            }
            if (!yields) continue;
            if ("spacexworks:giga_bay".equals(r.get("type").getAsString())) gigaBay.add(Path.of(e.getKey()).getFileName().toString());
            else crafting.add(e.getKey() + " (" + r.get("type").getAsString() + ")");
        }
        assertEquals(List.of(), crafting);
        java.util.Collections.sort(gigaBay);
        assertEquals(List.of("falcon_vehicle_expendable_giga_bay.json", "falcon_vehicle_giga_bay.json"), gigaBay);
    }

    @Test
    void noRecipeMakesRp1FromCoal() throws Exception {
        for (String tier : List.of("early", "mid", "late")) {
            assertFalse(Files.exists(RECIPES.resolve("fallback/densified_rp1_" + tier + "_bucket.json")));
        }
        // Follow the dependency chain: anything produced directly or indirectly from a coal ingredient.
        java.util.Set<String> fromCoal = new java.util.TreeSet<>();
        Map<String, JsonObject> recipes = all();
        boolean changed = true;
        while (changed) {
            changed = false;
            for (var e : recipes.entrySet()) {
                JsonObject inputs = e.getValue().deepCopy();
                for (String key : List.of("result", "results", "output", "neoforge:conditions")) inputs.remove(key);
                JsonArray strings = new JsonArray();
                collectStrings(inputs, strings);
                boolean coal = false;
                for (JsonElement v : strings) {
                    String id = v.getAsString();
                    if (id.equals("minecraft:coal") || id.equals("minecraft:charcoal") || id.equals("minecraft:coal_block")
                            || id.equals("minecraft:coals") || id.equals("c:coals") || id.startsWith("c:coals/")
                            || id.equals("c:storage_blocks/coal") || fromCoal.contains(id)) coal = true;
                }
                if (coal) {
                    for (String out : outputs(e.getValue())) {
                        boolean rp1 = out.matches("spacexworks:densified_rp1_(early|mid|late)(_bucket)?");
                        assertFalse(rp1, e.getKey() + " makes RP-1 from coal");
                        if (fromCoal.add(out)) changed = true;
                    }
                }
            }
        }
    }

    @Test
    void oritechNaphthaRp1PathRemains() throws Exception {
        JsonObject r = read("densified_rp1_early.json");
        assertEquals("create:mixing", r.get("type").getAsString());
        assertTrue(r.toString().contains("spacexworks:rp1_feedstock"));
        String tag = Files.readString(Path.of("src/main/resources/data/spacexworks/tags/fluid/rp1_feedstock.json"));
        assertTrue(tag.contains("oritech:still_naphtha"));
    }

    @Test
    void createAndMekanismRecipesUseMatchingCommonTags() throws Exception {
        Map<String, String> swaps = Map.of(
                "create:iron_sheet", "c:plates/iron",
                "create:copper_sheet", "c:plates/copper",
                "create:brass_sheet", "c:plates/brass",
                "create:sturdy_sheet", "c:plates/obsidian",
                "mekanism:basic_control_circuit", "c:circuits/basic",
                "mekanism:advanced_control_circuit", "c:circuits/advanced",
                "mekanism:elite_control_circuit", "c:circuits/elite",
                "mekanism:alloy_infused", "c:alloys/advanced",
                "mekanism:alloy_reinforced", "c:alloys/elite");
        java.util.Set<String> found = new java.util.HashSet<>();
        for (var e : all().entrySet()) {
            JsonObject inputs = e.getValue().deepCopy();
            for (String key : List.of("result", "results", "output", "neoforge:conditions")) inputs.remove(key);
            JsonArray strings = new JsonArray();
            collectStrings(inputs, strings);
            for (JsonElement v : strings) {
                String id = v.getAsString();
                assertFalse(swaps.containsKey(id), e.getKey() + " still uses " + id + " instead of " + swaps.get(id));
                if (swaps.containsValue(id)) found.add(id);
            }
        }
        assertEquals(new java.util.HashSet<>(swaps.values()), found);
        JsonObject casing = read("giga_bay_casing.json");
        assertTrue(casing.toString().contains("c:plates/iron"));
        JsonObject charge = read("tea_teb_charge.json").getAsJsonObject("main_input");
        assertEquals("c:alloys/advanced", charge.get("tag").getAsString());
        assertEquals(1, charge.get("count").getAsInt(), "Mekanism input count kept");
    }

    private static void collectStrings(JsonElement e, JsonArray out) {
        if (e.isJsonObject()) {
            for (var entry : e.getAsJsonObject().entrySet()) collectStrings(entry.getValue(), out);
        } else if (e.isJsonArray()) {
            for (JsonElement x : e.getAsJsonArray()) collectStrings(x, out);
        } else if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
            out.add(e.getAsString());
        }
    }

}
