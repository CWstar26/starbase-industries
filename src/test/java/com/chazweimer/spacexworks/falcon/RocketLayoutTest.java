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
}
