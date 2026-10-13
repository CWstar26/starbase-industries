package com.chazweimer.spacexworks.falcon;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FlightTimelineTest {
    @Test
    void defaultsMatchQuestion14() {
        assertEquals(72, FlightTimeline.MAX_Q);
        assertEquals(157, FlightTimeline.MECO);
        assertEquals(160, FlightTimeline.STAGE_SEP);
        assertEquals(165, FlightTimeline.BOOSTBACK_START);
        assertEquals(390, FlightTimeline.ENTRY_BURN);
        assertEquals(480, FlightTimeline.LANDING_BURN_VISIBLE);
    }

    @Test
    void milestonesInOrderAndMecoBeforeSeparation() {
        FlightTimeline.Milestone[] all = FlightTimeline.Milestone.values();
        for (int i = 1; i < all.length; i++) {
            assertTrue(all[i].seconds > all[i - 1].seconds);
        }
        assertTrue(FlightTimeline.STAGE_SEP - FlightTimeline.MECO >= 2 && FlightTimeline.STAGE_SEP - FlightTimeline.MECO <= 5);
        assertEquals(FlightTimeline.Milestone.LANDING_BURN, all[all.length - 1]);
    }

    @Test
    void reachedCountBoundaries() {
        assertEquals(0, FlightTimeline.reachedCount(72 * 20 - 1));
        assertEquals(1, FlightTimeline.reachedCount(72 * 20));
        assertEquals(5, FlightTimeline.reachedCount(480 * 20 - 1));
        assertEquals(6, FlightTimeline.reachedCount(480 * 20));
    }

    @Test
    void realTimeTakesEightMinutes() {
        long t = 0;
        int ticks = 0;
        while (FlightTimeline.reachedCount(t) < 6) {
            t = FlightTimeline.advance(t, 1, 1);
            ticks++;
        }
        assertEquals(480 * 20, ticks);
    }

    @Test
    void speedUpChangesClockNotTimes() {
        long t = 0;
        int ticks = 0;
        while (FlightTimeline.reachedCount(t) < 6) {
            t = FlightTimeline.advance(t, 1, 60);
            ticks++;
        }
        assertEquals(160, ticks);
        assertEquals(480, FlightTimeline.LANDING_BURN_VISIBLE);
        assertEquals(120, FlightTimeline.clampScale(9999));
        assertEquals(1, FlightTimeline.clampScale(0));
    }

    @Test
    void unloadedGapIsCaughtUp() {
        assertEquals(1000 + 6000, FlightTimeline.advance(1000, 6000, 1));
        assertEquals(1000, FlightTimeline.advance(1000, -5, 1));
    }

    @Test
    void landingBurnStopsAtSpot() {
        assertEquals(64.0, FlightTimeline.landingHeight(0), 1e-9);
        assertEquals(0.0, FlightTimeline.landingHeight(FlightTimeline.LANDING_BURN_TICKS), 1e-9);
        double prev = 65;
        for (int a = 0; a <= FlightTimeline.LANDING_BURN_TICKS; a++) {
            double h = FlightTimeline.landingHeight(a);
            assertTrue(h <= prev);
            prev = h;
        }
    }

    @Test
    void clockLabel() {
        assertEquals("T+8:00", FlightTimeline.clock(480));
        assertEquals("T+1:12", FlightTimeline.clock(72));
    }

    @org.junit.jupiter.api.Test
    void legsDeployOverTheLastTwoSecondsOfTheSixSecondBurn() {
        org.junit.jupiter.api.Assertions.assertEquals(120, FlightTimeline.LANDING_BURN_TICKS);
        org.junit.jupiter.api.Assertions.assertEquals(40, FlightTimeline.LEG_DEPLOY_TICKS);
        org.junit.jupiter.api.Assertions.assertEquals(0.0F, FlightTimeline.legDeploy(0));
        org.junit.jupiter.api.Assertions.assertEquals(0.0F, FlightTimeline.legDeploy(80));
        org.junit.jupiter.api.Assertions.assertEquals(0.5F, FlightTimeline.legDeploy(100), 1e-6);
        org.junit.jupiter.api.Assertions.assertEquals(1.0F, FlightTimeline.legDeploy(120));
        org.junit.jupiter.api.Assertions.assertEquals(1.0F, FlightTimeline.legDeploy(999));
    }

    @org.junit.jupiter.api.Test
    void legAngleInterpolatesZeroToMinus120() {
        org.junit.jupiter.api.Assertions.assertEquals(0.0F, FlightTimeline.legAngle(0, 0, 0.5F), 1e-6);
        org.junit.jupiter.api.Assertions.assertEquals(-120.0F, FlightTimeline.legAngle(1, 1, 0.0F), 1e-6);
        org.junit.jupiter.api.Assertions.assertEquals(-60.0F, FlightTimeline.legAngle(0.25F, 0.75F, 0.5F), 1e-4);
        org.junit.jupiter.api.Assertions.assertEquals(-30.0F, FlightTimeline.legAngle(0.25F, 0.75F, 0.0F), 1e-4);
    }
}
