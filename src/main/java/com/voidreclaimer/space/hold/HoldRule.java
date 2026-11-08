package com.voidreclaimer.space.hold;

import com.voidreclaimer.space.GravityField;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;

/**
 * Which ship's frame holds a body, and which way is up in it (the owner's answer of 2026-11-05: every field on a ship holds, at any
 * angle). Fields of one ship pulling the same way add up, to no more than normal gravity. The strongest wins; a body already held keeps
 * its frame until another pulls harder by {@link #SWITCH_MARGIN}, so it doesn't flicker where two faces' fields meet. Pure, so it is
 * unit tested.
 */
public final class HoldRule {
    /** Another frame must pull this much harder, as a share, to take a held body from the one holding it. */
    public static final double SWITCH_MARGIN = 0.1;

    private HoldRule() {}

    /** One field of a ship pulling a body: toward {@code -up} in the ship's coordinates, at {@code strength} blocks per tick squared. */
    public record Pull(UUID ship, Direction up, double strength) {}

    /** The frame a body is held in: its ship, its up there, and the pull along its down. */
    public record Frame(UUID ship, Direction up, double pull) {}

    /** The frame that holds a body pulled by {@code pulls}, given the one holding it now, or null where no ship's field pulls it. */
    @Nullable
    public static Frame frameFor(List<Pull> pulls, @Nullable Frame current) {
        Map<Key, Double> totals = new LinkedHashMap<>();
        for (Pull pull : pulls) {
            if (pull.strength() > 0.0) {
                totals.merge(new Key(pull.ship(), pull.up()), pull.strength(), Double::sum);
            }
        }
        if (totals.isEmpty()) {
            return null;
        }
        Key best = null;
        double bestStrength = 0.0;
        for (Map.Entry<Key, Double> entry : totals.entrySet()) {
            double strength = Math.min(GravityField.NORMAL, entry.getValue());
            // Equal pulls (where two faces' fields meet) go the same way every time, whatever order the fields came in: by direction.
            boolean tie = best != null && Math.abs(strength - bestStrength) <= 1.0E-12;
            if (best == null || strength > bestStrength + 1.0E-12 || tie && entry.getKey().up().ordinal() < best.up().ordinal()) {
                best = entry.getKey();
                bestStrength = strength;
            }
        }
        if (current != null) {
            Double held = totals.get(new Key(current.ship(), current.up()));
            if (held != null) {
                double heldStrength = Math.min(GravityField.NORMAL, held);
                if (bestStrength <= heldStrength * (1.0 + SWITCH_MARGIN)) {
                    return new Frame(current.ship(), current.up(), heldStrength);
                }
            }
        }
        return new Frame(best.ship(), best.up(), bestStrength);
    }

    /** For a point field, which has no face, the ship's axis nearest to "away from the pull": a body stands on that face of the ship. */
    public static Direction nearestUp(double awayX, double awayY, double awayZ) {
        return Direction.getNearest(awayX, awayY, awayZ);
    }

    private record Key(UUID ship, Direction up) {}

    /**
     * How to turn a held body as it is drawn on a ship turned by {@code orientation}, held with {@code up} as its up in the ship's
     * coordinates: the least turn that takes the world's up to the frame's up. Only the tilt: the renderer turns the body to its own yaw
     * after this, and that yaw is the world's (where the player looks), so the ship's yaw here would turn it twice.
     */
    public static org.joml.Quaterniond drawnTilt(org.joml.Quaterniondc orientation, Direction up) {
        org.joml.Vector3d worldUp = orientation.transform(new org.joml.Vector3d(up.getStepX(), up.getStepY(), up.getStepZ()));
        return new org.joml.Quaterniond().rotationTo(0, 1, 0, worldUp.x, worldUp.y, worldUp.z);
    }

    /**
     * How to turn a body walking in its frame as it is drawn on a ship turned by {@code orientation}: the whole frame, its up and its
     * yaw 0 ({@link FrameLook#reference}) both, so the renderer turns the body after this by its local look ({@code Hold.look}), not by
     * the world's yaw. On a wall the world's yaw says nothing about a look along the wall's up; the local look always does. With up +Y
     * on an unturned ship it is no turn, and the frame's turn of vanilla's look is {@link FrameLook#look}.
     */
    public static org.joml.Quaterniond frameTurn(org.joml.Quaterniondc orientation, Direction up) {
        net.minecraft.world.phys.Vec3 u = new net.minecraft.world.phys.Vec3(up.getStepX(), up.getStepY(), up.getStepZ());
        net.minecraft.world.phys.Vec3 forward = FrameLook.reference(up);
        net.minecraft.world.phys.Vec3 left = u.cross(forward);
        // Vanilla's left, up and forward (+X, +Y, +Z) go to the frame's: the columns of the turn.
        org.joml.Matrix3d basis = new org.joml.Matrix3d(left.x, left.y, left.z, u.x, u.y, u.z, forward.x, forward.y, forward.z);
        return new org.joml.Quaterniond(orientation).mul(new org.joml.Quaterniond().setFromNormalized(basis));
    }
}
