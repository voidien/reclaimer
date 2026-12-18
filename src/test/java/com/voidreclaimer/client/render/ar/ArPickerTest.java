package com.voidreclaimer.client.render.ar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What the client's look sender sends each tick ({@link ArPicker#toSend}): review finding 5 of display-events-world. */
class ArPickerTest {
    private static final Vec3 EYE = new Vec3(0, 1.6, 0);
    private static final ArPicker.Pick A_BUTTON = new ArPicker.Pick(1, "ui", "button", new Vec3(0, 1.6, 3));
    private static final ArPicker.Pick A_LABEL = new ArPicker.Pick(1, "ui", "label", new Vec3(1, 1.6, 3));
    private static final ArPicker.Pick B_BUTTON = new ArPicker.Pick(2, "ui", "button", new Vec3(0, 1.6, -3));

    @Test
    void theSameObjectOrTooSoonSendsNothing() {
        assertNull(ArPicker.toSend(A_BUTTON, A_BUTTON, 100, 0, EYE), "still the same object");
        assertNull(ArPicker.toSend(null, null, 100, 0, EYE), "still nothing");
        assertNull(ArPicker.toSend(A_LABEL, A_BUTTON, 100, 100 - ArPicker.GAP + 1, EYE), "under the gap: the latest waits");
        assertEquals(List.of(A_LABEL), ArPicker.toSend(A_LABEL, A_BUTTON, 100, 100 - ArPicker.GAP, EYE), "at the gap it goes");
    }

    @Test
    void turningToAnotherComputerLeavesTheFirstThenLooks() {
        assertEquals(List.of(new ArPicker.Pick(1, "", "", EYE), B_BUTTON), ArPicker.toSend(B_BUTTON, A_BUTTON, 100, 0, EYE));
        assertEquals(List.of(A_LABEL), ArPicker.toSend(A_LABEL, A_BUTTON, 100, 0, EYE), "the same computer: no leave");
        assertEquals(List.of(new ArPicker.Pick(1, "", "", EYE)), ArPicker.toSend(null, A_BUTTON, 100, 0, EYE), "looking away");
    }
}
