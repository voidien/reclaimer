package com.voidreclaimer.api.blackhole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.voidreclaimer.blackhole.BlackHoleField;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** A standing names the black hole it is round: the older three-part form names none, and no black hole in a world is named as none. */
class VesselStandingTest {
    private static final ResourceLocation SMALL = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "small");

    @Test
    void theOlderThreePartFormNamesNoBlackHole() {
        VesselStanding old = new VesselStanding(VesselStanding.Standing.ORBIT, SMALL, 5.0);
        assertEquals(VesselStanding.NO_HOLE, old.hole());
        assertEquals(new VesselStanding(VesselStanding.Standing.ORBIT, SMALL, 5.0, VesselStanding.NO_HOLE), old);
    }

    @Test
    void everyBlackHoleInsideTheWorldBorderHasAKeyOfItsOwnAndNoneIsNoHole() {
        // The smallest region blackHoles.region allows is 4,000 blocks; the world border is 30 million blocks out.
        int far = Math.floorDiv(30_000_000, 4_000) + 1;
        Set<Long> keys = new HashSet<>();
        int[] edges = {-far, -far + 1, -1, 0, 1, far - 1, far};
        for (int x : edges) {
            for (int z : edges) {
                long key = BlackHoleField.key(x, z);
                assertNotEquals(VesselStanding.NO_HOLE, key, "region " + x + ", " + z);
                keys.add(key);
            }
        }
        assertEquals(edges.length * edges.length, keys.size(), "two regions share a key");
    }
}
