package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.voidreclaimer.space.OrbitWatch.Change;
import com.voidreclaimer.space.OrbitWatch.Sample;
import com.voidreclaimer.space.OrbitWatch.State;
import org.junit.jupiter.api.Test;

/** The orbit watch's rules ({@link OrbitWatch}): a standing that changes only on samples that agree, a second at a time. */
class OrbitWatchTest {
    private static final Sample IN = new Sample(true, false, false, false);
    private static final Sample OUT = new Sample(false, false, false, false);
    private static final Sample FALLING = new Sample(false, true, false, false);
    private static final Sample HELD = new Sample(false, false, true, false);
    private static final Sample ARRIVED_IN = new Sample(true, false, false, true);
    private static final Sample ARRIVED_OUT = new Sample(false, false, false, true);

    private static OrbitWatch inOrbit(int enter, int leave) {
        OrbitWatch watch = new OrbitWatch(enter, leave);
        for (int i = 0; i < enter; i++) {
            watch.feed(IN);
        }
        assertEquals(State.ORBIT, watch.state());
        return watch;
    }

    @Test
    void itComesIntoOrbitAfterEnterSecondsInARowAndSaysSoOnce() {
        OrbitWatch watch = new OrbitWatch(5, 3);
        for (int i = 0; i < 4; i++) {
            assertNull(watch.feed(IN), "second " + i);
            assertEquals(State.NONE, watch.state());
        }
        assertEquals(new Change(State.NONE, State.ORBIT), watch.feed(IN));
        assertNull(watch.feed(IN), "in orbit is said once");
    }

    @Test
    void aWobbleAcrossTheLineNeverFlickers() {
        // A closest pass on the inner band's line, wobbling 1.6% a lap across it: in, out, in, out. Neither way gets a run.
        OrbitWatch coming = new OrbitWatch(5, 3);
        for (int i = 0; i < 200; i++) {
            assertNull(coming.feed(i % 3 == 2 ? OUT : IN), "coming in, second " + i);
        }
        assertEquals(State.NONE, coming.state());
        OrbitWatch staying = inOrbit(5, 3);
        for (int i = 0; i < 200; i++) {
            assertNull(staying.feed(i % 3 == 2 ? IN : OUT), "staying, second " + i);
        }
        assertEquals(State.ORBIT, staying.state());
    }

    @Test
    void aShortBurnKeepsItInOrbitAndALongOneTakesItOut() {
        OrbitWatch watch = inOrbit(5, 3);
        assertNull(watch.feed(OUT));
        assertNull(watch.feed(OUT));
        assertNull(watch.feed(IN), "two seconds off: still in orbit");
        assertEquals(State.ORBIT, watch.state());
        assertNull(watch.feed(OUT));
        assertNull(watch.feed(OUT));
        assertEquals(new Change(State.ORBIT, State.NONE), watch.feed(OUT), "three in a row: out");
    }

    @Test
    void aSampleJustAsItArrivedCountsForNothing() {
        OrbitWatch watch = new OrbitWatch(3, 3);
        watch.feed(IN);
        watch.feed(IN);
        // Sable's 90% speed in the tick a ship is found: a sample that reads it neither breaks the run nor finishes it.
        assertNull(watch.feed(ARRIVED_OUT));
        assertNull(watch.feed(ARRIVED_IN));
        assertEquals(State.NONE, watch.state());
        assertEquals(new Change(State.NONE, State.ORBIT), watch.feed(IN));
        OrbitWatch orbiting = inOrbit(3, 2);
        orbiting.feed(OUT);
        assertNull(orbiting.feed(ARRIVED_OUT));
        assertEquals(State.ORBIT, orbiting.state(), "a just-arrived sample does not finish the run out");
    }

    @Test
    void heldBeatsOrbitAndLettingGoStartsAgain() {
        OrbitWatch watch = inOrbit(3, 3);
        assertEquals(new Change(State.ORBIT, State.HELD), watch.feed(HELD), "held at once");
        // A held station's verdict reads as a fall (its speed is taken off after the pull), and an in-orbit one counts for nothing.
        assertNull(watch.feed(new Sample(true, false, true, false)));
        assertNull(watch.feed(HELD));
        assertEquals(State.HELD, watch.state());
        assertEquals(new Change(State.HELD, State.NONE), watch.feed(IN), "let go: no orbit carried over");
        assertNull(watch.feed(IN));
        assertNull(watch.feed(IN));
        assertEquals(new Change(State.NONE, State.ORBIT), watch.feed(IN), "in orbit again after a run of its own");
    }

    @Test
    void aClosestPassUnderTheEdgeLeavesAtOnce() {
        OrbitWatch watch = inOrbit(3, 10);
        assertEquals(new Change(State.ORBIT, State.NONE), watch.feed(FALLING));
        assertNull(watch.feed(FALLING), "already out");
    }

    @Test
    void aWatchNeedsASampleEachWay() {
        assertThrows(IllegalArgumentException.class, () -> new OrbitWatch(0, 3));
        assertThrows(IllegalArgumentException.class, () -> new OrbitWatch(3, 0));
        OrbitWatch quick = new OrbitWatch(1, 1);
        assertEquals(new Change(State.NONE, State.ORBIT), quick.feed(IN));
        assertEquals(new Change(State.ORBIT, State.NONE), quick.feed(OUT));
    }
}
