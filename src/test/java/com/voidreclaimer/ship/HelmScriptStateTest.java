package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.ship.HelmBlockEntity.Computer;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The Helm's script, its hold after a loss, and its match (n1116z-ap-state-class): each rule without a world. */
class HelmScriptStateTest {
    private static final PilotAxes FORWARD = new PilotAxes(1, 0, 0, 0, 0, 0);

    /** A computer that is the same one by its id, and says whether it is still there. */
    private static final class Fake implements Computer {
        final int id;
        boolean attached = true;
        int asked;

        Fake(int id) {
            this.id = id;
        }

        @Override
        public boolean attached() {
            asked++;
            return attached;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Fake f && f.id == id;
        }

        @Override
        public int hashCode() {
            return id;
        }
    }

    private static final Autopilot FACE = new Autopilot.FaceVelocity();

    @Test
    void aComputerNewToTheHelmStartsWithBothHoldsOnAndNothingTouched() {
        HelmScriptState state = new HelmScriptState();
        Fake a = new Fake(1);
        assertNull(state.script());
        state.dampener(a, true, 10);
        HelmBlockEntity.Script script = state.script();
        assertTrue(script.dampener());
        assertTrue(script.rcsLock(), "a computer new to the Helm has both holds on, whichever it set");
        assertEquals(PilotAxes.NONE, script.axes());
        assertNull(script.autopilot());
        assertTrue(state.owns(a));
        assertTrue(state.owns(new Fake(1)), "a computer is the same one by equals");
        assertFalse(state.owns(new Fake(2)));
    }

    @Test
    void theAxesAreKeptOnlyWhileTheVesselCanBeFlown() {
        HelmScriptState state = new HelmScriptState();
        Fake a = new Fake(1);
        state.input(a, FORWARD, true, 5);
        assertEquals(FORWARD, state.script().axes());
        state.input(a, FORWARD, false, 6);
        assertEquals(PilotAxes.NONE, state.script().axes(), "a pilot sits or a clamp holds: the order is not kept");
        assertSame(a, state.script().computer(), "but the script still holds the Helm");
    }

    @Test
    void eachSettingKeepsWhatTheScriptSetBefore() {
        HelmScriptState state = new HelmScriptState();
        Fake a = new Fake(1);
        state.input(a, FORWARD, true, 1);
        state.give(a, FACE, true, 2);
        state.dampener(a, false, 3);
        state.rcsLock(a, false, 4);
        HelmBlockEntity.Script script = state.script();
        assertEquals(FORWARD, script.axes());
        assertFalse(script.dampener());
        assertFalse(script.rcsLock());
        assertEquals(FACE, script.autopilot());
        state.input(a, PilotAxes.NONE, true, 5);
        assertEquals(FACE, state.script().autopilot(), "new axes leave the command");
        assertFalse(state.script().dampener());
    }

    @Test
    void anotherComputerTakesTheHelmWithNothingOfTheFirstsSettings() {
        HelmScriptState state = new HelmScriptState();
        Fake a = new Fake(1);
        Fake b = new Fake(2);
        state.input(a, FORWARD, true, 1);
        state.dampener(a, false, 2);
        state.give(a, FACE, true, 3);
        state.rcsLock(b, false, 4);
        assertTrue(state.owns(b));
        assertFalse(state.owns(a));
        HelmBlockEntity.Script script = state.script();
        assertEquals(PilotAxes.NONE, script.axes());
        assertTrue(script.dampener(), "a computer new to the Helm has its holds on, not the last one's");
        assertNull(script.autopilot());
    }

    @Test
    void aCommandGivenSaysWhatItReplacedAndWhetherItWasTheSameComputers() {
        HelmScriptState state = new HelmScriptState();
        Fake a = new Fake(1);
        HelmScriptState.Given first = state.give(a, FACE, true, 1);
        assertNull(first.before());
        assertFalse(first.own(), "the Helm was free");
        assertTrue(first.kept());
        Autopilot hold = new Autopilot.HoldPosition(1, 2, 3);
        HelmScriptState.Given again = state.give(a, hold, true, 2);
        assertEquals(FACE, again.before());
        assertTrue(again.own());
        HelmScriptState.Given other = state.give(new Fake(2), FACE, true, 3);
        assertEquals(hold, other.before());
        assertFalse(other.own());
        assertEquals(FACE, state.command());
    }

    @Test
    void aCommandIsNotKeptWhileTheVesselCannotBeFlownButTheScriptStillTakesTheHelm() {
        HelmScriptState state = new HelmScriptState();
        Fake a = new Fake(1);
        state.give(a, FACE, true, 1);
        HelmScriptState.Given refused = state.give(a, FACE, false, 2);
        assertFalse(refused.kept());
        assertEquals(FACE, refused.before());
        assertNull(state.command(), "the one it had is gone too, as it always was");
        assertTrue(state.owns(a));
    }

