package com.voidreclaimer.space.hold;

import com.voidreclaimer.space.GravityField;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;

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

    /**
     * One field of a ship pulling a body: toward {@code -exact} in the ship's coordinates, at {@code strength} blocks per tick squared.
     * {@code up} is the ship's face it stands on: a plane field's own, a point field's nearest ({@link #nearestUp}). {@code exact} is the
     * way it pulls, a unit vector: a plane field's face again, a point field's "away from its centre" (plan step 3.2).
     */
    public record Pull(UUID ship, Direction up, double strength, Vec3 exact) {
        /** A pull straight along the face {@code up}, as a plane field's is. */
        public Pull(UUID ship, Direction up, double strength) {
            this(ship, up, strength, axis(up));
        }
    }

    /**
     * The frame a body is held in: its ship, its face there, the pull along its down, and its up exactly ({@code exact}, a unit vector in the
     * ship's coordinates): the face's axis on a plane field, away from the centre on a point field.
     */
    public record Frame(UUID ship, Direction up, double pull, Vec3 exact) {
        /** A frame straight along the face {@code up}. */
        public Frame(UUID ship, Direction up, double pull) {
            this(ship, up, pull, axis(up));
        }
    }

    /** A unit vector along {@code face}. */
    public static Vec3 axis(Direction face) {
        return new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
    }

    /** {@code up} made unit long, or {@code face}'s axis where it has no length or isn't finite (a body at a point field's very centre). */
    public static Vec3 unitOr(Vec3 up, Direction face) {
        return unitOr(up, axis(face));
    }

    /** {@code up} one long, or {@code other} where it has no length or isn't finite. */
    public static Vec3 unitOr(Vec3 up, Vec3 other) {
        double length = up.length();
        // NaN fails every comparison, so a NaN length falls to the other too.
        if (!(length > 1.0E-9 && Double.isFinite(length))) {
            return other;
        }
        // One already unit long is kept as it is, so a saved up comes back to the bit.
        return Math.abs(length - 1.0) < 1.0E-12 ? up : up.scale(1.0 / length);
    }

    /**
     * How far, in degrees, the up a player's client says its box turned to may be from the server's own exact up and still be taken
     * ({@link #claimedUp}). Wide enough for moves that come bunched near a point field's middle (a sprint a block from it turns the up
     * 16 degrees a tick); a box is swept among the blocks whatever its up, so a false one gains a lean of this much and no way through.
     */
    public static final double MOST_SWEPT_OFF = 20.0;

    /**
     * The up the server turns a held player's box to before it measures a move claim: {@code claimed}, the one its client turned to,
     * where that is a finite unit vector within {@link #MOST_SWEPT_OFF} of {@code exact}, the server's own; {@code exact} otherwise.
     */
    public static Vec3 claimedUp(@Nullable Vec3 claimed, Vec3 exact) {
        // Exactly a unit vector, as a turned box's up has to be.
        return takesUp(claimed, exact) ? unitOr(claimed, exact) : exact;
    }

    /** Whether {@link #claimedUp} takes {@code claimed}: a finite unit vector within {@link #MOST_SWEPT_OFF} of {@code exact}. */
    public static boolean takesUp(@Nullable Vec3 claimed, Vec3 exact) {
        // NaN fails both comparisons.
        return claimed != null && Math.abs(claimed.lengthSqr() - 1.0) < 1.0E-6 && claimed.dot(exact) >= Math.cos(Math.toRadians(MOST_SWEPT_OFF));
    }

    /** The frame that holds a body pulled by {@code pulls}, given the one holding it now, or null where no ship's field pulls it. */
    @Nullable
    public static Frame frameFor(List<Pull> pulls, @Nullable Frame current) {
        Map<Key, Double> totals = new LinkedHashMap<>();
        // Each frame's exact up: its fields' ways, each weighted by how hard it pulls.
        Map<Key, Vec3> ways = new LinkedHashMap<>();
        for (Pull pull : pulls) {
            if (pull.strength() > 0.0) {
                Key key = new Key(pull.ship(), pull.up());
                totals.merge(key, pull.strength(), Double::sum);
                ways.merge(key, unitOr(pull.exact(), pull.up()).scale(pull.strength()), Vec3::add);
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
                    Key kept = new Key(current.ship(), current.up());
                    return new Frame(current.ship(), current.up(), heldStrength, unitOr(ways.get(kept), current.up()));
                }
            }
        }
        return new Frame(best.ship(), best.up(), bestStrength, unitOr(ways.get(best), best.up()));
    }

    /** A body a spinning ship already holds is kept down to this share of the least pull that takes one, so it doesn't flicker there. */
    public static final double SPIN_KEEP = 0.8;
    /** A body a spinning ship holds keeps its face while "toward the axis" is within this of it, degrees: past the 45 where another is nearer. */
    public static final double SPIN_FACE_KEEP_DEGREES = 55.0;

    /**
     * Whether a spinning ship's pull, {@code pull}, takes a body into its frame: at least {@code least} (config
     * {@code gravity.spinHoldShare} of normal gravity), so a ship that is only steering takes nothing; a little under it for a body
     * the ship holds already.
     */
    public static boolean spinHolds(double pull, double least, boolean heldThere) {
        return pull > 0.0 && pull >= least * (heldThere ? SPIN_KEEP : 1.0);
    }

    /**
     * The face a body pulled by a ship's spin stands on, "away" being toward the axis in the ship's frame: the nearest
     * ({@link #nearestUp}), but the face it has, {@code current}, for as long as that is within {@link #SPIN_FACE_KEEP_DEGREES}, so a
     * body in a corner of the rim, where two faces are as near, keeps one.
     */
    public static Direction spinUp(double awayX, double awayY, double awayZ, @Nullable Direction current) {
        double length = Math.sqrt(awayX * awayX + awayY * awayY + awayZ * awayZ);
        if (current != null && length > 0.0
                && (awayX * current.getStepX() + awayY * current.getStepY() + awayZ * current.getStepZ()) / length >= Math.cos(Math.toRadians(SPIN_FACE_KEEP_DEGREES))) {
            return current;
        }
        return nearestUp(awayX, awayY, awayZ);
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
    public static Quaterniond drawnTilt(Quaterniondc orientation, Direction up) {
        return drawnTilt(orientation, axis(up));
    }

    /** {@link #drawnTilt(Quaterniondc, Direction)} for any up, a unit vector in the ship's coordinates: a body leaning off its face's axis (plan step 3.2d). */
    public static Quaterniond drawnTilt(Quaterniondc orientation, Vec3 up) {
        org.joml.Vector3d worldUp = orientation.transform(new org.joml.Vector3d(up.x, up.y, up.z));
        return new Quaterniond().rotationTo(0, 1, 0, worldUp.x, worldUp.y, worldUp.z);
    }

    /**
     * How to turn a body walking in its frame as it is drawn on a ship turned by {@code orientation}: the whole frame, its up and its
     * yaw 0 ({@link FrameLook#reference}) both, so the renderer turns the body after this by its local look ({@code Hold.look}), not by
     * the world's yaw. On a wall the world's yaw says nothing about a look along the wall's up; the local look always does. With up +Y
     * on an unturned ship it is no turn, and the frame's turn of vanilla's look is {@link FrameLook#look}.
     */
    public static Quaterniond frameTurn(Quaterniondc orientation, Direction up) {
        return frameTurn(orientation, FrameLook.basis(up));
    }

    /** {@link #frameTurn(Quaterniondc, Direction)} for a body whose look is measured in {@code basis}: one leaning off its face's axis (plan step 3.2d). */
    public static Quaterniond frameTurn(Quaterniondc orientation, FrameLook.Basis basis) {
        Vec3 u = basis.up();
        Vec3 forward = basis.forward();
        Vec3 left = basis.left();
        // Vanilla's left, up and forward (+X, +Y, +Z) go to the frame's: the columns of the turn.
        Matrix3d columns = new Matrix3d(left.x, left.y, left.z, u.x, u.y, u.z, forward.x, forward.y, forward.z);
        return new Quaterniond(orientation).mul(new Quaterniond().setFromNormalized(columns));
    }

    /**
     * How far a body's Mag Boots reach to draw it in: {@code drone}, the reach of a Drone's, by {@code size}, the body's scale over a
     * Drone's (a smaller body reaches as a Drone does); at least {@code least}, the reach with no pull-in, and at most {@code most}.
     */
    public static double bootsDraw(double drone, double size, double least, double most) {
        return Math.min(most, Math.max(least, drone * Math.max(1.0, size)));
    }

    /** The depths to look for a block at under a body's feet: {@code first}, then every block of the way down to {@code reach}, then {@code reach}. */
    public static double[] depths(double first, double reach) {
        int steps = (int) Math.ceil(Math.max(0.0, reach - first));
        double[] out = new double[steps + 1];
        for (int i = 0; i < steps; i++) {
            out[i] = first + i;
        }
        out[steps] = Math.max(first, reach);
        return out;
    }
}
