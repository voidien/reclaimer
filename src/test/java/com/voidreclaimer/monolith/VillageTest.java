package com.voidreclaimer.monolith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class VillageTest {
    private static final ResourceLocation DESIGN = ResourceLocation.fromNamespaceAndPath("test", "hut");

    private static Village.House house(boolean finished) {
        return new Village.House(BlockPos.ZERO, DESIGN, 0, finished);
    }

    @Test
    void onlyAnUnfinishedHouseIsBeingBuilt() {
        assertFalse(Village.NONE.building().isPresent());
        Village village = Village.NONE.with(house(true)).with(house(false));
        assertEquals(1, village.building().getAsInt());
        assertEquals(1, village.finished());
    }

    @Test
    void arrivalsAndReplacementsAreKeptThroughAHouseBeingAdded() {
        Village village = Village.NONE.arrived().replacingAt(100L).with(house(true)).withHouse(0, house(true)).nextAt(5L);
        assertEquals(1, village.arrivals());
        assertEquals(100L, village.replaceAt());
    }

    @Test
    void aHouseCanGoBackToBeingBuilt() {
        Village village = Village.NONE.with(house(true)).withHouse(0, house(false));
        assertTrue(village.building().isPresent());
        assertEquals(0, village.finished());
    }
}
