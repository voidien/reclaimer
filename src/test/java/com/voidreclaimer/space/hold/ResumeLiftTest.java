package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.body.BodyBoxes.Box;
import java.util.List;
import java.util.OptionalDouble;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** How far a body held again from a save is lifted out of blocks built on its spot while it was away. */
class ResumeLiftTest {
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private static List<Box> body(double x, double y, double z) {
        return List.of(TurnedSweep.bodyBox(UP, new Vec3(x, y, z), 0.6, 1.8));
    }

    private static List<Box> block(double x, double y, double z) {
        return List.of(Box.of(new AABB(x, y, z, x + 1, y + 1, z + 1)));
    }

    @Test
    void aBodyStandingFlushOnADeckIsNotLifted() {
        assertEquals(OptionalDouble.of(0.0), ResumeLift.clear(body(0.5, 1.0, 0.5), block(0, 0, 0), UP));
    }

    @Test
    void aBodyBarelySunkIntoItsDeckIsLeftAlone() {
        assertEquals(OptionalDouble.of(0.0), ResumeLift.clear(body(0.5, 0.995, 0.5), block(0, 0, 0), UP));
    }

    @Test
    void aBodyInABlockBuiltOnItsSpotIsLiftedOutOfIt() {
        // Its feet half a block deep in a block: lifted 0.5, the least that clears it, to the step it can be found at.
        OptionalDouble lift = ResumeLift.clear(body(0.5, 0.5, 0.5), block(0, 0, 0), UP);
        assertTrue(lift.isPresent());
        assertEquals(0.5, lift.getAsDouble(), 0.1);
    }

    @Test
    void aBodyInATallColumnIsLiftedOverTheWholeOfIt() {
        List<Box> column = List.of(Box.of(new AABB(0, 0, 0, 1, 3, 1)));
        OptionalDouble lift = ResumeLift.clear(body(0.5, 0.5, 0.5), column, UP);
        assertTrue(lift.isPresent());
        assertEquals(2.5, lift.getAsDouble(), 0.1);
    }

    @Test
    void aBodyDeeperThanTheMostItIsLiftedIsLeftWhereItIs() {
        List<Box> wall = List.of(Box.of(new AABB(0, 0, 0, 1, 10, 1)));
        assertTrue(ResumeLift.clear(body(0.5, 0.5, 0.5), wall, UP).isEmpty());
    }

    @Test
    void aSidewaysFaceLiftsAlongItsOwnAxis() {
        Vec3 east = new Vec3(1, 0, 0);
        List<Box> sideways = List.of(TurnedSweep.bodyBox(east, new Vec3(0.5, 0.5, 0.5), 0.6, 1.8));
        OptionalDouble lift = ResumeLift.clear(sideways, block(0, 0, 0), east);
        assertTrue(lift.isPresent());
        assertEquals(0.5, lift.getAsDouble(), 0.1);
    }
}
