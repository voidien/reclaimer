package com.voidreclaimer.space.hold;

import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

/**
 * A crossing's look for a crew member its hold took back before the arrived ship's exact turn (out in deep space, when the crossing's
 * settle task is held up; idea n1201f-reheld-crew-look, known issue tilted-crew-view). The server tells the crew member's own client the
 * ship's orientation the turn starts from ({@code HeldStatePayload.lookFrom}, {@link Holds#lookAlong}); its hold keeps it
 * ({@link Hold#lookFrom}, {@link #hear}) and, at its next tick, measures the view the player has then by it ({@link #take}). Its hold then
 * carries the view through the turn as it carries one the mouse turned ({@link Holds#face}), so it ends looking where it looked in the
 * ship's frame. Measured on the client at that tick, not on the server at the turn, the look keeps any turn the mouse made in between
 * (one made while the hold's word waited for its ship, which vanilla turns). Client side, and a test's player's stand-in for one; nothing
 * of it is saved, and the server's own copy of a real player's hold never gets the look (the reviewer of reheld-crew-look).
 */
final class CrewLook {
    private CrewLook() {}

    /**
     * Its own client heard {@code lookFrom} on its player's hold: kept on the hold to be measured at its next tick, unless the hold has a
     * look already (its mouse turned it, so it carries the view already) or the player rides (the mouse leaves a rider's look to vanilla,
     * {@link Holds#turnLook}). True if kept.
     */
    static boolean hear(Hold hold, @Nullable Quaterniondc lookFrom, boolean riding) {
        if (lookFrom == null || hold.look != null || riding) {
            return false;
        }
        hold.lookFrom = new Quaterniond(lookFrom);
        return true;
    }

    /** {@code view}, a direction in the world, in the frame of a ship whose orientation was {@code orientation}: a unit vector. */
    static Vec3 inFrame(Quaterniondc orientation, Vec3 view) {
        Vector3d turned = orientation.transformInverse(new Vector3d(view.x, view.y, view.z));
        double length = turned.length();
        return length > 1.0E-9 ? new Vec3(turned.x / length, turned.y / length, turned.z / length) : Vec3.ZERO;
    }

    /**
     * The hold's next tick, before it is walked: a kept {@code lookFrom} gives the hold the look along {@code view} (where the player looks
     * in the world now; {@code yaw} its world yaw, for a look straight along up) measured by it, about {@code boxUp} (the up its box stands
     * along, {@code Holds.boxUp}), if the hold still has no look, and the player walks in its frame and rides nothing, as the mouse's own
     * turn asks ({@link Holds#turnLook}). It is forgotten either way: kept on, it would measure a later view by a pose the hull left long
     * ago. True if it gave the look.
     */
    static boolean take(Hold hold, Vec3 view, float yaw, Vec3 boxUp, boolean walks, boolean riding) {
        Quaterniondc from = hold.lookFrom;
        hold.lookFrom = null;
        if (from == null || hold.look != null || !walks || riding) {
            return false;
        }
        Vec3 inFrame = inFrame(from, view);
        // A NaN or zero view (never seen, but a word is a word) is no way to look.
        if (!(inFrame.lengthSqr() > 0.5)) {
            return false;
        }
        // As Holds.carryLook does for a hold with no look: the look is measured about the up its box stands along now.
        hold.lookUp = boxUp;
        hold.look = FrameLook.fromLook(FrameLook.basis(hold.up, boxUp), inFrame, yaw);
        return true;
    }
}
