package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class GravityCircleTest {
    private static final int D = GravityCircle.DIAMETER;

    private static HeldDownMark.Mark arrow(double angle) {
        return new HeldDownMark.Mark(HeldDownMark.Kind.ARROW, Math.cos(angle), Math.sin(angle), 1.0);
    }

    private static int count(HeldDownMark.Mark mark, double fill) {
        int n = 0;
        for (int py = 0; py < D; py++) {
            for (int px = 0; px < D; px++) {
                n += GravityCircle.filled(px, py, mark, fill) ? 1 : 0;
            }
        }
        return n;
    }

    private static int inside() {
        int n = 0;
        for (int py = 0; py < D; py++) {
            for (int px = 0; px < D; px++) {
                n += GravityCircle.inside(px, py) ? 1 : 0;
            }
        }
        return n;
    }

    /** No pull, no fill; a weak pull still fills its edge; from 1 g the whole circle. */
    @Test
    void theFillGrowsWithThePullFromItsLeastToTheWholeCircle() {
        assertEquals(0, GravityCircle.fill(0));
        assertEquals(GravityCircle.LEAST, GravityCircle.fill(0.01));
        assertEquals(0.5, GravityCircle.fill(0.5));
        assertEquals(1.0, GravityCircle.fill(3.0));
        HeldDownMark.Mark down = arrow(Math.PI / 2);
        assertEquals(0, count(down, GravityCircle.fill(0)));
        assertTrue(count(down, GravityCircle.fill(0.01)) > 0, "a weak pull shows");
        assertEquals(inside(), count(down, GravityCircle.fill(1.0)), "1 g fills the circle");
        assertEquals(inside(), count(new HeldDownMark.Mark(HeldDownMark.Kind.AHEAD, 0, 0, 0), 1.0), "ahead too");
    }

    /** A pull down the screen fills the bottom first: under half full, no pixel of the top half fills. */
    @Test
    void aPullDownTheScreenFillsTheBottom() {
        HeldDownMark.Mark down = arrow(Math.PI / 2);
        for (int py = 0; py < D / 2; py++) {
            for (int px = 0; px < D; px++) {
                assertFalse(GravityCircle.filled(px, py, down, 0.4), "top half at " + px + "," + py);
            }
        }
        assertTrue(GravityCircle.filled(D / 2, D - 1, down, 0.4), "the bottom pixel fills");
        assertFalse(GravityCircle.filled(D / 2, 0, down, 0.4), "the top pixel does not");
    }

    /**
     * Seeded over the pull's way and strength: nothing outside the circle fills, a stronger pull never fills less (nor drops a pixel), and
     * under half full every pixel that fills lies on the pull's side of the middle.
     */
    @Test
    void seededFillsStayInTheCircleGrowAndKeepToThePullsSide() {
        Random random = new Random(1211);
        for (int run = 0; run < 3000; run++) {
            HeldDownMark.Mark mark = random.nextInt(8) == 0
                    ? new HeldDownMark.Mark(random.nextBoolean() ? HeldDownMark.Kind.AHEAD : HeldDownMark.Kind.BEHIND, 0, 0, 0.1)
                    : arrow(random.nextDouble() * 2 * Math.PI);
            double weak = random.nextDouble();
            double strong = weak + random.nextDouble() * (1 - weak);
            for (int py = 0; py < D; py++) {
                for (int px = 0; px < D; px++) {
                    boolean w = GravityCircle.filled(px, py, mark, weak);
                    assertTrue(!w || GravityCircle.inside(px, py), "outside the circle");
                    assertTrue(!w || GravityCircle.filled(px, py, mark, strong), "a stronger pull keeps every pixel");
                    if (w && weak < 0.5 && mark.kind() == HeldDownMark.Kind.ARROW) {
                        double along = (px + 0.5 - D / 2.0) * mark.x() + (py + 0.5 - D / 2.0) * mark.y();
                        assertTrue(along > 0, "on the pull's side");
                    }
                }
            }
        }
    }

    /** Ahead or behind, the middle disc's area is the fill's share of the circle's, give or take its pixels. */
    @Test
    void aheadTheMiddleDiscTakesTheFillsShare() {
        HeldDownMark.Mark ahead = new HeldDownMark.Mark(HeldDownMark.Kind.AHEAD, 0, 0, 0);
        for (double fill : new double[] {0.25, 0.5, 0.75}) {
            double share = count(ahead, fill) / (double) inside();
            assertTrue(Math.abs(share - fill) < 0.15, fill + " of the circle fills " + share);
        }
    }

    /** The ring is the circle's edge: every ring pixel is inside, the middle is not ring. */
    @Test
    void theRingIsTheEdge() {
        assertTrue(GravityCircle.edge(D / 2, 0));
        assertTrue(GravityCircle.edge(0, D / 2));
        assertFalse(GravityCircle.edge(D / 2, D / 2));
        assertFalse(GravityCircle.edge(0, 0), "a corner is outside the circle");
    }

    /**
     * Held in a frame, the circle is half full on the floor's side at any heading, so it always shows which way the floor is (a full one,
     * as 1 g's, could not): every filled pixel lies on the floor's side of the middle, the far side's edge stays empty, and about half fills.
     */
    @Test
    void heldTheCircleIsHalfFullOnTheFloorsSide() {
        Random random = new Random(1211L);
        for (int i = 0; i < 500; i++) {
            double angle = random.nextDouble() * 2 * Math.PI;
            HeldDownMark.Mark mark = arrow(angle);
            int filled = 0;
            for (int py = 0; py < D; py++) {
                for (int px = 0; px < D; px++) {
                    if (!GravityCircle.filled(px, py, mark, GravityCircle.HELD)) {
                        continue;
                    }
                    filled++;
                    double along = (px + 0.5 - D / 2.0) * mark.x() + (py + 0.5 - D / 2.0) * mark.y();
                    assertTrue(along >= -1.0e-9, "a filled pixel on the floor's side at angle " + angle);
                }
            }
            int farX = (int) Math.floor(D / 2.0 - mark.x() * (D / 2.0 - 0.5));
            int farY = (int) Math.floor(D / 2.0 - mark.y() * (D / 2.0 - 0.5));
            assertFalse(GravityCircle.filled(farX, farY, mark, GravityCircle.HELD), "the far side stays empty at angle " + angle);
            assertTrue(filled >= inside() * 0.35 && filled <= inside() * 0.65, filled + " of " + inside() + " at angle " + angle);
        }
    }

    /** The held row takes the gravity row's place while a frame holds the body, unless the HUD screen hides it; then a field's row is back. */
    @Test
    void theHeldRowTakesTheGravityRowsPlace() {
        assertEquals(GravityHudLine.Row.HELD, GravityHudLine.row(true, false, true, true));
        assertEquals(GravityHudLine.Row.HELD, GravityHudLine.row(true, false, false, true), "held by boots with no field");
        assertEquals(GravityHudLine.Row.GRAV, GravityHudLine.row(true, true, true, true), "the mark hidden: the field's row");
        assertEquals(GravityHudLine.Row.NONE, GravityHudLine.row(true, true, false, true));
        assertEquals(GravityHudLine.Row.GRAV, GravityHudLine.row(false, false, true, true));
        assertEquals(GravityHudLine.Row.NONE, GravityHudLine.row(false, false, true, false), "a Helm's hull row");
        assertEquals(GravityHudLine.Row.NONE, GravityHudLine.row(false, false, false, true));
    }
}
