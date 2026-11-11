package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The way a held body's pull and walk go on its face's axis ({@link Holds#moveUp}): a noted face counts only while it is fresh. */
class MoveUpTest {
    private static final Vec3 AXIS = new Vec3(0, 1, 0);
    private static final Vec3 LEANING = new Vec3(0, Math.cos(Math.toRadians(30)), Math.sin(Math.toRadians(30)));

    private static Hold standing(Vec3 ground, Vec3 sweptUp) {
        Hold hold = new Hold(new UUID(1, 2), Direction.UP, 0.08, Vec3.ZERO);
        hold.exactUp = AXIS;
        hold.grounded = true;
        hold.ground = ground;
        hold.sweptUp = sweptUp;
        return hold;
    }

    /** Beside the world's blocks its box is moved along the axis and the face it stands on is noted: it is pressed onto that face. */
    @Test
    void aFaceNotedOnTheAxisIsPressedOn() {
        assertEquals(LEANING, Holds.moveUp(standing(LEANING, AXIS)));
    }

    /**
     * On the tick its up comes back onto the axis from off it, the face its last turned move noted is stale (its box was last moved along
     * another up): it is pressed along the axis, as with no face noted.
     */
    @Test
    void aFaceLeftFromATurnedMoveIsNotPressedOnOnceUpIsBackOnTheAxis() {
        assertEquals(AXIS, Holds.moveUp(standing(LEANING, LEANING)));
        assertEquals(AXIS, Holds.moveUp(standing(LEANING, null)));
        assertEquals(AXIS, Holds.moveUp(standing(null, AXIS)));
    }
}
