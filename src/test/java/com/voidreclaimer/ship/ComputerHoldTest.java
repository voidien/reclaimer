package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.ship.HelmBlockEntity.Computer;
import org.junit.jupiter.api.Test;

/** What a computer sets on a ship block, and who holds it (n1214e-q-thr-redstone, n1214e-da-thr-two-computers): without a world. */
class ComputerHoldTest {
    /** A computer that is the same one by identity, and says whether it is still attached. */
    private static final class Fake implements Computer {
        boolean attached = true;

        @Override
        public boolean attached() {
            return attached;
        }
    }

    @Test
    void nothingHoldsANewBlock() {
        ComputerHold<Double> hold = new ComputerHold<>();
        assertNull(hold.held());
        assertFalse(hold.isHeld());
        assertFalse(hold.release(new Fake()));
    }

    @Test
    void aSetHoldsUntilItsComputerReleases() {
        ComputerHold<Double> hold = new ComputerHold<>();
        Fake computer = new Fake();
        hold.set(computer, 0.4);
        assertEquals(0.4, hold.held());
        assertTrue(hold.isHeld());
        assertTrue(hold.release(computer));
        assertNull(hold.held());
        assertFalse(hold.release(computer), "a second release lets go of nothing");
    }

    @Test
    void aComputerThatGoesLetsGo() {
        ComputerHold<Double> hold = new ComputerHold<>();
        Fake computer = new Fake();
        hold.set(computer, 1.0);
        computer.attached = false;
        assertNull(hold.held());
        computer.attached = true;
        assertNull(hold.held(), "a computer that comes back has to set it again");
    }

    @Test
    void theLastSetWinsAndOnlyItsHolderEndsIt() {
        ComputerHold<Double> hold = new ComputerHold<>();
        Fake first = new Fake();
        Fake second = new Fake();
        hold.set(first, 0.2);
        hold.set(second, 0.8);
        assertEquals(0.8, hold.held());
        assertFalse(hold.release(first), "the computer that lost it cannot let go of it");
        first.attached = false;
        assertEquals(0.8, hold.held(), "the computer that lost it going changes nothing");
        assertTrue(hold.release(second));
        assertNull(hold.held(), "after the holder lets go it follows redstone, not the earlier computer");
    }
}
