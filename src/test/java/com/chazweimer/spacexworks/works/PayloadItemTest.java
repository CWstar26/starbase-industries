package com.chazweimer.spacexworks.works;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Payload item: payload bay makes it from a fairing and a mission patch (patch kept); Falcon 9 carries it; console shows it. */
class PayloadItemTest {
    static final Path SRC = Path.of("src/main/java/com/chazweimer/spacexworks");
    static final Path RES = Path.of("src/main/resources");

    static String src(String rel) throws Exception {
        return Files.readString(SRC.resolve(rel));
    }

    @Test
    void payloadBayOutputsPayloadAndKeepsThePatch() throws Exception {
        String recipes = src("works/WorksRecipes.java");
        assertTrue(recipes.contains("\"payload_integration\", Phase3Tuning.PAYLOAD_SECONDS, \"spacexworks:payload\", 1,"));
        assertTrue(recipes.contains("item(\"spacexworks:payload_fairing\", 1), item(\"spacexworks:mission_patch\", 1)"));
        assertTrue(src("works/WorksBlockEntity.java").contains("recipe.catalyst() && ing.id().equals(\"spacexworks:mission_patch\")"));
        assertEquals(30, Phase3Tuning.PAYLOAD_SECONDS);
    }

    @Test
    void payloadItemIsRegisteredWithModelAndName() throws Exception {
        assertTrue(src("registry/ModFalcon.java").contains("PAYLOAD = item(\"payload\")"));
        assertTrue(Files.exists(RES.resolve("assets/spacexworks/models/item/payload.json")));
        assertTrue(Files.readString(RES.resolve("assets/spacexworks/lang/en_us.json")).contains("\"item.spacexworks.payload\": \"Payload\""));
    }

    @Test
    void falconFairingSlotAcceptsPayloadAndCountsItAsAFairing() throws Exception {
        String v = src("falcon/FalconVehicleBlockEntity.java");
        assertTrue(v.contains("return stack.is(ModFalcon.FAIRING.get()) || stack.is(ModFalcon.PAYLOAD.get());"));
        assertTrue(v.contains("return s.is(ModFalcon.FAIRING.get()) || s.is(ModFalcon.PAYLOAD.get());"));
        assertTrue(v.contains("return items.get(SLOT_FAIRING).is(ModFalcon.PAYLOAD.get());"));
    }

    @Test
    void returnedPayloadComesBackAsAPayload() throws Exception {
        String c = src("falcon/LaunchConsoleBlockEntity.java");
        assertTrue(c.contains("payload = vehicle.payloadLoaded();"));
        assertTrue(c.contains("vehicle.giveFairing(payload);"));
        assertTrue(c.contains("new ItemStack(payload ? ModFalcon.PAYLOAD.get() : ModFalcon.FAIRING.get())"));
        assertTrue(c.contains("tag.putBoolean(\"Payload\", payload);"));
    }

    @Test
    void consoleShowsThePayload() throws Exception {
        assertTrue(src("falcon/LaunchConsoleBlockEntity.java").contains("flags |= 65536;"));
        assertTrue(src("client/LaunchConsoleScreen.java").contains("\"  Payload: yes\""));
    }
}
