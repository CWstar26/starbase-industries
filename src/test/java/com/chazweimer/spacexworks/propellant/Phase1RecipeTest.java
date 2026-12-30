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
    void falconVanillaFallbackIsRemovedAndGigaBayRemains() throws Exception {
        assertFalse(Files.exists(RECIPES.resolve("fallback/falcon_vehicle.json")));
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
        // The Create + Mekanism crafting recipe predates this change and is kept, pending Chaz's decision.
        assertEquals(List.of("src/main/resources/data/spacexworks/recipe/falcon_vehicle.json"), outside);
    }

}
