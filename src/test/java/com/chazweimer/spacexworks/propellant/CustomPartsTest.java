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
            assertTrue(registry.contains("add(\"" + part + "\")"), part);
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
}
