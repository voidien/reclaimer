package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.voidreclaimer.api.ship.ShipSample;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.junit.jupiter.api.Test;

/** How a watch takes a ship's history in ({@link ShipWatch#add}): every tick once, in order, however the reads fall. */
class ShipWatchTest {
    private static ShipSample at(long tick) {
        return new ShipSample(tick, Vec3.ZERO, new Quaterniond(), new Vec3(0, tick, 0), Vec3.ZERO, Vec3.ZERO);
    }

    private static List<ShipSample> kept(long from, long to) {
        List<ShipSample> kept = new ArrayList<>();
        for (long tick = from; tick <= to; tick++) {
            kept.add(at(tick));
        }
        return kept;
    }

    private static List<Long> ticks(List<ShipSample> samples) {
        return samples.stream().map(ShipSample::tick).toList();
    }

    @Test
    void onlyTicksAfterItsStartAreTaken() {
        List<ShipSample> have = new ArrayList<>();
        assertEquals(3, ShipWatch.add(have, kept(1, 8), 5));
        assertEquals(List.of(6L, 7L, 8L), ticks(have));
    }

    @Test
    void readsThatOverlapAddEachTickOnce() {
        List<ShipSample> have = new ArrayList<>();
        ShipWatch.add(have, kept(1, 8), 5);
        assertEquals(2, ShipWatch.add(have, kept(3, 10), 5), "ticks 9 and 10 are new");
        assertEquals(0, ShipWatch.add(have, kept(3, 10), 5), "the same read again");
        assertEquals(List.of(6L, 7L, 8L, 9L, 10L), ticks(have));
    }

    @Test
    void aWatchOutlastsWhatTheHistoryKeeps() {
        List<ShipSample> have = new ArrayList<>();
        for (long now = 1; now <= 100; now++) {
            ShipWatch.add(have, kept(Math.max(1, now - 39), now), 0);
        }
        assertEquals(100, have.size());
        assertEquals(kept(1, 100), have);
    }

    @Test
    void aTickSampledAgainReplacesItsFirstSample() {
        List<ShipSample> have = new ArrayList<>();
        ShipWatch.add(have, kept(1, 3), 0);
        ShipSample again = new ShipSample(3, Vec3.ZERO, new Quaterniond(), new Vec3(9, 9, 9), Vec3.ZERO, Vec3.ZERO);
        assertEquals(0, ShipWatch.add(have, List.of(at(2), again), 0));
        assertEquals(3, have.size());
        assertSame(again, have.get(2));
    }

    @Test
    void aGapInTheHistoryStaysAGap() {
        List<ShipSample> have = new ArrayList<>();
        ShipWatch.add(have, kept(1, 3), 0);
        ShipWatch.add(have, kept(7, 8), 0);
        assertEquals(List.of(1L, 2L, 3L, 7L, 8L), ticks(have));
    }
}
