package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.ClientResets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Esc from a machine opened from the Control tab goes back to the tab; every other way out of it ends that (docs/design/ui.md). */
class ControlReturnTest {
    private final Object machine = new Object();
    private final Object other = new Object();

    @BeforeEach
    void forget() {
        ControlReturn.clear();
    }

    /** A row asked, and the far machine's screen opened. */
    private void openedFromControl() {
        ControlReturn.asked();
        ControlReturn.opened(machine, true);
    }

    @Test
    void aFarScreenAnsweringARowGoesBackOnEsc() {
        openedFromControl();
        assertTrue(ControlReturn.returns(machine));
        assertFalse(ControlReturn.returns(other));
        assertFalse(ControlReturn.returns(null));
    }

    @Test
    void nothingAskedKeepsNothing() {
        ControlReturn.opened(machine, true);
        assertFalse(ControlReturn.returns(machine), "a far screen opened from the far list or by hand closes as it always did");
    }

    @Test
    void aRefusalEndsTheAskSoALaterFarScreenClosesAsUsual() {
        ControlReturn.asked();
        ControlReturn.refused();
        ControlReturn.opened(machine, true);
        assertFalse(ControlReturn.returns(machine));
    }

    @Test
    void anActionBarMessageInTheMachinesScreenKeepsTheReturn() {
        openedFromControl();
        ControlReturn.refused();
        assertTrue(ControlReturn.returns(machine));
    }

    @Test
    void anotherScreenFirstEndsTheAsk() {
        ControlReturn.asked();
        ControlReturn.opened(other, false);
        ControlReturn.opened(machine, true);
        assertFalse(ControlReturn.returns(machine), "the pause menu, death's screen or a menu that is not far took the ask");
    }

    @Test
    void aMenuThatIsNotFarIsNotKept() {
        ControlReturn.asked();
        ControlReturn.opened(machine, false);
        assertFalse(ControlReturn.returns(machine));
    }

    @Test
    void anotherScreenOverTheMachineEndsTheReturn() {
        openedFromControl();
        ControlReturn.opened(other, false);
        assertFalse(ControlReturn.returns(machine));
    }

    @Test
    void theKeptScreenOpenedAgainStaysKept() {
        openedFromControl();
        ControlReturn.opened(machine, true);
        assertTrue(ControlReturn.returns(machine));
    }

    @Test
    void theMachineClosedAnotherWayEndsTheReturn() {
        openedFromControl();
        ControlReturn.closed(other);
        assertTrue(ControlReturn.returns(machine), "another screen closing leaves it");
        ControlReturn.closed(machine);
        assertFalse(ControlReturn.returns(machine));
        assertTrue(ControlReturn.held() == 0, "a closed screen is not held on to");
    }

    @Test
    void aRespawnOrDimensionChangeEndsIt() {
        openedFromControl();
        ControlReturn.clear();
        assertFalse(ControlReturn.returns(machine));
        ControlReturn.asked();
        ControlReturn.clear();
        ControlReturn.opened(machine, true);
        assertFalse(ControlReturn.returns(machine));
    }

    @Test
    void leavingTheWorldEndsIt() {
        openedFromControl();
        assertTrue(ControlReturn.held() == 1);
        assertTrue(ClientResets.lines().contains("control return: 1"), ClientResets.lines().toString());
        ClientResets.resetAll();
        assertFalse(ControlReturn.returns(machine));
        assertTrue(ControlReturn.held() == 0);
    }
}
