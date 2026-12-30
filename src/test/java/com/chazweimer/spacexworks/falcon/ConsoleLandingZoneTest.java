package com.chazweimer.spacexworks.falcon;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Wrench landing zone assignment (Chaz via Otto, Oct 18): console, then landing zone. */
class ConsoleLandingZoneTest {
    private static String src(String path) throws Exception {
        return Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/" + path));
    }

    @Test
    void selectConsoleThenAssignZone() throws Exception {
        assertEquals(ConsoleLink.Result.CONSOLE_SELECTED, ConsoleLink.consoleClick(false), "no strongback selection: select console");
        assertEquals(ConsoleLink.Result.ZONE_ASSIGNED, ConsoleLink.assign(true, true, true, 10, 0, -20));
        assertEquals(ConsoleLink.Result.ZONE_ASSIGNED, ConsoleLink.assign(true, true, true, 128, 0, 0));
        assertEquals(ConsoleLink.Result.ZONE_TOO_FAR, ConsoleLink.assign(true, true, true, 129, 0, 0));
        assertEquals(ConsoleLink.Result.ZONE_TOO_FAR, ConsoleLink.assign(true, true, true, 91, 0, 91), "Euclidean");
        assertEquals(ConsoleLink.Result.NO_CONSOLE_SELECTION, ConsoleLink.assign(false, false, false, 0, 0, 0));
        assertEquals(ConsoleLink.Result.CONSOLE_OTHER_DIMENSION, ConsoleLink.assign(true, false, true, 0, 0, 0));
        assertEquals(ConsoleLink.Result.CONSOLE_MISSING, ConsoleLink.assign(true, true, false, 0, 0, 0));
        String ev = src("falcon/WrenchLinkEvents.java");
        assertTrue(ev.contains("boolean zone = state.getBlock() instanceof LandingZoneBlock;"), "wrench clicks on landing zones are intercepted");
        assertTrue(ev.contains("stack.set(ModComponents.CONSOLE_SELECTION.get(), GlobalPos.of(level.dimension(), main));"));
        assertTrue(ev.contains("console.setLandingZone(pos);\n                stack.remove(ModComponents.CONSOLE_SELECTION.get());"));
        assertTrue(src("registry/ModComponents.java").contains("registerComponentType(\"console_selection\""), "distinct selection kind");
    }

    @Test
    void wrenchAssignsAt128AndRefusesAt129() {
        assertEquals(128, ConsoleLink.LANDING_ZONE_RANGE);
        assertEquals(ConsoleLink.Result.ZONE_ASSIGNED, ConsoleLink.assign(true, true, true, 65, 0, 0)); // beyond the old 64
        assertEquals(ConsoleLink.Result.ZONE_ASSIGNED, ConsoleLink.assign(true, true, true, 128, 0, 0));
        assertEquals(ConsoleLink.Result.ZONE_ASSIGNED, ConsoleLink.assign(true, true, true, 0, -128, 0));
        assertEquals(ConsoleLink.Result.ZONE_ASSIGNED, ConsoleLink.assign(true, true, true, 0, 0, -128));
        assertEquals(ConsoleLink.Result.ZONE_TOO_FAR, ConsoleLink.assign(true, true, true, 129, 0, 0));
        assertEquals(ConsoleLink.Result.ZONE_TOO_FAR, ConsoleLink.assign(true, true, true, 0, 0, -129));
        assertEquals(ConsoleLink.Result.ZONE_TOO_FAR, ConsoleLink.assign(true, true, true, 128, 1, 0));
    }

    @Test
    void emptyHandClickDoesNothing() throws Exception {
        String zone = src("falcon/LandingZoneBlock.java");
        assertFalse(zone.contains("setLandingZone"));
        assertFalse(zone.contains("ConsoleIndex"));
        for (String interaction : new String[] {"useWithoutItem", "useItemOn", "attack(", "stepOn(", "entityInside("}) {
            assertFalse(zone.contains(interaction), "landing zone must not override " + interaction);
        }
        assertEquals(1, zone.split("@Override", -1).length - 1, "only codec() is overridden");

        Path root = Path.of("src/main/java/com/chazweimer/spacexworks");
        try (var files = Files.walk(root)) {
            for (Path file : files.filter(x -> x.toString().endsWith(".java")).toList()) {
                String text = Files.readString(file);
                if (text.contains(".setLandingZone(")) {
                    assertEquals("WrenchLinkEvents.java", file.getFileName().toString(), "only the wrench assigns a landing zone");
                }
            }
        }
        assertTrue(src("falcon/WrenchLinkEvents.java").contains(
                "if (!stack.is(ModTags.WRENCHES) || player.isShiftKeyDown()) {\n            return;"));
    }

