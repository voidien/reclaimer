package com.voidreclaimer.client.input;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.ship.PilotInput;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.player.Input;
import org.junit.jupiter.api.Test;

/**
 * At the Helm, Shift heaves the ship down unless it is a Shift+key binding's modifier, such as the Ore Prospector's Shift+K: flight's
 * rule ({@link ShiftThrust}, {@link ShiftThrustTest}) applied to heave (helm-shift-heave).
 */
class HelmShiftHeaveTest {
    /** The Helm's axes for one tick of keys, with Shift stepped as {@code shift}. */
    private static PilotInput axes(Input input, ShiftThrust shift) {
        return ClientPilotController.axes(input, shift, false, false, false, false, false, false);
    }

    /** Steps through ticks as {@link ShiftThrustTest} does ("s" Shift alone, "k" Shift with the key down, "-" neither): each tick's heave. */
    private static List<Integer> heave(String ticks) {
        ShiftThrust shift = ShiftThrust.IDLE;
        List<Integer> heave = new ArrayList<>();
        for (char tick : ticks.toCharArray()) {
            Input input = new Input();
            input.shiftKeyDown = tick != '-';
            shift = shift.next(input.shiftKeyDown, tick == 'k');
            heave.add(axes(input, shift).heave());
        }
        return heave;
    }

    @Test
    void shiftAloneHeavesDown() {
        assertEquals(List.of(-1, -1, -1), heave("sss"));
    }

    @Test
    void shiftAsAShiftKeyModifierDoesNotHeave() {
        assertEquals(List.of(0, 0, 0), heave("kkk"), "Shift and K together: the ship does not move");
        assertEquals(List.of(-1, -1, 0, 0, 0, 0, 0), heave("sskksss"), "a chord heaves only for its ticks before the key, none after");
    }

    @Test
    void aLongDescentHeavesAgainOnceTheKeyIsLetGo() {
        String lead = "s".repeat(ShiftThrust.CHORD_TICKS + 1);
        List<Integer> heave = heave(lead + "k" + "s");
        assertEquals(0, heave.get(lead.length()), "not while the key is down");
        assertEquals(-1, heave.get(lead.length() + 1), "Shift held to descend goes on descending");
    }

    @Test
    void theOtherKeysStillFlyDuringAChord() {
        Input input = new Input();
        input.shiftKeyDown = true;
        input.up = true;
        input.jumping = true;
        PilotInput axes = axes(input, ShiftThrust.IDLE.next(true, true));
        assertEquals(1, axes.surge(), "W still goes forward while Shift+K is held");
        assertEquals(1, axes.heave(), "Space heaves up, with no Shift to cancel it");
    }
}
