package com.chazweimer.spacexworks.starship;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class Phase4MethaneTest {
    private static final Path RES = Path.of("src/main/resources");

    @Test
    void methaneAndNaturalGasAreRegisteredButAreNotFalconPropellants() throws Exception {
        String ids = Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/propellant/PropellantId.java"));
        assertTrue(ids.contains("NATURAL_GAS(\"natural_gas\", Role.FEEDSTOCK"));
        assertTrue(ids.contains("LIQUID_METHANE(\"liquid_methane\", Role.METHANE"));
        assertTrue(ids.contains("return role == Role.PROPELLANT;"), "flight propellant stays LOX/RP-1 only");
        String lang = Files.readString(RES.resolve("assets/spacexworks/lang/en_us.json"));
        for (String k : new String[] {"fluid.spacexworks.natural_gas", "item.spacexworks.natural_gas_bucket",
                "fluid.spacexworks.liquid_methane", "item.spacexworks.liquid_methane_bucket"}) {
            assertTrue(lang.contains("\"" + k + "\""), k);
        }
        assertTrue(Files.exists(RES.resolve("assets/spacexworks/models/item/liquid_methane_bucket.json")));
        assertTrue(Files.exists(RES.resolve("assets/spacexworks/models/item/natural_gas_bucket.json")));
    }

    @Test
    void chillerLiquefiesNaturalGasIntoLiquidMethaneWithLn2() throws Exception {
        String spec = Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/oil/ChillerSpec.java"));
        assertTrue(spec.contains("case NATURAL_GAS -> PropellantId.LIQUID_METHANE;"));
        // Same locked ratio as chilling: 1 mB LN2 per 10 mB input.
        assertEquals(1, com.chazweimer.spacexworks.oil.VanillaFixTuning.CHILLER_LN2_PER_BATCH);
        assertEquals(10, com.chazweimer.spacexworks.oil.VanillaFixTuning.CHILLER_PROPELLANT_PER_BATCH);
    }

    @Test
    void pumpJackHasAGasModeAndTankFarmAcceptsMethane() throws Exception {
        String jack = Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/oil/PumpJackBlockEntity.java"));
        assertTrue(jack.contains("toggleGasMode"));
        assertTrue(jack.contains("NATURAL_GAS"));
        String tank = Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/fueling/TankFarmBlockEntity.java"));
        assertTrue(tank.contains("id.isMethane()"));
    }
}
