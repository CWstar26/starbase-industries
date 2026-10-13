package com.chazweimer.spacexworks.propellant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class RecipeAmountTest {
    private static final Path RECIPES = Path.of("src", "main", "resources", "data", "spacexworks", "recipe");

    @Test
    void yieldsAreAppliedToOneBucketOfFeedstock() throws IOException {
        assertOutput("densified_lox_early.json", 850);
        assertOutput("densified_rp1_early.json", 850);
        assertOutput("densified_lox_mid.json", 1140);
        assertOutput("densified_rp1_mid.json", 1140);
        assertOutput("densified_lox_late.json", 1200);
        assertOutput("densified_rp1_late.json", 1200);
    }

    @Test
    void midAndLatePropellantRequireTheAdditiveLine() throws IOException {
        assertContains("densified_lox_mid.json", "spacexworks:cryo_coolant", "\"amount\": 200");
        assertContains("densified_lox_late.json", "spacexworks:advanced_cryo_coolant", "\"amount\": 200");
        assertContains("densified_rp1_mid.json", "spacexworks:rp1_catalyst", "\"amount\": 200");
        assertContains("densified_rp1_late.json", "spacexworks:advanced_rp1_catalyst", "\"amount\": 200");
    }

    @Test
    void midAndLatePropellantNeedNoHeat() throws IOException {
        for (String file : new String[] {
                "densified_lox_mid.json",
                "densified_rp1_mid.json",
                "densified_lox_late.json",
                "densified_rp1_late.json"
        }) {
            String json = Files.readString(RECIPES.resolve(file));
            assertTrue(json.contains("\"heat_requirement\": \"none\""), file);
            assertFalse(json.contains("heated"), file);
        }
    }

    @Test
    void feedstockRecipesRequireTheSupplyingMod() throws IOException {
        assertContains("densified_lox_early.json", "\"modid\": \"mekanism\"", "\"tag\": \"c:oxygen\"");
        assertContains("densified_rp1_early.json", "\"modid\": \"oritech\"", "\"tag\": \"spacexworks:rp1_feedstock\"");
        assertContains("rp1_catalyst.json", "\"modid\": \"oritech\"");
        String feedstock = Files.readString(Path.of("src", "main", "resources", "data", "spacexworks", "tags", "fluid", "rp1_feedstock.json"));
        assertTrue(feedstock.contains("oritech:still_naphtha"));
    }

    private static void assertOutput(String file, int amount) throws IOException {
        String json = Files.readString(RECIPES.resolve(file));
        assertTrue(json.contains("\"amount\": " + amount), file + " did not contain output " + amount);
        assertTrue(json.contains("\"modid\": \"create\""));
    }

    private static void assertContains(String file, String... needles) throws IOException {
        String json = Files.readString(RECIPES.resolve(file));
        for (String needle : needles) {
            assertTrue(json.contains(needle), file + " missing " + needle);
        }
    }
}
