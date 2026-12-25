package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class StenciledPlateModelTest {
    /** Every side's paint has a tint number of its own, and none the one a broken block's bits ask for. */
    @Test
    void aSidesTintNumberIsItsOwn() {
        for (Direction side : Direction.values()) {
            assertNotEquals(0, StenciledPlateModel.tint(side));
            assertEquals(side, StenciledPlateModel.tinted(StenciledPlateModel.tint(side)));
        }
        assertNull(StenciledPlateModel.tinted(-1));
        assertNull(StenciledPlateModel.tinted(0));
        assertNull(StenciledPlateModel.tinted(7));
    }
}
