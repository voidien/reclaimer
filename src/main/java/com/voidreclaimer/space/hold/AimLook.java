package com.voidreclaimer.space.hold;

import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.world.phys.Vec3;

/**
 * {@code debug look <pos>}'s turn of a held player's view (held-look-turn, 2026-12-20; known issue aim-face). A player held in a frame it
 * walks in looks by its hold's look ({@link Hold#look}): each tick {@code Holds.face} sets its world yaw and pitch from it, and the held
 * camera ({@code HeldCamera}) draws the view from it, so a debug look that set the world yaw and pitch alone was undone at once and never
 * moved the view. This turns the hold's look instead, as the mouse's own turn does ({@code Holds.turnLook}): along a direction in the
 * world, measured in the frame about the up the body's box stands along, and the world yaw and pitch follow. A player the mouse's turn
 * leaves to vanilla (held in no frame, riding, flying, or its frame's ship not on this side) is left to the caller. A debug tool's: the
 * hold's look is the client's alone and nothing of it is saved or sent.
 */
public final class AimLook {
    private AimLook() {}

    /**
     * Turns {@code player}'s held look along {@code world}, a direction in the world from its camera (any length but zero). False, and
     * nothing changed, when the mouse's turn would leave it to vanilla, or the direction is no way to look. Client side.
     */
    public static boolean aim(net.minecraft.world.entity.player.Player player, Vec3 world) {
        Hold hold = Holds.of(player);
        // As the mouse's turn asks (Holds.turnLook): a rider turns its seat, a flyer turns in the world.
        if (hold == null || player.isPassenger() || !Holds.walksInFrame(player)) {
            return false;
        }
        Pose3dc pose = Holds.pose(player.level(), hold.ship);
        if (pose == null || !aim(hold, pose, world, player.getYRot(), Holds.boxUp(hold))) {
            return false;
        }
        Holds.face(player, pose, hold, false);
        // The view is there at once, not smeared from last frame's angles.
        player.yRotO = player.getYRot();
        player.xRotO = player.getXRot();
        return true;
    }

    /**
     * The hold's look set to view along {@code world} through {@code pose}, measured about {@code boxUp} (the up its box stands along,
     * {@code Holds.boxUp}), as {@code Holds.carryLook} would leave it measured. Its yaw is the one nearest the look it had (else
     * {@code yaw}, the world yaw), and kept when the view is straight along up. A crossing's word not yet taken is forgotten, as the
     * mouse's turn forgets it. False, and nothing changed, for a zero or NaN direction.
     */
    static boolean aim(Hold hold, Pose3dc pose, Vec3 world, float yaw, Vec3 boxUp) {
        Vec3 inFrame = pose.transformNormalInverse(world);
        double length = inFrame.length();
        // A NaN fails every comparison: no way to look either.
        if (!(length > 1.0E-9)) {
            return false;
        }
        float lastYaw = hold.look != null ? hold.look.yaw() : yaw;
        hold.lookUp = boxUp;
        hold.lookFrom = null;
        hold.look = FrameLook.fromLook(FrameLook.basis(hold.up, boxUp), inFrame.scale(1.0 / length), lastYaw);
        return true;
    }
}
