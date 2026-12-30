package com.chazweimer.spacexworks.falcon;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Wrench-only console to strongback linking (Chaz, Oct 18: touch-linking removed). */
class ConsoleLinkTest {
    private static String src(String path) throws Exception {
        return Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/" + path));
    }

    private static ConsoleLink.Result link(int dx, int dy, int dz) {
        return ConsoleLink.link(true, true, true, true, dx, dy, dz);
    }

    @Test
    void linksWithin128BlocksEuclidean() {
        assertEquals(128, ConsoleLink.MAX_DISTANCE);
        assertEquals(ConsoleLink.Result.LINKED, link(1, 0, 0));
        assertEquals(ConsoleLink.Result.LINKED, link(33, 0, 0)); // beyond the old 32-block range
        assertEquals(ConsoleLink.Result.LINKED, link(128, 0, 0));
        assertEquals(ConsoleLink.Result.LINKED, link(0, -128, 0));
        assertEquals(ConsoleLink.Result.LINKED, link(0, 0, -128));
        assertEquals(ConsoleLink.Result.LINKED, link(72, 72, 72)); // 124.7
        assertEquals(128, ConsoleLink.distance(0, 0, -128));
    }

    @Test
    void refusesBeyond128Blocks() {
        assertEquals(ConsoleLink.Result.TOO_FAR, link(129, 0, 0));
        assertEquals(ConsoleLink.Result.TOO_FAR, link(0, 0, -129));
        assertEquals(ConsoleLink.Result.TOO_FAR, link(128, 1, 0));
        assertEquals(ConsoleLink.Result.TOO_FAR, link(91, 0, 91)); // 128.7: Euclidean, not per-axis
        assertEquals(ConsoleLink.Result.TOO_FAR, link(30000000, 0, 30000000)); // no overflow
    }

    @Test
    void refusesCrossDimensionAndMissingSelectionOrStrongback() throws Exception {
        assertEquals(ConsoleLink.Result.OTHER_DIMENSION, ConsoleLink.link(true, false, true, true, 0, 0, 1));
        assertEquals(ConsoleLink.Result.OTHER_DIMENSION, ConsoleLink.link(true, false, true, true, 128, 0, 0));
        assertEquals(ConsoleLink.Result.OTHER_DIMENSION, ConsoleLink.link(true, false, false, false, 128, 0, 0));
        assertEquals(ConsoleLink.Result.OTHER_DIMENSION, ConsoleLink.link(true, false, true, true, 129, 0, 0));
        assertEquals(ConsoleLink.Result.NO_SELECTION, ConsoleLink.link(false, false, false, false, 0, 0, 0));
        assertEquals(ConsoleLink.Result.STRONGBACK_MISSING, ConsoleLink.link(true, true, false, false, 0, 0, 1));
        assertEquals(ConsoleLink.Result.STRONGBACK_INCOMPLETE, ConsoleLink.link(true, true, true, false, 0, 0, 1));
        assertEquals(ConsoleLink.Result.STRONGBACK_INCOMPLETE, ConsoleLink.select(false));
        assertEquals(ConsoleLink.Result.SELECTED, ConsoleLink.select(true));
        assertTrue(src("falcon/WrenchLinkEvents.java").contains("boolean sameDimension = has && selection.dimension().equals(level.dimension());"));
        assertTrue(src("falcon/ConsoleIndex.java").contains("double max = (double) ConsoleLink.MAX_DISTANCE * ConsoleLink.MAX_DISTANCE;"));
        for (ConsoleLink.Result r : ConsoleLink.Result.values()) {
            assertTrue(r.key.startsWith("message.spacexworks.wrench."), r.name());
        }
    }

    @Test
    void nbtRoundTrip() throws Exception {
        ConsoleLink.Link a = new ConsoleLink.Link();
        a.set(-160, -59, 209);
        ConsoleLink.Link b = new ConsoleLink.Link();
        b.decode(a.encode());
        assertTrue(b.present());
        assertEquals(-160, b.x());
        assertEquals(-59, b.y());
        assertEquals(209, b.z());
        b.decode(null);
        assertFalse(b.present(), "no tag = unlinked");
        String be = src("falcon/LaunchConsoleBlockEntity.java");
        assertTrue(be.contains("tag.putIntArray(\"LinkedStrongback\", link.encode());"));
        assertTrue(be.contains("link.decode(tag.contains(\"LinkedStrongback\") ? tag.getIntArray(\"LinkedStrongback\") : null);"));
    }

    @Test
    void relinkReplaces() throws Exception {
        ConsoleLink.Link link = new ConsoleLink.Link();
        link.set(1, 2, 3);
        link.set(4, 5, 6);
        assertArrayEquals(new int[] {4, 5, 6}, link.encode());
        assertTrue(src("falcon/LaunchConsoleBlockEntity.java").contains("link.set(base.getX(), base.getY(), base.getZ());"));
    }

    @Test
    void brokenStrongbackClearsUnloadedKeeps() throws Exception {
        ConsoleLink.Link link = new ConsoleLink.Link();
        link.set(1, 2, 3);
        assertTrue(link.check(true, true));
        assertFalse(link.check(false, false), "unloaded: unusable for now");
        assertTrue(link.present(), "unloaded keeps the link");
        assertFalse(link.check(true, false), "broken strongback");
        assertFalse(link.present(), "broken strongback clears the link");
        assertFalse(link.check(true, true), "stays unlinked");
        String be = src("falcon/LaunchConsoleBlockEntity.java");
        assertTrue(be.contains("boolean usable = link.check(loaded, isBase);"), "validated on every lookup");
        assertTrue(be.contains("flags |= 32768;"), "GUI linked flag");
        assertTrue(src("client/LaunchConsoleScreen.java").contains("screen.spacexworks.console.not_linked"));
        assertTrue(Files.readString(Path.of("src/main/resources/assets/spacexworks/lang/en_us.json"))
                .contains("\"screen.spacexworks.console.not_linked\": \"Not linked\""));
    }

    @Test
    void wrenchTagContainsOurWrenchAndHandlerCancelsAtHighestPriority() throws Exception {
        String tag = Files.readString(Path.of("src/main/resources/data/c/tags/item/tools/wrench.json"));
        assertTrue(tag.contains("\"spacexworks:wrench\""));
        assertTrue(src("registry/ModTags.java").contains("ResourceLocation.fromNamespaceAndPath(\"c\", \"tools/wrench\")"));
        String main = src("SpaceXWorks.java");
        assertTrue(main.contains("EventPriority.HIGHEST,\n                com.chazweimer.spacexworks.falcon.WrenchLinkEvents::onRightClickBlock"));
        String ev = src("falcon/WrenchLinkEvents.java");
        assertTrue(ev.contains("event.setCanceled(true);"));
        assertTrue(ev.contains("event.setCancellationResult(InteractionResult.SUCCESS);"));
        assertTrue(ev.contains("!stack.is(ModTags.WRENCHES) || player.isShiftKeyDown()"), "sneak + wrench unchanged");
        assertTrue(ev.contains("stack.remove(ModComponents.STRONGBACK_SELECTION.get());"), "selection cleared after link");
        assertTrue(src("registry/ModComponents.java").contains("registerComponentType(\"strongback_selection\""));
    }
}
