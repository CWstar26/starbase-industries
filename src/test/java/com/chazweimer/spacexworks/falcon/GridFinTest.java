package com.chazweimer.spacexworks.falcon;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.chazweimer.spacexworks.client.GridFinRenderer;
import org.junit.jupiter.api.Test;

class GridFinTest {
    @Test
    void lockedFinCountAndAngles() {
        assertEquals(4, FalconAscentEntity.GRID_FIN_COUNT);
        assertEquals(0.0F, FalconAscentEntity.FIN_FOLDED);
        assertEquals(90.0F, FalconAscentEntity.FIN_OPEN);
    }

    @Test
    void hingePivotIsOneConstant() {
        assertEquals(0.5F, GridFinRenderer.PIVOT_X);
        assertEquals(0.875F, GridFinRenderer.PIVOT_Y);
        assertEquals(0.0F, GridFinRenderer.PIVOT_Z);
    }
}
