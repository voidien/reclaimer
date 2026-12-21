package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ryanhcode.sable.companion.math.Pose3d;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/**
 * {@code debug look}'s turn of a held body ({@link AimLook}, held-look-turn): the hold's look, which its view is drawn from, is set so the
 * view goes along the asked direction in the world, through a turned frame and about a leaning up alike.
 */
class AimLookTest {
    /** A frame turned off every axis, so a look measured in the world's own would be off. */
    private static final Pose3d POSE = new Pose3d(new Vector3d(100.5, 80.0, -20.25),
            new Quaterniond().rotateY(Math.toRadians(35)).rotateX(Math.toRadians(20)).rotateZ(Math.toRadians(25)), new Vector3d(), new Vector3d(1, 1, 1));

    private static Hold hold(Direction face) {
        return new Hold(new UUID(3L, 4L), face, 0.08, Vec3.ZERO);
    }

    /** Where the hold's look views in the world, as the held camera draws it. */
    private static Vec3 view(Hold hold) {
        return POSE.transformNormal(FrameLook.look(Holds.lookBasis(hold), hold.look.yaw(), hold.look.pitch()));
    }

    private static double degrees(Vec3 a, Vec3 b) {
        return Math.toDegrees(Math.atan2(a.cross(b).length(), a.dot(b)));
    }

    @Test
    void theViewGoesWhereItWasAimedThroughATurnedFrame() {
        Hold hold = hold(Direction.UP);
        Vec3 world = new Vec3(3.0, -1.5, 4.0);
        assertTrue(AimLook.aim(hold, POSE, world, 10.0f, hold.upVector()));
        assertNotNull(hold.look);
        double off = degrees(world, view(hold));
        assertTrue(off < 0.01, "the held view is " + off + "° off where it was aimed");
    }

    /** On a rock's rough side the box leans off its face's axis: the look is measured about that up, as the hold measures it. */
    @Test
    void aLeaningUpIsMeasuredAboutItsOwnUp() {
        Hold hold = hold(Direction.EAST);
        Vec3 lean = new Vec3(0.9, 0.3, -0.2).normalize();
        Vec3 world = new Vec3(-0.4, 0.2, 1.0);
        assertTrue(AimLook.aim(hold, POSE, world, 0.0f, lean));
        assertEquals(lean, hold.lookUp, "the look is measured about the up its box stands along");
        double off = degrees(world, view(hold));
        assertTrue(off < 0.01, "the held view is " + off + "° off where it was aimed");
    }

    /** Straight along up a look has no yaw of its own: the one it had stays, so the view doesn't spin. */
    @Test
    void straightAlongUpKeepsTheYawItHad() {
        Hold hold = hold(Direction.UP);
        hold.look = new FrameLook.Angles(123.0f, 10.0f);
        hold.lookUp = hold.upVector();
        Vec3 up = POSE.transformNormal(hold.upVector());
        assertTrue(AimLook.aim(hold, POSE, up.scale(2.0), -50.0f, hold.upVector()));
        assertEquals(123.0f, hold.look.yaw(), 1.0e-4f);
        assertEquals(-90.0f, hold.look.pitch(), 1.0e-3f);
    }

    /** A hold with no look yet takes the world yaw where its look has none. */
    @Test
    void noLookYetTakesTheWorldYaw() {
        Hold hold = hold(Direction.UP);
        Vec3 down = POSE.transformNormal(hold.upVector()).scale(-1.0);
        assertTrue(AimLook.aim(hold, POSE, down, -50.0f, hold.upVector()));
        assertEquals(-50.0f, hold.look.yaw(), 1.0e-4f);
    }

    /** A crossing's word not yet taken is forgotten, as the mouse's turn forgets it: else the next tick would measure the view anew. */
    @Test
    void aCrossingsWordIsForgotten() {
        Hold hold = hold(Direction.UP);
        hold.lookFrom = new Quaterniond().rotateY(1.0);
        assertTrue(AimLook.aim(hold, POSE, new Vec3(1.0, 0.0, 0.0), 0.0f, hold.upVector()));
        assertNull(hold.lookFrom);
    }

    @Test
    void noWayToLookChangesNothing() {
        Hold hold = hold(Direction.UP);
        FrameLook.Angles had = new FrameLook.Angles(5.0f, 6.0f);
        hold.look = had;
        Quaterniond word = new Quaterniond();
        hold.lookFrom = word;
        assertFalse(AimLook.aim(hold, POSE, Vec3.ZERO, 0.0f, hold.upVector()));
        assertFalse(AimLook.aim(hold, POSE, new Vec3(Double.NaN, 1.0, 0.0), 0.0f, hold.upVector()));
        assertSame(had, hold.look);
        assertSame(word, hold.lookFrom);
        assertNull(hold.lookUp);
    }
}
