package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.ship.Controls.Ask;
import com.voidreclaimer.ship.Controls.Did;
import com.voidreclaimer.ship.Controls.Press;
import com.voidreclaimer.ship.Controls.Seats;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Who flies a vessel with Crew Stations, and what the controls key does ({@link Controls}). */
class ControlsTest {
    private static final UUID HELM = new UUID(0, 1);
    private static final UUID ONE = new UUID(0, 2);
    private static final UUID TWO = new UUID(0, 3);
    private static final long LONG_AGO = -1000;

    private static Press press(UUID who, Seats seats, Ask ask, long now) {
        return Controls.press(who, true, seats, ask, now, LONG_AGO);
    }

    @Test
    void whoeverSitsInTheHelmFliesUnlessTheyLetGoOrACrewMemberDoes() {
        assertEquals(HELM, new Seats(HELM, false, null).flier());
        assertNull(new Seats(HELM, true, null).flier());
        assertEquals(ONE, new Seats(HELM, false, ONE).flier());
        assertEquals(ONE, new Seats(null, false, ONE).flier());
        assertNull(new Seats(null, false, null).flier());
    }

    @Test
    void withNobodyFlyingAPressTakesTheControlsAtOnce() {
        for (Seats empty : List.of(new Seats(null, false, null), new Seats(HELM, true, null))) {
            Press took = press(ONE, empty, null, 100);
            assertEquals(Did.TOOK, took.did());
            assertEquals(ONE, took.seats().flier());
            assertNull(took.ask());
        }
        Press back = press(HELM, new Seats(HELM, true, null), null, 100);
        assertEquals(Did.TOOK, back.did());
        assertEquals(new Seats(HELM, false, null), back.seats());
    }

    @Test
    void aComputerGivesThemToAnyoneSeatedWhoeverFlies() {
        Ask ofOne = new Ask(ONE, 300);
        assertEquals(new Press(Did.HANDED, new Seats(HELM, false, ONE), null, HELM), Controls.give(ONE, new Seats(HELM, false, null), ofOne));
        assertEquals(new Press(Did.HANDED, new Seats(HELM, false, TWO), ofOne, HELM), Controls.give(TWO, new Seats(HELM, false, null), ofOne), "another's ask stands");
        assertEquals(new Press(Did.HANDED, new Seats(HELM, false, null), null, ONE), Controls.give(HELM, new Seats(HELM, false, ONE), null));
        assertEquals(new Press(Did.TOOK, new Seats(HELM, false, null), null, null), Controls.give(HELM, new Seats(HELM, true, null), null));
        assertEquals(Did.NOTHING, Controls.give(ONE, new Seats(HELM, false, ONE), null).did());
    }

    @Test
    void withSomebodyFlyingAPressOnlyAsks() {
        Seats seats = new Seats(HELM, false, null);
        Press asked = press(ONE, seats, null, 100);
        assertEquals(Did.ASKED, asked.did());
        assertEquals(seats, asked.seats(), "an ask moves nobody");
        assertEquals(HELM, asked.other());
        assertEquals(new Ask(ONE, 100 + Controls.ASK_TICKS + Controls.ASK_GRACE), asked.ask());
        Press again = press(ONE, seats, asked.ask(), 150);
        assertEquals(Did.ASKED, again.did(), "asking again asks anew");
        assertEquals(150 + Controls.ASK_TICKS + Controls.ASK_GRACE, again.ask().until());
        Press second = press(TWO, seats, asked.ask(), 150);
        assertEquals(Did.ANOTHER_ASKS, second.did());
        assertEquals(asked.ask(), second.ask(), "the first ask stands");
    }

    @Test
    void theOneFlyingHandsThemToTheOneWhoAsked() {
        Press handed = press(HELM, new Seats(HELM, false, null), new Ask(ONE, 300), 300);
        assertEquals(Did.HANDED, handed.did());
        assertEquals(ONE, handed.seats().flier());
        assertEquals(ONE, handed.other());
        assertNull(handed.ask());
        Press on = press(ONE, handed.seats(), new Ask(TWO, 400), 350);
        assertEquals(TWO, on.seats().flier(), "from one Crew Station to another");
        Press home = press(TWO, on.seats(), new Ask(HELM, 500), 450);
        assertEquals(new Seats(HELM, false, null), home.seats(), "and to the Helm's own sitter");
    }

    @Test
    void anAskPastItsTimeHandsNothingOver() {
        Press late = press(ONE, new Seats(HELM, false, ONE), new Ask(TWO, 300), 301);
        assertEquals(Did.GAVE_BACK, late.did());
        assertEquals(HELM, late.seats().flier());
    }

    @Test
    void withNoAskACrewMemberGivesThemBackOrLetsGo() {
        assertEquals(HELM, press(ONE, new Seats(HELM, false, ONE), null, 100).seats().flier());
        Press alone = press(ONE, new Seats(null, false, ONE), null, 100);
        assertEquals(Did.LET_GO, alone.did());
        assertNull(alone.seats().flier());
        Press helm = press(HELM, new Seats(HELM, false, null), null, 100);
        assertEquals(Did.LET_GO, helm.did());
        assertEquals(new Seats(HELM, true, null), helm.seats());
    }

    @Test
    void onAVesselWithNoCrewStationTheKeyDoesNothing() {
        Seats seats = new Seats(HELM, false, null);
        Press press = Controls.press(HELM, false, seats, null, 100, LONG_AGO);
        assertEquals(new Press(Did.NOTHING, seats, null, null), press);
    }

    @Test
    void aSecondPressRightAfterComingToFlyIsNoHandingBack() {
        Seats seats = new Seats(HELM, false, ONE);
        Ask ask = new Ask(TWO, 300);
        Press early = Controls.press(ONE, true, seats, ask, 100 + Controls.SETTLE_TICKS - 1, 100);
        assertEquals(new Press(Did.NOTHING, seats, ask, null), early);
        assertEquals(TWO, Controls.press(ONE, true, seats, ask, 100 + Controls.SETTLE_TICKS, 100).seats().flier());
    }

    /** Whatever is pressed, whenever and by whom: the controls leave the one flying only by their own press. */
    @Test
    void nobodyEverTakesTheControlsFromSomeoneFlying() {
        Random random = new Random(20261224);
        UUID[] all = {HELM, ONE, TWO};
        for (int run = 0; run < 500; run++) {
            Seats seats = new Seats(random.nextBoolean() ? HELM : null, false, null);
            Ask ask = null;
            long now = 0;
            long since = LONG_AGO;
            for (int step = 0; step < 60; step++) {
                now += random.nextInt(120);
                UUID who = all[random.nextInt(3)];
                if (who.equals(HELM) && seats.helm() == null) {
                    seats = new Seats(HELM, false, seats.crew());
                }
                UUID before = seats.flier();
                Press press = Controls.press(who, true, seats, ask, now, since);
                UUID after = press.seats().flier();
                if (before != null && !before.equals(after)) {
                    assertEquals(before, who, "taken from someone flying by another's press");
                }
                if (before == null) {
                    assertEquals(who, after, "with nobody flying a press flies");
                }
                if (press.did() == Did.HANDED) {
                    assertTrue(ask != null && ask.who().equals(after) && now <= ask.until(), "handed to one who had not asked");
                }
                assertNotEquals(true, press.seats().crew() != null && press.seats().crew().equals(press.seats().helm()), "the Helm's sitter flies from the Helm");
                if (!Controls.sameFlier(seats, press.seats())) {
                    since = now;
                }
                seats = press.seats();
                ask = press.ask();
            }
        }
    }
}