    @Test
    void nbtRoundTripKeepsTheExistingKey() throws Exception {
        ConsoleLink.Link zone = new ConsoleLink.Link();
        zone.set(310, -60, 330);
        ConsoleLink.Link loaded = new ConsoleLink.Link();
        loaded.decode(zone.encode());
        assertArrayEquals(new int[] {310, -60, 330}, loaded.encode());
        String be = src("falcon/LaunchConsoleBlockEntity.java");
        assertTrue(be.contains("tag.putLong(\"Landing\", BlockPos.asLong(landingZone.x(), landingZone.y(), landingZone.z()));"),
                "same 'Landing' key as before, so existing saves keep their zone");
        assertTrue(be.contains("BlockPos zone = BlockPos.of(tag.getLong(\"Landing\"));\n            landingZone.set(zone.getX(), zone.getY(), zone.getZ());"));
    }

    @Test
    void reassignReplaces() throws Exception {
        ConsoleLink.Link zone = new ConsoleLink.Link();
        zone.set(1, 2, 3);
        zone.set(7, 8, 9);
        assertArrayEquals(new int[] {7, 8, 9}, zone.encode());
        assertTrue(src("falcon/LaunchConsoleBlockEntity.java").contains("landingZone.set(pos.getX(), pos.getY(), pos.getZ());"));
    }

    @Test
    void brokenLandingZoneClears() throws Exception {
        ConsoleLink.Link zone = new ConsoleLink.Link();
        zone.set(1, 2, 3);
        assertFalse(zone.check(true, false));
        assertFalse(zone.present());
        String be = src("falcon/LaunchConsoleBlockEntity.java");
        assertTrue(be.contains("if (!landingZone.check(loaded, zone) && loaded) {"), "validated on lookup (GUI, flags)");
        assertTrue(be.contains("landingZone.clear(); // broken landing zone"), "validated on use (recovery)");
    }

    @Test
    void unassignedFallsBackToTheOldBehaviour() throws Exception {
        assertFalse(ConsoleLink.landsOnZone(false, false));
        assertFalse(ConsoleLink.landsOnZone(true, false), "zone block gone: pad, as before");
        assertTrue(ConsoleLink.landsOnZone(true, true));
        String be = src("falcon/LaunchConsoleBlockEntity.java");
        assertTrue(be.contains("BlockPos origin = padPos == null ? worldPosition : padPos;"), "pad (vehicle launch spot) or console");
        assertTrue(be.contains("origin, origin.above(), origin.north(), origin.south(), origin.east(), origin.west()"), "same candidate spots");
        assertTrue(be.contains("BlockPos target = spot != null ? spot : (padPos == null ? worldPosition : padPos).above();"));
        String screen = src("client/LaunchConsoleScreen.java");
        assertTrue(screen.contains("screen.spacexworks.console.landing_zone_auto"));
        String lang = Files.readString(Path.of("src/main/resources/assets/spacexworks/lang/en_us.json"));
        assertTrue(lang.contains("\"screen.spacexworks.console.landing_zone_auto\": \"Landing zone: auto\""));
    }

    @Test
    void strongbackLinkStillWorks() throws Exception {
        assertEquals(ConsoleLink.Result.LINKED, ConsoleLink.consoleClick(true), "strongback selection: console click links");
        assertEquals(ConsoleLink.Result.LINKED, ConsoleLink.link(true, true, true, true, 1, 0, 0));
        String ev = src("falcon/WrenchLinkEvents.java");
        assertTrue(ev.contains("ConsoleLink.consoleClick(stack.has(ModComponents.STRONGBACK_SELECTION.get())) == ConsoleLink.Result.LINKED) {\n            link(level, pos, stack, player);"));
        assertTrue(ev.contains("stack.remove(ModComponents.CONSOLE_SELECTION.get()); // one pending selection at a time"));
    }
}
