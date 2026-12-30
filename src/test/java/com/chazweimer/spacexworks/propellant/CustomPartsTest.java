package com.chazweimer.spacexworks.propellant;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class CustomPartsTest {
    static final Path RES = Path.of("src/main/resources");
    static final Path JAVA = Path.of("src/main/java/com/chazweimer/spacexworks");
    static final List<String> PARTS = List.of("steel_plate", "steel_gear", "steel_rod", "copper_plate",
            "circuit_board", "wiring_harness", "valve", "cryo_seal");

    static JsonObject json(Path p) throws Exception {
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    static JsonObject recipe(String name) throws Exception {
        return json(RES.resolve("data/spacexworks/recipe/" + name + ".json"));
    }

    static void assertItemAssets(String name, boolean block) throws Exception {
        JsonObject lang = json(RES.resolve("assets/spacexworks/lang/en_us.json"));
        assertTrue(lang.has((block ? "block" : "item") + ".spacexworks." + name), name + " has no lang entry");
        Path model = RES.resolve("assets/spacexworks/models/item/" + name + ".json");
        assertTrue(Files.exists(model), name + " has no item model");
        if (!block) {
            var image = ImageIO.read(RES.resolve("assets/spacexworks/textures/item/" + name + ".png").toFile());
            assertNotNull(image, name);
            assertEquals(16, image.getWidth());
            assertEquals(16, image.getHeight());
            assertEquals("spacexworks:item/" + name,
                    json(model).getAsJsonObject("textures").get("layer0").getAsString());
        }
    }

    @Test
    void eightPartsAreRegisteredAndHaveAssets() throws Exception {
        String registry = Files.readString(JAVA.resolve("registry/ModParts.java"));
        for (String part : PARTS) {
            assertTrue(registry.contains("item(\"" + part + "\")"), part);
            assertItemAssets(part, false);
        }
        assertTrue(Files.readString(JAVA.resolve("SpaceXWorks.java")).contains("ModParts.register(modBus)"));
        assertTrue(Files.readString(JAVA.resolve("registry/ModCreativeTabs.java")).contains("ModParts.addCreative(output)"));
    }

    @Test
    void sharedPartsAreInCommonTags() throws Exception {
        Map<String, String> expected = Map.of(
                "plates/steel", "steel_plate", "gears/steel", "steel_gear",
                "rods/steel", "steel_rod", "plates/copper", "copper_plate");
        for (var e : expected.entrySet()) {
            JsonObject tag = json(RES.resolve("data/c/tags/item/" + e.getKey() + ".json"));
            JsonArray values = tag.getAsJsonArray("values");
            assertTrue(values.asList().stream().anyMatch(v -> v.getAsString().equals("spacexworks:" + e.getValue())), e.getKey());
            assertFalse(tag.has("replace") && tag.get("replace").getAsBoolean(), "must merge with other mods' tags");
        }
    }

    /** Alternatives for one ingredient; a list is a set of alternatives. */
    static boolean satisfies(com.google.gson.JsonElement ing, java.util.Set<String> have,
                             java.util.Set<String> seenTags) throws Exception {
        if (ing.isJsonArray()) {
            for (var e : ing.getAsJsonArray()) if (satisfies(e, have, seenTags)) return true;
            return false;
        }
        JsonObject o = ing.getAsJsonObject();
        if (o.has("ingredient")) return satisfies(o.get("ingredient"), have, seenTags);
        if (o.has("item")) {
            String id = o.get("item").getAsString();
            return id.startsWith("minecraft:") || have.contains(id);
        }
        if (o.has("tag")) return tagSatisfied(o.get("tag").getAsString(), have, seenTags);
        if (o.has("items")) {
            String id = o.get("items").getAsString();
            return have.contains(id);
        }
        return false;
    }

    static boolean tagSatisfied(String tag, java.util.Set<String> have, java.util.Set<String> seen) throws Exception {
        if (!seen.add(tag)) return false;
        try {
            if (tag.startsWith("minecraft:")) return true;
            if (List.of("c:ingots/iron", "c:ingots/copper", "c:ingots/gold", "c:dusts/redstone", "c:slime_balls").contains(tag))
                return true;
            String[] parts = tag.split(":", 2);
            Path p = RES.resolve("data/" + parts[0] + "/tags/item/" + parts[1] + ".json");
            if (!Files.exists(p)) return false;
            for (var e : json(p).getAsJsonArray("values")) {
                String id = e.isJsonObject() ? e.getAsJsonObject().get("id").getAsString() : e.getAsString();
                if (id.startsWith("#")) {
                    if (tagSatisfied(id.substring(1), have, seen)) return true;
                } else if (id.startsWith("minecraft:") || have.contains(id)) return true;
            }
            return false;
        } finally {
            seen.remove(tag);
        }
    }

    static List<com.google.gson.JsonElement> ingredients(JsonObject r) {
        List<com.google.gson.JsonElement> out = new java.util.ArrayList<>();
        if (r.has("key")) r.getAsJsonObject("key").entrySet().forEach(e -> out.add(e.getValue()));
        if (r.has("ingredients")) r.getAsJsonArray("ingredients").forEach(out::add);
        return out;
    }

    /** With no other mods, process every unconditional crafting recipe and every fallback until nothing new is made. */
    static java.util.Set<String> obtainableWithoutMods() throws Exception {
        List<JsonObject> recipes = new java.util.ArrayList<>();
        Path root = RES.resolve("data/spacexworks/recipe");
        try (var files = Files.walk(root)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                JsonObject r = json(p);
                String type = r.get("type").getAsString();
                if (!type.equals("minecraft:crafting_shaped") && !type.equals("minecraft:crafting_shapeless")) continue;
                boolean fallback = p.startsWith(root.resolve("fallback"));
                if (r.has("neoforge:conditions") && !fallback) continue;
                recipes.add(r);
            }
        }
        java.util.Set<String> have = new java.util.TreeSet<>();
        boolean changed = true;
        while (changed) {
            changed = false;
            for (JsonObject r : recipes) {
                boolean ok = true;
                for (var i : ingredients(r)) {
                    if (!satisfies(i, have, new java.util.HashSet<>())) { ok = false; break; }
                }
                if (ok && r.has("result")) {
                    String id = r.getAsJsonObject("result").get("id").getAsString();
                    if (have.add(id)) changed = true;
                }
            }
        }
        return have;
    }

    @Test
    void allPartsAndWrenchAreCraftableWithoutOtherMods() throws Exception {
        var have = obtainableWithoutMods();
        for (String part : PARTS) assertTrue(have.contains("spacexworks:" + part), part + " is not craftable without mods");
        assertTrue(have.contains("spacexworks:wrench"));
    }

    @Test
    void partRecipesUseCommonTagsAndApprovedMaterials() throws Exception {
        assertTrue(recipe("parts/steel_plate").toString().contains("c:ingots/iron"));
        assertTrue(recipe("parts/steel_plate").toString().contains("minecraft:coal"));
        assertTrue(recipe("parts/steel_rod").toString().contains("c:ingots/iron"));
        assertTrue(recipe("parts/steel_rod").toString().contains("minecraft:coal"));
        assertTrue(recipe("parts/steel_gear").toString().contains("c:plates/steel"));
        assertTrue(recipe("parts/copper_plate").toString().contains("c:ingots/copper"));
        String circuit = recipe("parts/circuit_board").toString();
        assertTrue(circuit.contains("c:plates/copper") && circuit.contains("c:dusts/redstone") && circuit.contains("c:ingots/gold"));
        String seal = json(RES.resolve("data/spacexworks/tags/item/cryo_sealants.json")).toString();
        assertTrue(seal.contains("#c:slime_balls") && seal.contains("#c:rubbers"));
        assertTrue(recipe("parts/cryo_seal").toString().contains("c:plates/steel"));
        try (var files = Files.list(RES.resolve("data/spacexworks/recipe/parts"))) {
            for (Path p : files.toList()) {
                JsonObject r = json(p);
                assertTrue(PARTS.contains(r.getAsJsonObject("result").get("id").getAsString().replace("spacexworks:", "")), p.toString());
                for (var i : ingredients(r)) {
                    JsonObject o = i.getAsJsonObject();
                    if (!o.has("tag")) assertEquals("minecraft:coal", o.get("item").getAsString(), p.toString());
                }
                if (r.has("pattern")) {
                    JsonArray rows = r.getAsJsonArray("pattern");
                    assertTrue(rows.size() <= 3, p.toString());
                    int width = rows.get(0).getAsString().length();
                    for (var row : rows) {
                        assertEquals(width, row.getAsString().length(), p.toString());
                        assertTrue(width <= 3, p.toString());
                    }
                }
            }
        }
    }

    private static boolean usesCustomPart(JsonObject r) {
        String s = ingredients(r).toString();
        for (String part : PARTS) if (s.contains("\"spacexworks:" + part + "\"")) return true;
        for (String tag : List.of("c:plates/steel", "c:gears/steel", "c:rods/steel", "c:plates/copper"))
            if (s.contains("\"" + tag + "\"")) return true;
        return false;
    }

    @Test
    void fallbacksAndFiveGigaBayRecipesUseCustomParts() throws Exception {
        int fallbacks = 0;
        List<String> names = new java.util.ArrayList<>();
        try (var files = Files.list(RES.resolve("data/spacexworks/recipe/fallback"))) {
            for (Path p : files.toList()) {
                names.add("fallback/" + p.getFileName().toString().replace(".json", ""));
                fallbacks++;
            }
        }
        assertEquals(37, fallbacks);
        List<String> ungated = List.of("giga_bay_glass", "giga_bay_fluid_port", "giga_bay_item_port",
                "falcon_vehicle_giga_bay", "falcon_vehicle_expendable_giga_bay");
        for (String n : ungated) assertFalse(recipe(n).has("neoforge:conditions"), n + " must stay ungated");
        names.addAll(ungated);
        for (String n : names) {
            JsonObject r = recipe(n);
            assertTrue(usesCustomPart(r), n + " uses no custom part");
            if (r.get("type").getAsString().equals("minecraft:crafting_shapeless"))
                assertTrue(r.getAsJsonArray("ingredients").size() <= 9, n);
            if (r.has("pattern")) {
                int width = r.getAsJsonArray("pattern").get(0).getAsString().length();
                assertTrue(width <= 3 && r.getAsJsonArray("pattern").size() <= 3, n);
                for (var row : r.getAsJsonArray("pattern")) assertEquals(width, row.getAsString().length(), n);
            }
        }
    }

    @Test
    void gigaBayFalconsFitTheBayAndNeedCustomParts() throws Exception {
        // 5 part slots + 3 spare slots in the Giga Bay screen.
        for (String n : List.of("falcon_vehicle_giga_bay", "falcon_vehicle_expendable_giga_bay")) {
            JsonObject r = recipe(n);
            int types = r.getAsJsonArray("ingredients").size();
            assertTrue(types <= 8, n + " needs " + types + " different inputs");
            for (var e : r.getAsJsonArray("ingredients")) {
                assertTrue(e.getAsJsonObject().get("ingredient") != null, n);
                assertTrue(e.getAsJsonObject().get("count").getAsInt() <= 64, n);
            }
            String s = r.getAsJsonArray("ingredients").toString();
            assertTrue(s.contains("c:plates/steel") && s.contains("spacexworks:wiring_harness")
                    && s.contains("spacexworks:cryo_seal"), n);
            assertEquals(3000000, r.get("energy").getAsInt());
        }
    }

    @Test
    void fallbackStructuralAndEnginePartsAreCraftableWithoutMods() throws Exception {
        var have = obtainableWithoutMods();
        for (String n : List.of("giga_bay_casing", "giga_bay_controller", "giga_bay_glass", "giga_bay_fluid_port",
                "giga_bay_item_port", "strongback", "launch_console", "turbopump_assembly",
                "untested_merlin", "tea_teb", "densified_lox_early_bucket", "densified_lox_late_bucket"))
            assertTrue(have.contains("spacexworks:" + n), n);
    }
    @Test
    void processingMachinesAreCraftableWithoutOtherMods() throws Exception {
        var have = obtainableWithoutMods();
        List<String> blocks = List.of("rp1_refinery_casing", "rp1_refinery_controller",
                "air_separation_unit_casing", "air_separation_unit_controller",
                "process_fluid_input", "process_fluid_output", "process_energy_port");
        for (String b : blocks) {
            assertTrue(have.contains("spacexworks:" + b), b);
            JsonObject r = recipe("processing/" + b);
            assertFalse(r.has("neoforge:conditions"), b);
            assertTrue(usesCustomPart(r), b);
        }
        assertEquals(4, recipe("processing/rp1_refinery_casing").getAsJsonObject("result").get("count").getAsInt());
        assertEquals(4, recipe("processing/air_separation_unit_casing").getAsJsonObject("result").get("count").getAsInt());
    }
}
