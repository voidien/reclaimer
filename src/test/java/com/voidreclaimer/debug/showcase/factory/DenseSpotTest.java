package com.voidreclaimer.debug.showcase.factory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.dust.DustField;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The showcase's Cloud Siphon spot: dense, the same every time, in the height it is given, and none where no cloud reaches. */
class DenseSpotTest {
    private static final DustField FIELD = new DustField(1234L);
    private static final Vec3 SHOWCASE = new Vec3(-48_000, 600, -48_000);

    @Test
    void findsADenseSpotTheSameEveryTime() {
        Optional<BlockPos> spot = DenseSpot.find(FIELD, SHOWCASE, 3_000, 0.4, -2000, 1980, at -> false);
        assertTrue(spot.isPresent(), "no dense cloud within 3000 of the showcase");
        assertTrue(FIELD.sample(Vec3.atCenterOf(spot.get())).density() >= 0.4, "the spot is thin: " + FIELD.sample(Vec3.atCenterOf(spot.get())));
        assertEquals(spot, DenseSpot.find(new DustField(1234L), SHOWCASE, 3_000, 0.4, -2000, 1980, at -> false));
    }

    @Test
    void keepsAwayFromACloudsMiddleAndWhereItIsKeptOut() {
        BlockPos spot = DenseSpot.find(FIELD, SHOWCASE, 3_000, 0.4, -2000, 1980, at -> false).orElseThrow();
        assertTrue(FIELD.cloudsAround(Vec3.atCenterOf(spot), 0).stream()
                        .allMatch(cloud -> !cloud.contains(Vec3.atCenterOf(spot)) || cloud.center().distanceTo(Vec3.atCenterOf(spot)) >= DenseSpot.MIDDLE_GAP),
                "the spot is in the middle of its cloud, where the dust_cloud exhibit stands: " + spot);
        Optional<BlockPos> elsewhere = DenseSpot.find(FIELD, SHOWCASE, 3_000, 0.4, -2000, 1980, at -> at.equals(spot));
        assertTrue(elsewhere.isPresent() && !elsewhere.get().equals(spot), "kept out of " + spot + ", it found " + elsewhere);
    }

    @Test
    void keepsToItsHeights() {
        Optional<BlockPos> spot = DenseSpot.find(FIELD, SHOWCASE, 3_000, 0.4, 500, 700, at -> false);
        spot.ifPresent(at -> assertTrue(at.getY() >= 500 && at.getY() <= 700, "out of its heights: " + at));
        assertEquals(Optional.empty(), DenseSpot.find(FIELD, SHOWCASE, 3_000, 0.4, 5_000, 6_000, at -> false));
    }

    @Test
    void findsNothingTooDenseOrOutOfReach() {
        assertEquals(Optional.empty(), DenseSpot.find(FIELD, SHOWCASE, 3_000, 1.01, -2000, 1980, at -> false));
        // Clouds reach at most one cell from their own: 3 cells from any cell centre with a cloud, a reach of 1 finds none.
        Vec3 empty = emptySpot();
        assertEquals(Optional.empty(), DenseSpot.find(FIELD, empty, 1, 0.4, -2000, 1980, at -> false));
    }

    /** A place no cloud's surface comes within a block of. */
    private static Vec3 emptySpot() {
        for (int x = 0; x < 200; x++) {
            Vec3 at = new Vec3(x * 517.0, 0, 0);
            if (FIELD.cloudsAround(at, 1).stream().allMatch(cloud -> cloud.surfaceDistance(at) > 1)) {
                return at;
            }
        }
        throw new AssertionError("no empty spot found");
    }
}
