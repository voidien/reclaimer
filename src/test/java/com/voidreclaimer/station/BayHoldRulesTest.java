package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

class BayHoldRulesTest {
    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);
    /** A 7 a side box from 10 60 -4: the whole box runs from 10 to 17 each way, the frame's cells included. */
    private static final AABB BAY = BayHoldRules.box(new BayShape.Box(new BlockPos(10, 60, -4), new BlockPos(16, 66, 2)));

    @Test
    void theBoxTakesInTheFrameCells() {
        assertEquals(new AABB(10, 60, -4, 17, 67, 3), BAY);
    }

    @Test
    void aHullWhollyInsideIsInsideAndOneOverAnyFaceIsNot() {
        assertTrue(BayHoldRules.inside(BAY, new AABB(12, 62, -2, 15, 64, 1)));
        assertTrue(BayHoldRules.inside(BAY, BAY), "a hull filling the box to its faces is inside");
        assertTrue(BayHoldRules.inside(BAY, BAY.inflate(BayHoldRules.SLACK / 2)), "a pose's rounding past a face still counts");
        double over = 0.5;
        assertFalse(BayHoldRules.inside(BAY, new AABB(12, 62, -2, 15, 64, 1).move(-2 - over, 0, 0)), "half a block out west");
        assertFalse(BayHoldRules.inside(BAY, new AABB(12, 62, -2, 15, 64, 1).move(2 + over, 0, 0)), "out east");
        assertFalse(BayHoldRules.inside(BAY, new AABB(12, 62, -2, 15, 64, 1).move(0, -2 - over, 0)), "out below");
        assertFalse(BayHoldRules.inside(BAY, new AABB(12, 62, -2, 15, 64, 1).move(0, 2 + over + 1, 0)), "out above");
        assertFalse(BayHoldRules.inside(BAY, new AABB(12, 62, -2, 15, 64, 1).move(0, 0, -2 - over)), "out north");
        assertFalse(BayHoldRules.inside(BAY, new AABB(12, 62, -2, 15, 64, 1).move(0, 0, 2 + over)), "out south");
        assertFalse(BayHoldRules.inside(BAY, BAY.inflate(0.1)), "a hull bigger than the box");
    }

    @Test
    void exactlyOneInsideIsHeld() {
        BayHoldRules.Verdict one = BayHoldRules.judge(List.of(A), Set.of());
        assertEquals(BayHoldRules.Kind.HOLDING, one.kind());
        assertEquals(A, one.held());
        BayHoldRules.Verdict none = BayHoldRules.judge(List.of(), Set.of());
        assertEquals(BayHoldRules.Kind.EMPTY, none.kind());
        assertNull(none.held());
    }

    @Test
    void twoInsideAreACrowdAndNeitherIsHeld() {
        BayHoldRules.Verdict two = BayHoldRules.judge(List.of(A, B), Set.of());
        assertEquals(BayHoldRules.Kind.CROWDED, two.kind());
        assertNull(two.held());
    }

    @Test
    void aVesselLetGoIsNotHeldAgainUntilItHasLeftTheBox() {
        BayHoldRules.Verdict stillInside = BayHoldRules.judge(List.of(A), Set.of(A));
        assertEquals(BayHoldRules.Kind.LET_GO, stillInside.kind());
        assertNull(stillInside.held());
        assertEquals(Set.of(A), stillInside.letGo(), "still inside, it stays let go");
        BayHoldRules.Verdict left = BayHoldRules.judge(List.of(), stillInside.letGo());
        assertEquals(Set.of(), left.letGo(), "once out of the box it is forgotten");
        BayHoldRules.Verdict back = BayHoldRules.judge(List.of(A), left.letGo());
        assertEquals(BayHoldRules.Kind.HOLDING, back.kind(), "back inside after leaving, it is held again");
        assertEquals(A, back.held());
        BayHoldRules.Verdict other = BayHoldRules.judge(List.of(B), Set.of(A));
        assertEquals(B, other.held(), "another vessel is held while the one let go is out");
        assertEquals(Set.of(), other.letGo());
    }

    @Test
    void aVesselTooFastIsNotTakenAndALetGoOneStaysLetGo() {
        BayHoldRules.Verdict fast = BayHoldRules.judge(List.of(A), Set.of(), Set.of(A));
        assertEquals(BayHoldRules.Kind.EMPTY, fast.kind(), "one too fast is not taken");
        assertNull(fast.held());
        BayHoldRules.Verdict slowed = BayHoldRules.judge(List.of(A), fast.letGo(), Set.of());
        assertEquals(A, slowed.held(), "slowed down inside, it is taken");
        BayHoldRules.Verdict letGo = BayHoldRules.judge(List.of(A), Set.of(A), Set.of(A));
        assertEquals(BayHoldRules.Kind.LET_GO, letGo.kind(), "one let go and fast is still let go, not forgotten");
        assertEquals(Set.of(A), letGo.letGo());
        assertEquals(BayHoldRules.Kind.CROWDED, BayHoldRules.judge(List.of(A, B), Set.of(), Set.of(A)).kind(), "a fast one still makes a crowd");
        assertTrue(BayHoldRules.slowEnough(7.0, 7.0), "at the limit it is taken");
        assertFalse(BayHoldRules.slowEnough(7.01, 7.0));
        assertEquals("7", BayHoldRules.speedWords(7.0));
        assertEquals("7.5", BayHoldRules.speedWords(7.5));
    }

    @Test
    void onlyThrustHeldForTheWholeGraceLetsGo() {
        int needed = 5;
        int ticks = 0;
        for (int tick = 1; tick < needed; tick++) {
            ticks = BayHoldRules.pushTicks(ticks, true);
            assertFalse(BayHoldRules.letsGo(ticks, needed), "let go after " + tick + " ticks of thrust");
        }
        ticks = BayHoldRules.pushTicks(ticks, false);
        assertEquals(0, ticks, "a tick without thrust starts the count again");
        for (int tick = 1; tick <= needed; tick++) {
            ticks = BayHoldRules.pushTicks(ticks, true);
        }
        assertTrue(BayHoldRules.letsGo(ticks, needed), "held for the grace, it lets go");
        assertTrue(BayHoldRules.letsGo(1, 0), "a grace of 0 still needs one tick of thrust");
        assertFalse(BayHoldRules.letsGo(0, 0));
    }
}
