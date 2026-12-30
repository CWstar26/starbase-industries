package com.chazweimer.spacexworks.propellant;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonElement;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CrudeOilTest {
    private static List<String> fluidTag(String tag) throws Exception {
        String[] p = tag.split(":", 2);
        List<String> out = new ArrayList<>();
        for (JsonElement e : CustomPartsTest.json(CustomPartsTest.RES.resolve("data/" + p[0] + "/tags/fluid/" + p[1] + ".json"))
                .getAsJsonArray("values")) {
            out.add(e.isJsonObject() ? e.getAsJsonObject().get("id").getAsString() : e.getAsString());
        }
        return out;
    }

    @Test
    void refineryAcceptsCommonCrudeOilAndExistingNaphtha() throws Exception {
        assertEquals(List.of("spacexworks:crude_oil"), fluidTag("c:crude_oil"));
        assertEquals(List.of("#c:crude_oil", "#spacexworks:rp1_feedstock"), fluidTag("spacexworks:refinery_feedstock"));
        assertEquals(List.of("oritech:still_naphtha"), fluidTag("spacexworks:rp1_feedstock"),
                "the existing Create mixing feedstock is unchanged");
    }

    @Test
    void crudeOilBucketIsRegisteredWithAssetsAndIsNotAPropellant() throws Exception {
        String src = Files.readString(CustomPartsTest.JAVA.resolve("registry/ModFluids.java"));
        assertTrue(src.contains(quote("crude_oil")));
        assertTrue(src.contains(quote("crude_oil_bucket")));
        assertTrue(src.contains("CRUDE_OIL.bucket().get()"));
        var lang = CustomPartsTest.json(CustomPartsTest.RES.resolve("assets/spacexworks/lang/en_us.json"));
        assertEquals("Crude Oil", lang.get("fluid.spacexworks.crude_oil").getAsString());
        assertTrue(lang.has("item.spacexworks.crude_oil_bucket"));
        assertTrue(Files.exists(CustomPartsTest.RES.resolve("assets/spacexworks/models/item/crude_oil_bucket.json")));
        assertFalse(fluidTag("spacexworks:propellant").contains("spacexworks:crude_oil"));
    }

    private static String quote(String s) {
        return '"' + s + '"';
    }
}
