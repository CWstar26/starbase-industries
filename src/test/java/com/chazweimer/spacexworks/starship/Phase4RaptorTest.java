package com.chazweimer.spacexworks.starship;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class Phase4RaptorTest {
    @Test
    void engineBayBuildsAnUntestedRaptorAndThePlaceholderIsGone() throws Exception {
        String recipes = Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/works/WorksRecipes.java"));
        assertTrue(recipes.contains("\"spacexworks:untested_raptor\""));
        assertFalse(recipes.contains("raptor_placeholder"));
        String reg = Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/registry/ModStarship.java"));
        assertTrue(reg.contains("\"untested_raptor\""));
        assertTrue(reg.contains("\"raptor_engine\""));
        String lang = Files.readString(Path.of("src/main/resources/assets/spacexworks/lang/en_us.json"));
        assertTrue(lang.contains("\"item.spacexworks.untested_raptor\""));
        assertTrue(lang.contains("\"item.spacexworks.raptor_engine\""));
    }

    @Test
    void testStandAcceptsRaptorsAndRunsThemOnMethaneAndLox() throws Exception {
        String stand = Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/stand/TestStandBlockEntity.java"));
        assertTrue(stand.contains("RaptorData.isRaptor(stack)"));
        assertTrue(stand.contains("StandFluids.isMethane(in)"));
        assertTrue(stand.contains("RaptorData.writeTested(result, efficiency, 0)"));
        assertTrue(stand.contains("level.random.nextInt(100) < EXPLOSION_PERCENT"));
        String fluids = Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/stand/StandFluids.java"));
        assertTrue(fluids.contains("kind(s) == Boolean.FALSE || isMethane(s)"));
    }
}
