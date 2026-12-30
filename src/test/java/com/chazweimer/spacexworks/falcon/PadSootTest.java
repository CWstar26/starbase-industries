package com.chazweimer.spacexworks.falcon;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class PadSootTest {
    @Test
    void stageThresholdsMatchLockedSchedule() {
        assertEquals(0, PadSoot.stageForFlights(0));
        assertEquals(1, PadSoot.stageForFlights(1));
        assertEquals(2, PadSoot.stageForFlights(2));
        assertEquals(2, PadSoot.stageForFlights(3));
        assertEquals(3, PadSoot.stageForFlights(4));
        assertEquals(3, PadSoot.stageForFlights(5));
        assertEquals(3, PadSoot.stageForFlights(6));
        assertEquals(4, PadSoot.stageForFlights(7));
        assertEquals(4, PadSoot.stageForFlights(50));
    }

    @Test
    void nextPadFlightsRespectsExistingSootOnReplacedStrongback() {
        assertEquals(1, PadSoot.nextPadFlights(0, 0));
        assertEquals(2, PadSoot.nextPadFlights(1, 1));
        assertEquals(5, PadSoot.nextPadFlights(0, 3), "stage 3 implies at least 4 prior flights");
        assertEquals(8, PadSoot.nextPadFlights(0, 4), "stage 4 implies at least 7 prior flights");
    }

    @Test
    void allFifteenBlockstatesModelsAndTexturesExist() throws Exception {
        Path assets = Path.of("src/main/resources/assets/spacexworks");
        JsonObject bs = JsonParser.parseString(Files.readString(assets.resolve("blockstates/launch_pad.json"))).getAsJsonObject();
        JsonObject variants = bs.getAsJsonObject("variants");
        assertEquals(15, variants.size(), "3 pad variants x 5 soot stages");
        for (String v : new String[] {"center", "grate", "edge"}) {
            for (int s = 0; s <= PadSoot.MAX_STAGE; s++) {
                String key = "variant=" + v + ",soot=" + s;
                assertTrue(variants.has(key), "missing blockstate variant: " + key);
                String modelRef = variants.getAsJsonObject(key).get("model").getAsString();
                assertTrue(modelRef.startsWith("spacexworks:block/"), modelRef);
                String modelName = modelRef.substring("spacexworks:block/".length());
                Path modelPath = assets.resolve("models/block/" + modelName + ".json");
                assertTrue(Files.exists(modelPath), "missing model: " + modelPath);
                JsonObject model = JsonParser.parseString(Files.readString(modelPath)).getAsJsonObject();
                JsonObject textures = model.getAsJsonObject("textures");
                for (String tk : textures.keySet()) {
                    String tref = textures.get(tk).getAsString();
                    assertTrue(tref.startsWith("spacexworks:block/"), tref);
                    String tname = tref.substring("spacexworks:block/".length());
                    Path texPath = assets.resolve("textures/block/" + tname + ".png");
                    assertTrue(Files.exists(texPath), "missing texture: " + texPath);
                }
            }
        }
    }

    @Test
    void strongbackPersistsPadFlightsAndLaunchRecordsIt() throws Exception {
        String sb = Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/falcon/StrongbackBlockEntity.java"));
        assertTrue(sb.contains("tag.putInt(\"PadFlights\", padFlights)"));
        assertTrue(sb.contains("tag.getInt(\"PadFlights\")"));
        assertTrue(sb.contains("public int recordPadFlight("));
        String console = Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/falcon/LaunchConsoleBlockEntity.java"));
        assertTrue(console.contains("sb.recordPadFlight(server, padCenter);"));
    }
}
