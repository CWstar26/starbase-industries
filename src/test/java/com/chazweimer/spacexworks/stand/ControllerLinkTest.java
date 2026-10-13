package com.chazweimer.spacexworks.stand;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ControllerLinkTest {
    @Test
    void within64BlocksIsAllowed() {
        assertTrue(ControllerLink.inRange(0, 0, 0, 64, 0, 0));
        assertTrue(ControllerLink.inRange(10, 64, 10, 10, 64, 10));
        assertTrue(ControllerLink.inRange(0, 0, 0, 36, 36, 36)); // ~62.4
    }

    @Test
    void beyond64BlocksIsRefused() {
        assertFalse(ControllerLink.inRange(0, 0, 0, 65, 0, 0));
        assertFalse(ControllerLink.inRange(0, 0, 0, 46, 0, 46)); // ~65.05
        assertFalse(ControllerLink.inRange(0, -60, 0, 1000, -60, 0));
    }
}
