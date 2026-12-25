package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.hull.AirlockCycle.Look;
import com.voidreclaimer.hull.AirlockCycle.Step;
import com.voidreclaimer.hull.AirlockCycle.Way;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class AirlockCycleTest {
    /** Doors that take a while to move, as the panel sees them. */
    private static final class Doors {
        final boolean[] open;
        final int[] moving;
        final boolean[] held;

        Doors(int count) {
            open = new boolean[count];
            moving = new int[count];
            held = new boolean[count];
        }

        void set(int way, boolean to) {
            if (!held[way] && open[way] != to) {
                open[way] = to;
                moving[way] = 12;
            }
        }

        List<Way> seen() {
            List<Way> ways = new ArrayList<>();
            for (int i = 0; i < open.length; i++) {
                ways.add(new Way(open[i], moving[i] == 0, held[i]));
            }
            return ways;
        }

        Step tick(AirlockCycle cycle) {
            Step step = cycle.step(seen(), 2);
            for (int i = 0; i < moving.length; i++) {
                moving[i] = Math.max(0, moving[i] - 2);
            }
            step.shut().forEach(way -> set(way, false));
            if (step.open() >= 0) {
                assertTrue(seen().stream().allMatch(way -> way.still() && !way.open()), "a way opened while another was not shut and still: " + seen());
                set(step.open(), true);
            }
            return step;
        }

        int count() {
            int count = 0;
            for (boolean way : open) {
                count += way ? 1 : 0;
            }
            return count;
        }
    }

    @Test
    void pressesGoRoundTheWays() {
        Doors doors = new Doors(3);
        AirlockCycle cycle = new AirlockCycle();
        for (int want : new int[] {0, 1, 2, 0}) {
            assertTrue(cycle.next(doors.seen()));
            assertFalse(cycle.next(doors.seen()), "a press while it cycles asks for nothing");
            for (int i = 0; i < 40; i++) {
                doors.tick(cycle);
            }
            assertEquals(1, doors.count());
            assertTrue(doors.open[want], "way " + want);
            assertEquals(want, cycle.last());
        }
        assertFalse(cycle.ask(doors.seen(), 0), "the way that stands open can't be asked for");
        assertFalse(cycle.ask(doors.seen(), 3), "nor one that isn't there");
    }

    @Test
    void theNextWayWaitsForThePause() {
        Doors doors = new Doors(2);
        AirlockCycle cycle = new AirlockCycle();
        doors.open[0] = true;
        doors.tick(cycle);
        cycle.next(doors.seen());
        int ticks = 0;
        while (!doors.open[1]) {
            assertEquals(Look.CYCLING, doors.tick(cycle).look());
            ticks += 2;
            assertTrue(ticks < 100, "it never opened");
        }
        assertEquals(12 + AirlockCycle.PAUSE + 2, ticks, "the slide shut, the pause, and the look that shut it");
    }

    @Test
    void redstoneKeepsItsWayAndShutsTheRest() {
        Doors doors = new Doors(2);
        AirlockCycle cycle = new AirlockCycle();
        doors.open[0] = true;
        doors.held[0] = true;
        doors.open[1] = true;
        assertEquals(new Step(List.of(1), -1, Look.HELD), doors.tick(cycle));
        assertFalse(cycle.next(doors.seen()), "a press can't shut what redstone holds");
        assertEquals(Look.OFF, cycle.step(doors.seen().subList(0, 1), 2).look(), "one way is no airlock");
    }

    /** A door shut by a hand while a signal is on it can't be opened by anything else: a press goes past it, and asking for it is refused. */
    @Test
    void aWayRedstoneHoldsShutIsPassedOver() {
        Doors doors = new Doors(3);
        AirlockCycle cycle = new AirlockCycle();
        doors.held[1] = true;
        doors.open[0] = true;
        doors.tick(cycle);
        assertFalse(cycle.ask(doors.seen(), 1), "asked for the way held shut");
        assertTrue(cycle.next(doors.seen()));
        assertEquals(2, cycle.asked());
        doors.held[2] = true;
        cycle.restart(0);
        assertFalse(cycle.next(doors.seen()), "every other way is held shut");
    }

    @Test
    void aCycleCutOffGoesOn() {
        Doors doors = new Doors(2);
        AirlockCycle cycle = new AirlockCycle();
        cycle.resume(0, 1);
        for (int i = 0; i < 40; i++) {
            doors.tick(cycle);
        }
        assertTrue(doors.open[1] && !doors.open[0]);
    }

    /** Hands, presses and signals at random: two ways never stand open longer than it takes to see it, unless redstone holds both. */
    @Test
    void whateverIsPressedTwoWaysNeverStayOpen() {
        Random random = new Random(20261224);
        for (int run = 0; run < 200; run++) {
            Doors doors = new Doors(2 + random.nextInt(3));
            AirlockCycle cycle = new AirlockCycle();
            AirlockCycle second = new AirlockCycle();
            for (int i = 0; i < 300; i++) {
                int way = random.nextInt(doors.open.length);
                switch (random.nextInt(20)) {
                    case 0 -> doors.set(way, !doors.open[way]);
                    case 1 -> cycle.next(doors.seen());
                    case 2 -> second.next(doors.seen());
                    case 3 -> {
                        doors.held[way] = !doors.held[way];
                        doors.open[way] = doors.held[way];
                        doors.moving[way] = 12;
                    }
                    default -> { }
                }
                doors.tick(cycle);
                // Two panels in one room look in turn; the second may find a way the first has just opened.
                Step other = second.step(doors.seen(), 2);
                other.shut().forEach(at -> doors.set(at, false));
                if (other.open() >= 0) {
                    doors.set(other.open(), true);
                }
                int free = 0;
                int held = 0;
                for (int j = 0; j < doors.open.length; j++) {
                    free += doors.open[j] && !doors.held[j] ? 1 : 0;
                    held += doors.open[j] && doors.held[j] ? 1 : 0;
                }
                assertTrue(held > 0 ? free == 0 : free <= 1, "run " + run + ", step " + i + ": " + doors.seen());
            }
            for (int i = 0; i < 60; i++) {
                doors.tick(cycle);
                second.step(doors.seen(), 2).shut().forEach(at -> doors.set(at, false));
            }
            assertFalse(cycle.cycling() && doors.seen().stream().noneMatch(Way::held), "run " + run + " never came to an end: " + doors.seen());
        }
    }
}
