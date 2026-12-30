package com.chazweimer.spacexworks.falcon;

import static org.junit.jupiter.api.Assertions.*;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

class RocketLayoutTest {
    private static RocketLayout shipped() throws Exception {
        try (Reader r = Files.newBufferedReader(Path.of("src/main/resources/assets/spacexworks/models/rocket/rocket_layout.json"))) {
            return RocketLayout.parse(r);
        }
    }

    @Test
    void shippedLayoutParsesScaleAndStack() throws Exception {
        RocketLayout l = shipped();
        assertEquals(3.0, l.scale());
        assertEquals(57.0, l.height());
        assertEquals(19.0, l.topUnits(), 1e-9); // 57 blocks / scale 3
        RocketLayout.Part stage1 = l.parts().stream().filter(p -> p.model().endsWith("stage1_segment")).findFirst().orElseThrow();
        assertEquals(12, stage1.ys().size()); // y_from 1 .. y_to 13, repeated per unit
        assertEquals(1.0, stage1.ys().get(0));
        assertEquals(12.0, stage1.ys().get(11));
        RocketLayout.Part fairing = l.parts().stream().filter(p -> p.model().endsWith("fairing_half")).findFirst().orElseThrow();
        assertEquals(1.6, fairing.yScale());
        assertEquals(List.of(0.0, 180.0), fairing.rotationsY());
        assertTrue(l.parts().stream().filter(p -> p.model().endsWith("mvac")).findFirst().orElseThrow().hiddenUnderFairing());
    }

    @Test
    void shippedFinAndLegHinges() throws Exception {
        RocketLayout l = shipped();
        assertEquals(57.0, l.finalHeightBlocks());
        assertEquals("spacexworks:rocket/grid_fin", l.gridFin().model());
        assertEquals(38.625, l.gridFin().hingeY() * l.scale(), 1e-9); // world_pivot_y_blocks
        assertEquals(0.3, l.landingLeg().hingeY() * l.scale(), 1e-9);  // world_pivot_y_blocks
        assertEquals(4, l.landingLeg().count());
        assertEquals(12.0, l.gridFin().yOffset());
        assertArrayEquals(new double[] {0.5, 0.875, 0.0}, l.gridFin().pivot());
        assertEquals(0.0, l.gridFin().angle(0));
        assertEquals(90.0, l.gridFin().angle(1));
        assertEquals(4, l.gridFin().rotationsY().size());
        assertEquals('x', l.landingLeg().axis());
        assertArrayEquals(new double[] {0.5, -0.4, 0.0}, l.landingLeg().pivot());
        assertEquals(-60.0, l.landingLeg().angle(0.5), 1e-9);
        assertEquals(-120.0, l.landingLeg().angle(2.0), 1e-9); // clamped
    }

    @Test
    void unknownFieldsIgnoredAndMissingFieldsDefault() {
        RocketLayout l = RocketLayout.parse("""
                {"scale":2,"brand_new":{"x":1},"parts":[{"model":"a:b","y":4,"colour":"red"},{"y":1},{"model":"a:c"}],
                 "landing_leg":{"model":"a:leg","deployed":-90,"future":[1,2]}}""");
        assertEquals(2.0, l.scale());
        assertEquals(2, l.parts().size()); // part without model skipped
        RocketLayout.Part a = l.parts().get(0);
        assertEquals(List.of(4.0), a.ys());
        assertEquals(List.of(0.0), a.rotationsY());
        assertEquals(1.0, a.yScale());
        assertEquals(List.of(0.0), l.parts().get(1).ys());
        assertNull(l.gridFin());
        assertEquals(-45.0, l.landingLeg().angle(0.5), 1e-9);
        assertArrayEquals(new double[3], l.landingLeg().pivot());
    }

    @Test
    void placeholderSizeComesFromLayout() {
        RocketLayout l = RocketLayout.parse("""
                {"parts":[{"model":"a:b","y":0,"y_scale":2},{"model":"a:c","y":0,"size":[0.5,3,0.5]}]}""");
        assertArrayEquals(new double[] {1.0, 2.0, 1.0}, l.parts().get(0).size());
        assertArrayEquals(new double[] {0.5, 3.0, 0.5}, l.parts().get(1).size());
        assertEquals(3.0, l.topUnits());
    }

    private static java.util.List<double[]> legCorners() throws Exception {
        try (Reader r = Files.newBufferedReader(Path.of("src/main/resources/assets/spacexworks/models/rocket/landing_leg.json"))) {
            return RocketLayout.modelCorners(com.google.gson.JsonParser.parseReader(r).getAsJsonObject());
        }
    }