    @Test
    void endingACommandKeepsTheHelmWithItsAxesAndHolds() {
        HelmScriptState state = new HelmScriptState();
        Fake a = new Fake(1);
        state.input(a, FORWARD, true, 1);
        state.dampener(a, false, 1);
        state.give(a, FACE, true, 1);
        assertEquals(FACE, state.endCommand());
        assertNull(state.command());
        assertEquals(FORWARD, state.script().axes());
        assertFalse(state.script().dampener());
        assertNull(state.endCommand(), "nothing more to end");
    }

    @Test
    void endingACommandOfNoScriptDoesNothing() {
        HelmScriptState state = new HelmScriptState();
        assertNull(state.endCommand());
        assertNull(state.script());
    }

    @Test
    void aScriptIsBusyOnlyWithAnAxisTouchedOrACommandGiven() {
        HelmScriptState state = new HelmScriptState();
        assertFalse(state.busy(), "no script asks nothing");
        Fake a = new Fake(1);
        state.dampener(a, true, 1);
        assertFalse(state.busy(), "a hold alone asks nothing of the vessel");
        state.input(a, FORWARD, true, 1);
        assertTrue(state.busy());
        state.input(a, PilotAxes.NONE, true, 1);
        assertFalse(state.busy());
        state.give(a, FACE, true, 1);
        assertTrue(state.busy());
    }

    @Test
    void idlingDropsTheAxesAndTheCommandButKeepsTheComputerAndItsHolds() {
        HelmScriptState state = new HelmScriptState();
        Fake a = new Fake(1);
        state.input(a, FORWARD, true, 1);
        state.rcsLock(a, false, 1);
        state.give(a, FACE, true, 1);
        assertEquals(FACE, state.idle(), "the command it held, to be told ended");
        assertFalse(state.busy());
        assertEquals(PilotAxes.NONE, state.script().axes());
        assertFalse(state.script().rcsLock());
        assertTrue(state.owns(a));
    }

    @Test
    void releasingTheHelmDropsTheScriptAndReturnsItsCommand() {
        HelmScriptState state = new HelmScriptState();
        Fake a = new Fake(1);
        state.give(a, FACE, true, 1);
        assertEquals(FACE, state.release());
        assertNull(state.script());
        assertFalse(state.owns(a));
        assertNull(state.release());
    }

    @Test
    void theDeadMansSwitchCountsFromTheLastTimeTheScriptSpoke() {
        HelmScriptState state = new HelmScriptState();
        state.input(new Fake(1), FORWARD, true, 100);
        assertEquals(100, state.renewed());
        assertFalse(state.timedOut(100 + 200, 200), "exactly the timeout is not over it");
        assertTrue(state.timedOut(100 + 201, 200));
        assertFalse(state.timedOut(100 + 100_000, 0), "a switch of 0 is off");
        state.dampener(state.script().computer(), true, 250);
        assertFalse(state.timedOut(250 + 200, 200), "speaking again starts the time anew");
    }

    @Test
    void aScriptIsLostWhenItsComputerIsGoneOrItStoppedSpeaking() {
        HelmScriptState state = new HelmScriptState();
        Fake a = new Fake(1);
        assertFalse(state.lost(1000, true, 200), "no script, nothing to lose");
        state.input(a, FORWARD, true, 0);
        assertFalse(state.lost(20, true, 200), "attached and recent");
        a.attached = false;
        assertTrue(state.lost(40, true, 200), "the computer says it is gone");
        assertFalse(state.lost(41, false, 200), "the Helm only asks on its asking tick");
        assertTrue(state.lost(201, false, 200), "a script silent too long is lost, its computer there or not");
        a.attached = true;
        assertTrue(state.lost(201, true, 200));
    }

    @Test
    void theHelmDoesNotAskTheComputerBetweenItsAskingTicks() {
        HelmScriptState state = new HelmScriptState();
        Fake a = new Fake(1);
        state.input(a, FORWARD, true, 0);
        state.lost(5, false, 200);
        assertEquals(0, a.asked);
        state.lost(20, true, 200);
        assertEquals(1, a.asked);
    }

    @Test
    void aLostScriptLeavesAHoldUnlessTheHelmCoasts() {
        HelmScriptState state = new HelmScriptState();
        Fake a = new Fake(1);
        state.give(a, FACE, true, 1);
        assertEquals(FACE, state.lose());
        assertNull(state.script());
        assertTrue(state.holdsAfterLoss());

        HelmScriptState coasting = new HelmScriptState();
        coasting.setCoastOnLoss(true);
        coasting.input(a, FORWARD, true, 1);
        assertNull(coasting.lose());
        assertFalse(coasting.holdsAfterLoss(), "told to coast, the Helm lets the vessel go");
    }

    @Test
    void theHoldAfterALossEndsWhenAScriptSpeaksAgainOrAPilotSits() {
        HelmScriptState state = new HelmScriptState();
        Fake a = new Fake(1);
        state.input(a, FORWARD, true, 1);
        state.lose();
        assertTrue(state.holdsAfterLoss());
        assertFalse(state.pilotEndsLossHold(false), "an empty chair leaves it");
        assertTrue(state.holdsAfterLoss());
        assertTrue(state.pilotEndsLossHold(true));
        assertFalse(state.holdsAfterLoss());
        assertFalse(state.pilotEndsLossHold(true), "nothing left to end");

        state.lose();
        assertTrue(state.arrive(5), "a script speaking again ends it, and what is saved changed");
        assertFalse(state.holdsAfterLoss());
    }

