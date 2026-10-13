package com.chazweimer.spacexworks.propellant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PropellantLoadTest {
    @Test
    void publishedMassesStayInsideTheSpecBand() {
        int lox = PropellantLoad.STAGE1_LOX_KG + PropellantLoad.STAGE2_LOX_KG;
        int rp1 = PropellantLoad.STAGE1_RP1_KG + PropellantLoad.STAGE2_RP1_KG;
        double ratio = lox / (double) rp1;
        assertTrue(ratio >= 2.3 && ratio <= 2.4, "ratio was " + ratio);
        assertEquals(362_600, lox);
        assertEquals(155_800, rp1);
    }

    @Test
    void volumeSplitSumsToTheFullFalcon9Load() {
        assertEquals(235_029, PropellantLoad.STAGE1_LOX_MB);
        assertEquals(142_266, PropellantLoad.STAGE1_RP1_MB);
        assertEquals(61_497, PropellantLoad.STAGE2_LOX_MB);
        assertEquals(37_208, PropellantLoad.STAGE2_RP1_MB);
        assertEquals(296_526, PropellantLoad.loxMb());
        assertEquals(179_474, PropellantLoad.rp1Mb());
        assertEquals(377_295, PropellantLoad.stage1Mb());
        assertEquals(98_705, PropellantLoad.stage2Mb());
        assertEquals(PropellantLoad.TOTAL_MB, PropellantLoad.loxMb() + PropellantLoad.rp1Mb());
        assertEquals(476_000, PropellantLoad.TOTAL_MB);
    }

    @Test
    void tierYieldAndMultiplierStayOnTheLockedValues() {
        assertEquals(85, PropellantTier.EARLY.yieldPercent());
        assertEquals(95, PropellantTier.MID.yieldPercent());
        assertEquals(100, PropellantTier.LATE.yieldPercent());
        assertEquals(1_000, PropellantTier.EARLY.multiplierThousandths());
        assertEquals(1_120, PropellantTier.MID.multiplierThousandths());
        assertEquals(1_220, PropellantTier.LATE.multiplierThousandths());
        assertEquals("1.00", PropellantTier.EARLY.multiplierText());
        assertEquals("1.12", PropellantTier.MID.multiplierText());
        assertEquals("1.22", PropellantTier.LATE.multiplierText());
    }
}