    @Test
    void everyLegCopySwingsOutwardFromItsOwnSide() throws Exception {
        RocketLayout.Animated leg = shipped().landingLeg();
        double[] foot = {0.5, 2.0, -0.078}; // middle of the foot element, model-local units
        for (int copy = 0; copy < leg.rotationsY().size(); copy++) {
            double[] stowed = leg.transform(foot, copy, 0.0);
            double[] out = leg.transform(foot, copy, 1.0);
            double rs = Math.hypot(stowed[0] - 0.5, stowed[2] - 0.5);
            double ro = Math.hypot(out[0] - 0.5, out[2] - 0.5);
            assertTrue(ro > rs + 1.5, "copy " + copy + " moves outward");
            // outward along its own side, not along a neighbour's or under the engines
            double[] side = leg.transform(new double[] {0.5, 0.0, 0.0}, copy, 0.0);
            double dot = (out[0] - 0.5) * (side[0] - 0.5) + (out[2] - 0.5) * (side[2] - 0.5);
            assertTrue(dot > 0, "copy " + copy + " deploys on its own side");
            assertTrue(out[1] < 0.0, "foot ends below the base");
        }
        // copies 0 / 90 / 180 / 270 cover north, west, south, east once each
        java.util.Set<String> dirs = new java.util.HashSet<>();
        for (int copy = 0; copy < 4; copy++) {
            double[] o = leg.transform(foot, copy, 1.0);
            dirs.add(Math.abs(o[0] - 0.5) > Math.abs(o[2] - 0.5) ? (o[0] > 0.5 ? "E" : "W") : (o[2] > 0.5 ? "S" : "N"));
        }
        assertEquals(java.util.Set.of("N", "E", "S", "W"), dirs);
    }

    @Test
    void landedLiftPutsFeetOnTheGround() throws Exception {
        RocketLayout l = shipped();
        java.util.List<double[]> corners = legCorners();
        double lift = l.landedLiftBlocks(corners);
        // after lifting, the lowest deployed corner sits exactly at ground level
        assertEquals(0.0, l.landingLeg().lowestY(corners, 1.0) * l.scale() + lift, 1e-9);
        assertEquals(3.706, lift, 0.01); // foot corner y 32 px, z -2.5 px about pivot y -0.4 at -120 deg, x3
        assertTrue(l.landedLiftBlocks(java.util.List.of()) > 0.0); // px_range fallback still lifts
    }

    @Test
    void landedBoosterIsEngineSectionStageOneAndInterstage() throws Exception {
        java.util.List<String> models = shipped().landedParts().stream().map(RocketLayout.Part::model).toList();
        assertEquals(java.util.List.of("spacexworks:rocket/engine_section", "spacexworks:rocket/stage1_segment",
                "spacexworks:rocket/interstage"), models);
        RocketLayout explicit = RocketLayout.parse("""
                {"parts":[{"model":"a:b","y":0},{"model":"a:mv","y":2,"hidden_under_fairing":true},{"model":"a:c","y":3,"landed":true}]}""");
        assertEquals(java.util.List.of("a:b", "a:c"), explicit.landedParts().stream().map(RocketLayout.Part::model).toList());
    }

    @Test
    void flightLiftRampsToTheLandedLift() throws Exception {
        RocketLayout l = shipped();
        java.util.List<double[]> corners = legCorners();
        assertEquals(0.0, l.liftAtBlocks(corners, 0.0), 1e-12);
        assertEquals(l.landedLiftBlocks(corners) / 2.0, l.liftAtBlocks(corners, 0.5), 1e-9);
        assertEquals(l.landedLiftBlocks(corners), l.liftAtBlocks(corners, 1.0), 1e-12);
        assertEquals(l.landedLiftBlocks(corners), l.liftAtBlocks(corners, 3.0), 1e-12); // clamped
    }

    @Test
    void fairingHalfMeetsCenterSeamAndTapersInward() throws Exception {
        com.google.gson.JsonObject model;
        try (Reader r = Files.newBufferedReader(Path.of("src/main/resources/assets/spacexworks/models/rocket/fairing_half.json"))) {
            model = com.google.gson.JsonParser.parseReader(r).getAsJsonObject();
        }
        com.google.gson.JsonArray elements = model.getAsJsonArray("elements");
        assertEquals(3, elements.size());
        double prevFromZ = -1.0;
        for (com.google.gson.JsonElement el : elements) {
            com.google.gson.JsonArray from = el.getAsJsonObject().getAsJsonArray("from");
            com.google.gson.JsonArray to = el.getAsJsonObject().getAsJsonArray("to");
            assertEquals(8.0, to.get(2).getAsDouble(), 1e-9, "fairing half must meet center seam at z=8");
            double fromZ = from.get(2).getAsDouble();
            assertEquals(from.get(0).getAsDouble(), fromZ, 1e-9, "north taper must match east/west taper");
            assertTrue(fromZ > prevFromZ, "higher fairing sections must taper inward toward z=8");
            prevFromZ = fromZ;
        }
    }
}
