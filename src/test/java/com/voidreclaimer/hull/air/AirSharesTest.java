package com.voidreclaimer.hull.air;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

/** The sums of a room's air make no gas and lose none. */
class AirSharesTest {
    @Test
    void aRoomTakesOnlyWhatItHasRoomFor() {
        assertEquals(20_000, AirShares.full(200, 100));
        assertEquals(Integer.MAX_VALUE, AirShares.full(4096, 1_000_000), "a huge setting wraps round");
        assertEquals(50, AirShares.taken(50, 100, 600));
        assertEquals(500, AirShares.taken(1000, 100, 600));
        assertEquals(0, AirShares.taken(1000, 600, 600));
        assertEquals(0, AirShares.taken(1000, 900, 600), "a room over its fill gives or takes");
        assertEquals(0, AirShares.taken(-5, 0, 600));
    }

    /** A promise is kept past the brim, and no more than was promised or brought is taken there. */
    @Test
    void aPromiseIsKeptPastTheBrim() {
        assertEquals(20, AirShares.kept(20, 0, 20));
        assertEquals(20, AirShares.kept(64, 0, 20));
        assertEquals(10, AirShares.kept(10, 0, 20));
        assertEquals(64, AirShares.kept(64, 100, 20), "a promise of less keeps it from what it has room for");
        assertEquals(0, AirShares.kept(64, 0, 0));
    }

    @Test
    void whatComesOutComesOutOfTheFirstShareFirst() {
        assertArrayEquals(new int[] {30, 0, 0}, AirShares.out(30, new int[] {100, 50, 20}));
        assertArrayEquals(new int[] {100, 20, 0}, AirShares.out(120, new int[] {100, 50, 20}));
        assertArrayEquals(new int[] {100, 50, 20}, AirShares.out(999, new int[] {100, 50, 20}));
        assertArrayEquals(new int[] {0, 0}, AirShares.out(-1, new int[] {100, 50}));
    }

    /** Fills and drains of random sizes at random vents: what is in the shares is always what went in less what came out, and never over the fill. */
    @Test
    void nothingIsMadeOrLost() {
        Random random = new Random(1226);
        for (int run = 0; run < 200; run++) {
            int[] shares = new int[1 + random.nextInt(4)];
            int full = AirShares.full(1 + random.nextInt(50), 100);
            long in = 0;
            for (int step = 0; step < 200; step++) {
                int amount = random.nextInt(1500);
                int at = random.nextInt(shares.length);
                if (random.nextBoolean()) {
                    int taken = AirShares.taken(amount, AirShares.total(shares), full);
                    shares[at] = AirShares.joined(shares[at], taken);
                    in += taken;
                } else {
                    int[] out = AirShares.out(amount, shares);
                    long got = AirShares.total(out);
                    assertEquals(Math.min(amount, AirShares.total(shares)), got);
                    for (int i = 0; i < shares.length; i++) {
                        shares[i] -= out[i];
                        assertTrue(shares[i] >= 0, "a share went below nothing");
                    }
                    in -= got;
                }
                assertEquals(in, AirShares.total(shares));
                assertTrue(in <= full, "more in than the room takes");
            }
        }
    }
}
