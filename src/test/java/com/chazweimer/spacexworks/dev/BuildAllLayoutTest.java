package com.chazweimer.spacexworks.dev;

import com.chazweimer.spacexworks.falcon.LaunchStructure;
import com.chazweimer.spacexworks.gigabay.GigaBayMath;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** /spacexworks_test buildall: the layout reuses the locked structures, nothing overlaps, everything is in front. */
class BuildAllLayoutTest {
    private static final List<BuildAllLayout.Placement> ALL = BuildAllLayout.placements();

    private static long count(BuildAllLayout.Kind k) {
        return ALL.stream().filter(p -> p.kind() == k).count();
    }

    @Test
    void gigaBayIsTheLockedFormedShell() {
        int w = GigaBayMath.WIDTH, h = GigaBayMath.HEIGHT;
        long shell = (long) w * w * h - (long) (w - 2) * (w - 2) * (h - 2);
        long bay = ALL.stream().filter(p -> p.kind().name().startsWith("BAY_")).count();
        assertEquals(shell, bay, "every non-inside block of the 9x9x18 bay, inside left hollow");
        assertEquals(1, count(BuildAllLayout.Kind.BAY_CONTROLLER));
        assertEquals(1, count(BuildAllLayout.Kind.BAY_ENERGY_PORT));
        assertEquals(1, count(BuildAllLayout.Kind.BAY_ITEM_PORT));
        assertEquals(1, count(BuildAllLayout.Kind.BAY_FLUID_PORT));
        for (BuildAllLayout.Placement p : ALL) {
            if (!p.kind().name().startsWith("BAY_")) continue;
            var zone = GigaBayMath.classify(p.right() - BuildAllLayout.BAY_R0, p.up(), p.forward() - BuildAllLayout.FRONT);
            switch (p.kind()) {
                case BAY_FRAME -> assertEquals(GigaBayMath.Zone.EDGE, zone);
                case BAY_CASING -> assertNotEquals(GigaBayMath.Zone.EDGE, zone);
                default -> {
                    assertEquals(GigaBayMath.Zone.WALL, zone, "controller and ports on wall faces only");
                    assertEquals(BuildAllLayout.FRONT, p.forward(), "on the wall facing the player");
                }
            }
        }
    }

    @Test
    void padAndStrongbackMatchTheLaunchStructure() {
        assertEquals(49, count(BuildAllLayout.Kind.PAD));
        assertEquals(LaunchStructure.STRONGBACK_HEIGHT, count(BuildAllLayout.Kind.STRONGBACK));
        Set<String> pads = new HashSet<>(), strongback = new HashSet<>();
        for (BuildAllLayout.Placement p : ALL) {
            if (p.kind() == BuildAllLayout.Kind.PAD) pads.add(p.right() + "," + p.up() + "," + p.forward());
            if (p.kind() == BuildAllLayout.Kind.STRONGBACK) strongback.add(p.right() + "," + p.up() + "," + p.forward());
        }
        // The vehicle block would sit one above the pad centre; probe the locked structure relative to it.
        int vr = BuildAllLayout.PAD_CENTRE_R, vu = 1, vf = BuildAllLayout.PAD_CENTRE_F;
        LaunchStructure.Probe probe = new LaunchStructure.Probe() {
            @Override public boolean pad(int dx, int dy, int dz) { return pads.contains((vr + dx) + "," + (vu + dy) + "," + (vf + dz)); }
            @Override public boolean strongback(int dx, int dy, int dz) { return strongback.contains((vr + dx) + "," + (vu + dy) + "," + (vf + dz)); }
        };
        // Probe dz = +forward (side index 1 = +z in LaunchStructure.SIDES): the far edge, across the pad from the player.
        assertTrue(LaunchStructure.valid(probe, 1), "full 7x7 pad + 57-tall strongback on the far edge");
        int sbForward = vf + LaunchStructure.STRONGBACK_OFFSET;
        assertEquals(BuildAllLayout.FRONT + LaunchStructure.PAD_SIZE - 1, sbForward, "strongback on the pad's edge row");
        assertEquals(LaunchStructure.ROCKET_RADIUS + 2, sbForward - vf, "1-block gap from the 3x3 rocket");
        for (int i = 0; i < LaunchStructure.UMBILICAL_BLOCKS.length; i++) {
            assertTrue(strongback.contains(vr + "," + (vu + LaunchStructure.armDy(i)) + "," + sbForward), "arm block " + LaunchStructure.UMBILICAL_BLOCKS[i]);
        }
    }

    @Test
    void structuresSitSideBySideInFrontWithoutOverlapping() {
        List<BuildAllLayout.Box> boxes = BuildAllLayout.boxes();
        for (int i = 0; i < boxes.size(); i++) {
            for (int j = i + 1; j < boxes.size(); j++) {
                BuildAllLayout.Box a = boxes.get(i), b = boxes.get(j);
                assertFalse(a.overlaps(b), a.name() + " / " + b.name());
                assertTrue(a.r1() + BuildAllLayout.GAP < b.r0(), a.name() + " left of " + b.name() + " with a gap");
            }
        }
        Set<String> seen = new HashSet<>();
        for (BuildAllLayout.Placement p : ALL) {
            assertTrue(seen.add(p.right() + "," + p.up() + "," + p.forward()), "one block per position");
            assertTrue(p.forward() >= BuildAllLayout.FRONT, "in front of the player");
            assertTrue(p.up() >= 0, "on the ground, nothing dug in");
            assertTrue(boxes.stream().anyMatch(b -> b.contains(p.right(), p.up(), p.forward())), "inside its checked space: " + p);
        }
        assertEquals(1, count(BuildAllLayout.Kind.TEST_STAND));
        assertEquals(1, count(BuildAllLayout.Kind.HORIZONTAL_TEST_STAND));
    }

    @Test
    void commandIsOpAndCreativeOnlyWithTheShortcutPrefix() throws Exception {
        String dev = Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/dev/DevTestCommands.java"));
        assertTrue(dev.contains("Commands.literal(\"spacexworks_test\").requires(s -> s.hasPermission(2))"));
        assertEquals(1, dev.split("Commands.literal\\(\"buildall\"\\)").length - 1, "registered once, no clash");
        String cmd = Files.readString(Path.of("src/main/java/com/chazweimer/spacexworks/dev/BuildAllCommand.java"));
        assertTrue(cmd.contains("player.isCreative()"));
        assertTrue(cmd.contains("buildall refused"));
        String[] parts = cmd.split("Component.literal\\(\"");
        assertTrue(parts.length > 3);
        for (int i = 1; i < parts.length; i++) {
            assertTrue(parts[i].startsWith("TEST SHORTCUT: "), "feedback prefix: " + parts[i].substring(0, Math.min(40, parts[i].length())));
        }
    }
}
