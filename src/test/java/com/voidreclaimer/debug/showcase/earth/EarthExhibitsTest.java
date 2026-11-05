package com.voidreclaimer.debug.showcase.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.earth.RuinedEarthChunkGenerator;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import org.junit.jupiter.api.Test;

/** The pure parts of the Earth wing: where the Spire goes, and the ground an Earth exhibit puts back. */
class EarthExhibitsTest {
    @Test
    void theSpireStandsInSectorNineWhileItIsRuined() {
        assertEquals(9, SpireExhibit.sector(SectorMap.NONE));
        assertEquals(9, SpireExhibit.sector(SectorMap.NONE.with(10)));
    }

    @Test
    void theSpireMovesToTheFirstRuinedSectorOnceNineIsHealed() {
        assertEquals(0, SpireExhibit.sector(SectorMap.NONE.with(9)));
        assertEquals(2, SpireExhibit.sector(SectorMap.NONE.with(9).with(0).with(1)));
        SectorMap all = SectorMap.NONE;
        for (int sector = 0; sector < Sectors.COUNT; sector++) {
            all = all.with(sector);
        }
        assertEquals(9, SpireExhibit.sector(all), "a planet with nothing left to heal keeps sector 9");
    }

    @Test
    void theSpireStandsInTheMiddleOfItsSector() {
        var centre = SpireExhibit.centre(9, 65);
        assertEquals(9, Sectors.at(centre.getX(), centre.getZ()));
        assertEquals(Sectors.minX(9) + Sectors.SIZE / 2, centre.getX());
        assertEquals(Sectors.minZ(9) + Sectors.SIZE / 2, centre.getZ());
    }

    @Test
    void theGroundIsStoneUnderSlagAsTheGeneratorMakesIt() {
        int top = 70;
        assertEquals(EarthGround.Layer.AIR, EarthGround.layer(top + 1, top));
        for (int depth = 0; depth < RuinedEarthChunkGenerator.SLAG_DEPTH; depth++) {
            assertEquals(EarthGround.Layer.SLAG, EarthGround.layer(top - depth, top));
        }
        assertEquals(EarthGround.Layer.STONE, EarthGround.layer(top - RuinedEarthChunkGenerator.SLAG_DEPTH, top));
    }
}
