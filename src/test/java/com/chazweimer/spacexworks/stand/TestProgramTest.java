package com.chazweimer.spacexworks.stand;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TestProgramTest {
    @Test
    void presetsMatchLockedValues() {
        assertEquals(10, TestProgram.Preset.IGNITION.seconds);
        assertEquals(100, TestProgram.Preset.IGNITION.throttleEnd);
        assertEquals(30, TestProgram.Preset.ACCEPTANCE.seconds);
        assertEquals(100, TestProgram.Preset.ACCEPTANCE.throttleStart);
        assertEquals(20, TestProgram.Preset.SWEEP.seconds);
        assertEquals(60, TestProgram.Preset.SWEEP.throttleStart);
        assertEquals(100, TestProgram.Preset.SWEEP.throttleEnd);
    }

    @Test
    void customRangesClamp() {
        assertEquals(5, TestProgram.clampDuration(1));
        assertEquals(60, TestProgram.clampDuration(90));
        assertEquals(40, TestProgram.clampThrottle(10));
        assertEquals(100, TestProgram.clampThrottle(120));
    }

    @Test
    void slidersMapEndsAndRoundTrip() {
        int range = 118 - 6;
        assertEquals(5, TestProgram.sliderValue(5, 60, 0, range));
        assertEquals(60, TestProgram.sliderValue(5, 60, range, range));
        assertEquals(40, TestProgram.sliderValue(40, 100, -20, range));
        for (int v = 40; v <= 100; v++) {
            assertEquals(v, TestProgram.sliderValue(40, 100, TestProgram.sliderPos(40, 100, v, range), range));
        }
    }
}