    @Test
    void aScriptTakingAFreeHelmChangesWhatIsSavedAndOneSpeakingAgainDoesNot() {
        HelmScriptState state = new HelmScriptState();
        Fake a = new Fake(1);
        assertTrue(state.input(a, FORWARD, true, 1), "a Helm that flies is saved as holding");
        assertFalse(state.input(a, FORWARD, true, 2));
        assertFalse(state.dampener(a, true, 3));
        assertFalse(state.rcsLock(a, true, 4));
        assertFalse(state.give(a, FACE, true, 5).changed());
        assertFalse(state.give(new Fake(2), FACE, true, 6).changed(), "another computer takes a script that was there");
    }

    @Test
    void aCommandRefusedOnAFreeHelmStillTakesTheHelmAndChangesWhatIsSaved() {
        HelmScriptState state = new HelmScriptState();
        Fake a = new Fake(1);
        HelmScriptState.Given refused = state.give(a, FACE, false, 1);
        assertTrue(refused.changed(), "the script took a free Helm, so what is saved changed");
        assertFalse(refused.kept(), "a vessel that cannot be flown keeps no command");
        assertNull(refused.before());
        assertTrue(state.owns(a));
        assertNull(state.command());
    }

    @Test
    void endingTheHoldByHandSaysWhetherThereWasOne() {
        HelmScriptState state = new HelmScriptState();
        assertFalse(state.endLossHold());
        state.input(new Fake(1), FORWARD, true, 1);
        state.lose();
        assertTrue(state.endLossHold());
        assertFalse(state.holdsAfterLoss());
        assertFalse(state.endLossHold());
    }

    @Test
    void toldToCoastAHelmThatHoldsLetsGoAndTheSettingSaysWhetherItChanged() {
        HelmScriptState state = new HelmScriptState();
        state.input(new Fake(1), FORWARD, true, 1);
        state.lose();
        assertTrue(state.holdsAfterLoss());
        assertFalse(state.setCoastOnLoss(false), "already so");
        assertTrue(state.setCoastOnLoss(true));
        assertTrue(state.coastsOnLoss());
        assertFalse(state.holdsAfterLoss());
        assertTrue(state.setCoastOnLoss(false));
        assertFalse(state.holdsAfterLoss(), "holding again is for the next loss, not this one");
    }

    @Test
    void aHelmIsSavedAsHoldingWhileAScriptFliesItBecauseAComputerForgetsItsScriptOverARestart() {
        HelmScriptState state = new HelmScriptState();
        assertFalse(state.savesAsHolding());
        state.input(new Fake(1), FORWARD, true, 1);
        assertTrue(state.savesAsHolding());
        state.lose();
        assertTrue(state.savesAsHolding());
        state.endLossHold();
        assertFalse(state.savesAsHolding());

        HelmScriptState coasting = new HelmScriptState();
        coasting.setCoastOnLoss(true);
        coasting.input(new Fake(1), FORWARD, true, 1);
        assertFalse(coasting.savesAsHolding(), "a Helm that coasts has nothing to come back holding");
    }

    @Test
    void whatWasSavedComesBackAndACoastingHelmNeverHolds() {
        HelmScriptState state = new HelmScriptState();
        state.loadSaved(false, true);
        assertTrue(state.holdsAfterLoss());
        assertFalse(state.coastsOnLoss());
        state.loadSaved(true, true);
        assertTrue(state.coastsOnLoss());
        assertFalse(state.holdsAfterLoss(), "a setting to coast wins over an old hold");
        state.loadSaved(false, false);
        assertFalse(state.holdsAfterLoss());
        assertFalse(state.coastsOnLoss());
    }

    @Test
    void theMatchIsTheVesselNamedUntilItIsEnded() {
        HelmScriptState state = new HelmScriptState();
        assertFalse(state.matching());
        assertNull(state.matched());
        UUID vessel = UUID.randomUUID();
        state.match(vessel);
        assertTrue(state.matching());
        assertEquals(vessel, state.matched());
        UUID other = UUID.randomUUID();
        state.match(other);
        assertEquals(other, state.matched(), "a new match takes the old one's place");
        state.unmatch();
        assertFalse(state.matching());
        state.match(vessel);
        state.match(null);
        assertFalse(state.matching(), "no vessel in range ends the match");
    }

    @Test
    void theMatchAndTheScriptAreApartALostScriptDropsNoMatch() {
        HelmScriptState state = new HelmScriptState();
        UUID vessel = UUID.randomUUID();
        state.match(vessel);
        state.input(new Fake(1), FORWARD, true, 1);
        state.lose();
        assertEquals(vessel, state.matched(), "the Helm's own match is not the script's to lose");
        state.release();
        state.unmatch();
        assertNull(state.script());
    }
}
