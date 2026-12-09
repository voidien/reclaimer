package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class WreckLightsTest {
    private static final int SEEDS = 40_000;

    /** A 5 x 3 x 3 block of hull with its middle row hollow. */
    private static List<BlockPos> hull() {
        List<BlockPos> blocks = new ArrayList<>();
        for (int x = 0; x < 5; x++) {
            for (int y = 0; y < 3; y++) {
                for (int z = 0; z < 3; z++) {
                    if (y != 1 || z != 1) {
                        blocks.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        return blocks;
    }

    @Test
    void aboutTheShareOfWrecksKeepLights() {
        int lit = 0;
        for (long seed = 0; seed < SEEDS; seed++) {
            lit += WreckLights.lit(seed * 0x9E37_79B9_7F4AL, 0.25) ? 1 : 0;
        }
        assertEquals(0.25, lit / (double) SEEDS, 0.01, lit + " of " + SEEDS);
    }

    @Test
    void noShareLightsNoneAndAWholeShareLightsAll() {
        for (long seed = 0; seed < 2_000; seed++) {
            assertFalse(WreckLights.lit(seed, 0.0));
            assertTrue(WreckLights.lit(seed, 1.0));
        }
    }

    @Test
    void lightsHangInEmptyCellsAgainstTheHullTwoToFiveOfThem() {
        List<BlockPos> solid = hull();
        Set<BlockPos> taken = new HashSet<>(solid);
        BlockPos inside = new BlockPos(2, 1, 1);
        taken.add(inside); // a template's air: written, so no light goes there
        Set<Integer> counts = new HashSet<>();
        Set<Integer> kinds = new HashSet<>();
        for (long seed = 0; seed < 500; seed++) {
            List<WreckLights.Light> lights = WreckLights.place(seed, solid, taken);
            counts.add(lights.size());
            Set<BlockPos> seen = new HashSet<>();
            for (WreckLights.Light light : lights) {
                assertFalse(taken.contains(light.at()), "a light on a written cell at " + light.at());
                assertTrue(seen.add(light.at()), "two lights at " + light.at());
                assertTrue(Direction.stream().anyMatch(side -> taken.contains(light.at().relative(side)) && !light.at().relative(side).equals(inside)),
                        "a light at " + light.at() + " touches no hull");
                kinds.add(light.kind());
            }
        }
        assertEquals(Set.of(2, 3, 4, 5), counts);
        assertEquals(Set.of(0, 1, 2), kinds);
    }

    @Test
    void theSameWreckGetsTheSameLights() {
        List<BlockPos> solid = hull();
        assertEquals(WreckLights.place(77L, solid, new HashSet<>(solid)), WreckLights.place(77L, solid, new HashSet<>(solid)));
    }

    @Test
    void aWreckWithNoRoomBesideItGetsNoLights() {
        assertEquals(List.of(), WreckLights.place(5L, List.of(), Set.of()));
    }
}
