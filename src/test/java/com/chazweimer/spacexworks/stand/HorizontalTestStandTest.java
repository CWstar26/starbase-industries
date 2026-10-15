package com.chazweimer.spacexworks.stand;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** A5: the horizontal stand shares the vertical stand's locked test rules; only its layout and plume differ. */
class HorizontalTestStandTest {
    private static String source(String name) throws java.io.IOException {
        return java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/com/chazweimer/spacexworks/stand/" + name + ".java"));
    }

    /** Minecraft classes are not on the unit-test classpath, so the structure is checked from the source. */
    @Test
    void horizontalStandIsTheVerticalStandLogicWithNoOverrides() throws Exception {
        String be = source("HorizontalTestStandBlockEntity");
        assertTrue(be.contains("class HorizontalTestStandBlockEntity extends TestStandBlockEntity"));
        // Its body is only the constructor: tanks, slots, start check, draw, roll and explosion all come from the shared class.
        String body = be.substring(be.indexOf('{', be.indexOf("class ")) + 1, be.lastIndexOf('}')).trim();
        assertTrue(body.matches("(?s)public HorizontalTestStandBlockEntity\\(BlockPos pos, BlockState state\\) \\{\\s*"
                + "super\\(ModMerlin\\.HORIZONTAL_TEST_STAND_BE\\.get\\(\\), pos, state\\);\\s*\\}"), body);
        assertFalse(be.contains("@Override"));
        String block = source("HorizontalTestStandBlock");
        assertTrue(block.contains("class HorizontalTestStandBlock extends TestStandBlock"));
        assertTrue(block.contains("new HorizontalTestStandBlockEntity("));
        assertTrue(block.contains(".noOcclusion()"));
        assertFalse(block.contains("getShape") || block.contains("getCollisionShape"), "hitbox must stay the block's own cube");
    }

    @Test
    void sharedLockedNumbers() {
        assertEquals(10_000, StandFluids.LOX_CAPACITY);
        assertEquals(6_500, StandFluids.RP1_CAPACITY);
        assertEquals(267, TestProgram.PROPELLANT_MB_PER_SECOND);
        assertEquals(62, TestProgram.LOX_PERCENT);
        assertEquals(12, TestStandBlockEntity.EXPLOSION_PERCENT);
        assertEquals(30, TestProgram.ROLL_MIN_SECONDS);
    }

    @Test
    void fullRunAmountIsNeededToStart() {
        int acceptance = TestProgram.propellantFor(30, 100, 100); // 8,010 mB
        int lox = TestProgram.loxPart(acceptance);
        int rp1 = TestProgram.rp1Part(acceptance);
        assertEquals(acceptance, lox + rp1);
        assertNotNull(PropellantDraw.plan(acceptance, lox, rp1));
        assertNull(PropellantDraw.plan(acceptance, lox - 1, rp1));
        assertNull(PropellantDraw.plan(acceptance, lox, rp1 - 1));
        assertNull(PropellantDraw.plan(acceptance, Long.MAX_VALUE, 0)); // no substitution between fluids
        // The longest full-throttle run (60 s, 16,020 mB) fits the stand's own 10,000 / 6,500 mB tanks.
        int longest = TestProgram.propellantFor(60, 100, 100);
        assertEquals(16_020, longest);
        assertNotNull(PropellantDraw.plan(longest, StandFluids.LOX_CAPACITY, StandFluids.RP1_CAPACITY));
    }

    @Test
    void rollOnlyOnThirtySecondsOrMore() {
        assertFalse(TestProgram.appliesRoll(TestProgram.Preset.IGNITION.seconds));
        assertFalse(TestProgram.appliesRoll(TestProgram.Preset.SWEEP.seconds));
        assertTrue(TestProgram.appliesRoll(TestProgram.Preset.ACCEPTANCE.seconds));
    }

    @Test
    void plumeScalesWithThrottleAndPointsOutTheNozzleSide() {
        assertEquals(0.6, PlumeShape.scale(40), 1e-12);
        assertEquals(1.0, PlumeShape.scale(100), 1e-12);
        assertEquals(0.8, PlumeShape.scale(70), 1e-12);
        assertEquals(0.6, PlumeShape.scale(5), 1e-12); // clamped to the controller's range
        for (int t = 0; t < 400; t++) {
            double len = PlumeShape.length(100, t * 0.37);
            assertTrue(len >= 2.5 * 0.95 - 1e-9 && len <= 2.5 * 1.05 + 1e-9, "length " + len);
        }
        assertTrue(PlumeShape.halfWidthAtEnd(100) > PlumeShape.halfWidthAtNozzle(100));
        // Clipped: from the nozzle exit (-8 px) to the deflector face (-13 px), never through the wall.
        assertEquals(5.0 / 16.0, PlumeShape.deflectorGap(), 1e-12);
        for (int throttle = 40; throttle <= 100; throttle += 10) {
            for (int t = 0; t < 50; t++) {
                double len = PlumeShape.clippedLength(throttle, t * 0.91);
                assertTrue(len > 0 && len <= PlumeShape.deflectorGap() + 1e-12);
                assertTrue(PlumeShape.NOZZLE_Z - len >= PlumeShape.DEFLECTOR_Z - 1e-12);
                double w = PlumeShape.halfWidthAtClip(throttle, t * 0.91);
                assertTrue(w >= PlumeShape.halfWidthAtNozzle(throttle) && w <= PlumeShape.halfWidthAtEnd(throttle));
            }
        }
        // Direction.toYRot: south 0, west 90, north 180, east 270; the model and plume are authored nozzle-north.
        assertEquals(0.0F, PlumeShape.yRotation(180.0F));
        assertEquals(180.0F, PlumeShape.yRotation(0.0F));
        assertEquals(90.0F, PlumeShape.yRotation(90.0F));   // rotY(+90) turns -Z into -X: west
        assertEquals(-90.0F, PlumeShape.yRotation(270.0F)); // rotY(-90) turns -Z into +X: east
    }

    @Test
    void deflectorZMatchesTheStandModelsDeflectorFace() throws Exception {
        String model = java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/resources/assets/spacexworks/models/block/horizontal_test_stand.json")).replaceAll("\\s", "");
        assertTrue(model.contains("\"to\":[24,22,-13]"), "deflector's engine-side face at z -13 px");
        assertEquals(-13.0 / 16.0, PlumeShape.DEFLECTOR_Z, 1e-12);
    }

    @Test
    void splashSitsOnTheDeflectorFaceAndScalesWithThrottle() {
        assertEquals(-13.0 / 16.0 + 0.01, PlumeShape.SPLASH_Z, 1e-12);
        assertTrue(PlumeShape.SPLASH_Z > PlumeShape.DEFLECTOR_Z, "offset toward the engine");
        assertEquals(0.5, PlumeShape.SPLASH_CENTRE_X, 1e-12);
        assertEquals(2.0 / 16.0, PlumeShape.SPLASH_BOTTOM_Y, 1e-12);
        assertEquals(0.9, PlumeShape.splashSize(40), 1e-12);
        assertEquals(1.5, PlumeShape.splashSize(100), 1e-12);
        assertTrue(PlumeShape.SPLASH_BOTTOM_Y + PlumeShape.splashSize(100) <= 2.0, "inside the render box");
    }
}
