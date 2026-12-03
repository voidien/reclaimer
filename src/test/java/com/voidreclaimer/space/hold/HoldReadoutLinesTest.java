package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The brought-in and placed lines of {@code debug held} ({@link HoldReadout#brought}, the idea row n1201d-debug-held-brought;
 * {@link HoldReadout#placed}, n1201g-held-placed-readout).
 */
class HoldReadoutLinesTest {
    @Test
    void aHoldOfItsOwnSaysWhatItBroughtAndHowMuchDown() {
        assertEquals("  brought in (0.100, -0.300, 0.000) (0.3162 b/t), 0.3000 b/t of it down its frame; a hold of its own (none on this frame ended in the 40 ticks before)",
                HoldReadout.brought(new Vec3(0.1, -0.3, 0.0), 0.3, false, null, 0L));
    }

    @Test
    void aHoldThatWentOnFromAnotherNamesItsFrameAndTheGap() {
        assertEquals("  brought in (0.000, -0.200, 0.000) (0.2000 b/t), 0.2000 b/t of it down its frame; went on from its hold on Deck, 7 ticks after that one ended",
                HoldReadout.brought(new Vec3(0.0, -0.2, 0.0), 0.2, false, "Deck", 7L));
        assertEquals("  brought in: nothing (from rest, or spent: it has stood since); went on from its hold on Deck, 1 tick after that one ended",
                HoldReadout.brought(Vec3.ZERO, 0.0, false, "Deck", 1L));
    }

    @Test
    void nothingOrNotYetToldSaysSo() {
        assertEquals("  brought in: nothing (from rest, or spent: it has stood since); a hold of its own (none on this frame ended in the 40 ticks before)",
                HoldReadout.brought(Vec3.ZERO, 0.0, false, null, 0L));
        assertEquals("  brought in: not yet told (its client tells it in its first claim); a hold of its own (none on this frame ended in the 40 ticks before)",
                HoldReadout.brought(null, -1.0, false, null, 0L));
        // A player's enteredDown is under 0 until its claim; a negative part down never reads as one.
        assertEquals("  brought in (0.000, 0.100, 0.000) (0.1000 b/t), 0.0000 b/t of it down its frame; a hold of its own (none on this frame ended in the 40 ticks before)",
                HoldReadout.brought(new Vec3(0.0, 0.1, 0.0), -1.0, false, null, 0L));
    }

    @Test
    void aPlacedHoldSaysTheServersMove() {
        assertEquals("  placed by the server: yes, its word went out marked placed: it began at server tick 120, within 2 ticks of a move of the server's;"
                + " the server's last own move of it at tick 119, 1 tick before it began", HoldReadout.placed(true, false, 120L, 119L));
        assertEquals("  placed by the server: yes, its word went out marked placed: it began at server tick 120, within 2 ticks of a move of the server's;"
                + " the server's last own move of it at tick 120, the tick it began", HoldReadout.placed(true, false, 120L, 120L));
        assertEquals("  placed by the server: yes, resumed from its save at server tick 5 (its word went out marked placed); no move of it by the server noted",
                HoldReadout.placed(true, true, 5L, ServerPlaced.NEVER));
    }

    @Test
    void aHoldTakenInAParkedTwinsPlaceSaysItsBroughtIsThatOnes() {
        Hold like = new Hold(UUID.randomUUID(), Direction.UP, 0.08, Vec3.ZERO);
        like.brought = new Vec3(0.0, -0.25, 0.0);
        like.enteredDown = 0.25;
        Hold taken = new Hold(like.ship, Direction.UP, 0.08, Vec3.ZERO);
        assertFalse(taken.broughtFromTwin(), "a hold of its own is not a twin's");
        taken.broughtAs(like);
        assertEquals(like.brought, taken.brought);
        assertEquals(0.25, taken.enteredDown);
        assertTrue(taken.broughtFromTwin(), "taking a parked twin's brought-in speed is noted");
        // Whose it is, and not the hold it may have gone on from: that one did not bring this in.
        assertEquals("  brought in (0.000, -0.250, 0.000) (0.2500 b/t), 0.2500 b/t of it down its frame; what the parked body whose place it took had brought in",
                HoldReadout.brought(taken.brought, taken.enteredDown, taken.broughtFromTwin(), "Deck", 3L));
        Hold still = new Hold(like.ship, Direction.UP, 0.08, Vec3.ZERO);
        still.broughtAs(new Hold(like.ship, Direction.UP, 0.08, Vec3.ZERO));
        assertEquals(Vec3.ZERO, still.brought, "a twin that had told nothing brings in nothing");
    }

    @Test
    void aBodyNotAPlayerSaysItsHoldIsNotMarked() {
        assertEquals("  placed by the server: not marked (only a player's client takes the mark)", HoldReadout.NOT_MARKED);
    }

    @Test
    void aHoldOfItsOwnFlightSaysNoAndWhenTheServerLastMovedIt() {
        assertEquals("  placed by the server: no, it began at server tick 300 with no move of it by the server noted at its start or in the 2 ticks before;"
                + " the server's last own move of it at tick 40, 260 ticks before it began", HoldReadout.placed(false, false, 300L, 40L));
        assertEquals("  placed by the server: no, it began at server tick 300 with no move of it by the server noted at its start or in the 2 ticks before;"
                + " the server's last own move of it at tick 303, 3 ticks after it began", HoldReadout.placed(false, false, 300L, 303L));
        assertEquals("  placed by the server: no, it began at server tick 300 with no move of it by the server noted at its start or in the 2 ticks before;"
                + " no move of it by the server noted", HoldReadout.placed(false, false, 300L, ServerPlaced.NEVER));
    }
}
