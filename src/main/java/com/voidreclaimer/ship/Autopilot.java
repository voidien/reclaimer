package com.voidreclaimer.ship;

import javax.annotation.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * A command a script gives the Helm in place of flying every axis itself (CC item 2, "The autopilot"): each tick it says what the Helm
 * should bring the vessel to, and the Helm's own steering does it with the real thrusters. Pure, so the numbers can be unit-tested.
 *
 * <p>A command names a way to face, a velocity to hold, or both. An axis the script holds itself ({@link PilotAxes}) wins on that
 * axis, as a key wins over a hold. The commands are the Helm's Lua functions, one each, so the set is closed: a new one is a new
 * function.
 */
public sealed interface Autopilot permits Autopilot.ApproachDock, Autopilot.FaceDirection, Autopilot.FaceVelocity, Autopilot.HoldPosition, Autopilot.MatchVelocity {
    /** How a command ends when the vessel it keeps pace with is too far off, or gone. */
    String OUT_OF_RANGE = com.voidreclaimer.api.event.HelmAutopilotEndedEvent.OUT_OF_RANGE;
    /** How a command ends when a Docking Clamp took the vessel: the one it flew in to, or any, under a command that flies in to none. */
    String DOCKED = com.voidreclaimer.api.event.HelmAutopilotEndedEvent.DOCKED;
    /** How a command ends when the Docking Clamp it flew in to turned the vessel away. */
    String REFUSED = com.voidreclaimer.api.event.HelmAutopilotEndedEvent.REFUSED;
    /** How {@code approachDock} ends after waiting too long off a clamp that would not take the vessel. */
    String NOT_READY = com.voidreclaimer.api.event.HelmAutopilotEndedEvent.NOT_READY;
    /** How a command ends when its script ends it, lets go of the Helm, or ends the match it kept pace with. */
    String CLEARED = com.voidreclaimer.api.event.HelmAutopilotEndedEvent.CLEARED;
    /** How a command ends when a command of another name, or another computer, takes its place. */
    String REPLACED = com.voidreclaimer.api.event.HelmAutopilotEndedEvent.REPLACED;
    /** How a command ends when a player takes the Helm's chair. */
    String PILOT = com.voidreclaimer.api.event.HelmAutopilotEndedEvent.PILOT;
    /** How a command ends when the Helm loses its script. */
    String SCRIPT_LOST = com.voidreclaimer.api.event.HelmAutopilotEndedEvent.SCRIPT_LOST;

    /**
     * What a command is told of the vessel each tick.
     *
     * @param position      where the Helm is in the world
     * @param velocity      the vessel's velocity in the world, blocks a second
     * @param orientation   turns the ship's frame into the world's
     * @param stopsPositive what the thrusters can take off a motion along each of the ship's axes, its positive way, blocks a second each
     *                      second; the ship's frame
     * @param stopsNegative the same for a motion along each axis's negative way
     * @param matched       the velocity in the world of the vessel the Helm matches speed with, or null with none in range
     * @param dock          the way in to the Docking Clamp the Helm shows the approach to, or null with none in range; only a command
     *                      that docks is told
     * @param hold          the numbers a command that goes to a spot closes on it by: the server's ({@code Config}), handed in so
     *                      that this stays pure
     * @param faced         whether the command wanted a way of the nose on the tick before, as the Helm counts it: a command that
     *                      asks the nose to follow a speed ({@link FaceVelocity}) lets go of it later than it takes it up
     */
    record Situation(Vector3dc position, Vector3dc velocity, Quaterniondc orientation, Vector3dc stopsPositive, Vector3dc stopsNegative,
                     @Nullable Vector3dc matched, @Nullable Dock dock, PositionHold.Rules hold, boolean faced) {
        /** With the hold's numbers as the code has them, and no way of the nose wanted before. */
        Situation(Vector3dc position, Vector3dc velocity, Quaterniondc orientation, Vector3dc stopsPositive, Vector3dc stopsNegative,
                  @Nullable Vector3dc matched, @Nullable Dock dock, PositionHold.Rules hold) {
            this(position, velocity, orientation, stopsPositive, stopsNegative, matched, dock, hold, false);
        }

        /** The same, told whether the command wanted a way of the nose on the tick before. */
        Situation faced(boolean faced) {
            return new Situation(position, velocity, orientation, stopsPositive, stopsNegative, matched, dock, hold, faced);
        }

        /** With the hold's numbers as the code has them. */
        Situation(Vector3dc position, Vector3dc velocity, Quaterniondc orientation, Vector3dc stopsPositive, Vector3dc stopsNegative,
                  @Nullable Vector3dc matched, @Nullable Dock dock) {
            this(position, velocity, orientation, stopsPositive, stopsNegative, matched, dock, PositionHold.Rules.DEFAULT);
        }

        Situation(Vector3dc position, Vector3dc velocity, Quaterniondc orientation, Vector3dc stopsPositive, Vector3dc stopsNegative,
                  @Nullable Vector3dc matched) {
            this(position, velocity, orientation, stopsPositive, stopsNegative, matched, null);
        }

        /** A vessel of which only the velocity matters. */
        static Situation moving(Vector3dc velocity) {
            return new Situation(new Vector3d(), velocity, new Quaterniond(), new Vector3d(), new Vector3d(), null);
        }
    }

    /**
     * The way in to a Docking Clamp, as {@link DockingApproach} sees it; everything in the world's frame.
     *
     * @param toFace       from the face, toward the clamp, of the vessel's block nearest the clamp ({@link DockingApproach#hullBlock}) to the middle of the cell in front of the clamp's face, blocks
     * @param normal       the face's outward normal, a unit vector: from the clamp to that cell
     * @param faceVelocity the station's velocity at that cell, its spin counted, blocks a second
     * @param station      turns the station's frame into the world's
     * @param nose         the way the vessel's nose points, a unit vector
     * @param ready        whether to go in: the clamp would take the vessel if it touched now, with a margin ({@link DockingApproach#readyToSeat})
     * @param refused      whether the clamp turned the vessel away for good ({@link DockingApproach#turnedAway})
     * @param waited       for how many ticks the vessel has now waited off the clamp ({@link ApproachDock#waiting}), as the Helm counts
     *                     them: back to none whenever the clamp would take it
     */
    record Dock(Vector3dc toFace, Vector3dc normal, Vector3dc faceVelocity, Quaterniondc station, Vector3dc nose, boolean ready, boolean refused, int waited) {
        /** A way in the vessel has not waited on. */
        Dock(Vector3dc toFace, Vector3dc normal, Vector3dc faceVelocity, Quaterniondc station, Vector3dc nose, boolean ready, boolean refused) {
            this(toFace, normal, faceVelocity, station, nose, ready, refused, 0);
        }

        /** The same way in, waited on for {@code ticks}. */
        Dock waited(int ticks) {
            return new Dock(toFace, normal, faceVelocity, station, nose, ready, refused, ticks);
        }
    }

    /** The command's name, as the Lua function that gives it. */
    String name();

    /**
     * The way the nose should point this tick: a unit vector in the world, or null when the command has no wish now (the script's own
     * RCS lock then decides, as with no command).
     */
    @Nullable
    Vector3d facing(Situation vessel);

    /**
     * The way the vessel's up should point this tick, a unit vector in the world, or null when the command asks nothing of the roll
     * (the script's RCS lock then only stops it). Only read while {@link #facing} names a way.
     */
    @Nullable
    default Vector3d level(Situation vessel) {
        return null;
    }

    /**
     * The velocity the vessel should have this tick, in the world, or null when the command has no wish (the script's own dampener
     * then decides, as with no command). The Helm's dampener brings the vessel to it, whatever the script set its dampener to.
     */
    @Nullable
    default Vector3d velocity(Situation vessel) {
        return null;
    }

    /**
     * How the command has come to its own end this tick, a word for {@code HelmAutopilotEndedEvent}, or null while it stands. The Helm
     * then drops the command and tells of it. Most commands never end.
     */
    @Nullable
    default String ended(Situation vessel) {
        return null;
    }

    /**
     * Whether the velocity the command names is another vessel's and not of its own making. The Helm then takes the last of a slow
     * drift from it off exactly, as it does for a pilot who matches speed; a velocity a command works out is held by the thrusters
     * alone ({@link #atRest}).
     */
    default boolean keepsPace() {
        return false;
    }

    /** How near the way a command wants the nose the nose counts as there, degrees (n1116z-ap-face-reached). */
    double FACING_REACHED_DEGREES = 2.0;

    /**
     * Whether {@code nose} points where a command wants it ({@code wanted}, both in one frame): within {@link #FACING_REACHED_DEGREES}
     * of it. False for a way that is not a number or has no length.
     */
    static boolean onWay(Vector3dc nose, Vector3dc wanted) {
        double lengths = nose.length() * wanted.length();
        if (!Double.isFinite(lengths) || lengths == 0.0) {
            return false;
        }
        double cosine = nose.dot(wanted) / lengths;
        return cosine >= Math.cos(Math.toRadians(FACING_REACHED_DEGREES));
    }

    /**
     * The axes on which the Helm may take the last of a slow drift off for nothing, under a command that names a velocity:
     * {@code slow} (the drift on the axes slow enough, the ship's frame) on the axes where the command wants no speed, and nothing on
     * the others. Toward a speed that is not zero the thrusters must do the work: a wanted speed that changes a little each tick would
     * otherwise carry the ship with it, braking and speeding up with every thruster shut.
     */
    static Vector3d atRest(Vector3dc slow, Vector3dc wantedShipFrame) {
        return new Vector3d(wantedShipFrame.x() == 0.0 ? slow.x() : 0.0, wantedShipFrame.y() == 0.0 ? slow.y() : 0.0,
                wantedShipFrame.z() == 0.0 ? slow.z() : 0.0);
    }

    /**
     * {@code wanted}, a command's velocity, no faster than a Helm's speed cap lets a vessel go without the cap's own brake working
     * against the command: {@code ramp} under the cap, or half a cap smaller than two ramps. A cap of 0 or less is no cap.
     */
    static Vector3d underCap(Vector3d wanted, double cap, double ramp) {
        double most = cap > 2.0 * ramp ? cap - ramp : cap / 2.0;
        double speed = wanted.length();
        return cap > 0.0 && speed > most ? wanted.mul(most / speed) : wanted;
    }

    /**
     * Fly in to the Docking Clamp the Helm shows the approach to, until it takes the vessel: the nose to the nearest quarter turn of
     * the station, the up to the station's, the velocity the station's own at the clamp plus a closing speed that falls with the
     * distance ({@link PositionHold}). While the clamp would not take the vessel (not powered, its face blocked, the vessel not yet
     * lined up) it waits {@link #STAND_OFF} blocks out. It ends {@link #OUT_OF_RANGE} with no clamp in range, {@link #NOT_READY} after {@link #NOT_READY_TICKS} waiting, and {@link #REFUSED} when
     * the clamp turns the vessel away; the clamp taking it ends it too ({@link #DOCKED}), which the Helm tells, since the vessel
     * is then no more.
     */
    record ApproachDock() implements Autopilot {
        /** How far from the cell in front of the clamp the hull waits while the clamp would not take it, blocks. */
        static final double STAND_OFF = 3.0;
        /** How far past the middle of that cell the hull is sent: to the clamp's own face, so a block of the hull fills the cell. */
        static final double SEAT = 0.5;
        /** How long the vessel waits off a clamp that would not take it before the command ends {@link #NOT_READY}, ticks: 30 seconds. */
        static final int NOT_READY_TICKS = 600;
        /** How near its waiting spot the hull counts as waiting, blocks: a vessel still on its way there is not kept waiting yet. */
        static final double WAITING_WITHIN = 1.0;
        /**
         * How slowly the vessel may move against the clamp's face and count as stopped, blocks a second: a vessel that has stopped
         * short of its waiting spot is no longer on its way there, so its ticks count as waiting too (known issue, 2026-11-12: one
         * that hung more than {@link #WAITING_WITHIN} off the spot for good waited without end).
         */
        static final double STOPPED_BELOW = 0.1;

        /** A phase of the docking, as {@link #phase} names it: the clamp would take the vessel and the hull flies in to its face. */
        public static final String CLOSING = "closing";
        /** A phase: the clamp would not take the vessel and the hull is at the spot it waits at. */
        public static final String WAITING = "waiting";
        /** A phase: the clamp would not take the vessel yet, and the hull is still on its way to the spot it waits at. */
        public static final String APPROACHING = "approaching";

        /**
         * Which phase of the docking this tick is: {@link #CLOSING} while the clamp would take the vessel, else {@link #WAITING} at its
         * waiting spot ({@link #waiting}), else {@link #APPROACHING} on the way there (n1116z-ap-autopilot-phase).
         */
        public static String phase(Dock dock) {
            return dock.ready() ? CLOSING : waiting(dock) ? WAITING : APPROACHING;
        }

        /**
         * Whether the vessel waits this tick: the clamp would not take it, and the hull is at the spot it waits at,
         * {@link #STAND_OFF} blocks out. The Helm counts these ticks ({@link Dock#waited}).
         */
        static boolean waiting(Dock dock) {
            return !dock.ready() && new Vector3d(dock.normal()).mul(STAND_OFF).add(dock.toFace()).length() <= WAITING_WITHIN;
        }

        /**
         * The Helm's count of waiting ticks after this tick, from {@code waited} before it: back to 0 whenever the clamp would take the
         * vessel, even for a tick; one more for a tick it {@link #waiting waits}, or stands off its spot {@link #STOPPED_BELOW stopped}
         * against the clamp's face; kept as it was while it moves off its spot (on its way there, or nudged).
         *
         * @param speed how fast the vessel moves against the clamp's face this tick, blocks a second
         */
        static int counted(int waited, Dock dock, double speed) {
            return dock.ready() ? 0 : waiting(dock) || speed < STOPPED_BELOW ? waited + 1 : waited;
        }

        @Override
        public String name() {
            return "approachDock";
        }

        @Nullable
        @Override
        public Vector3d facing(Situation vessel) {
            Dock dock = vessel.dock();
            if (dock == null) {
                return null;
            }
            // The nose in the station's frame, laid level there and taken to the nearest of its four ways.
            Vector3d nose = new Quaterniond(dock.station()).conjugate().transform(new Vector3d(dock.nose()));
            Vector3d way = Math.abs(nose.x) > Math.abs(nose.z) ? new Vector3d(Math.signum(nose.x), 0, 0) : new Vector3d(0, 0, nose.z < 0 ? -1 : 1);
            return dock.station().transform(way);
        }

        @Nullable
        @Override
        public Vector3d level(Situation vessel) {
            return vessel.dock() == null ? null : vessel.dock().station().transform(new Vector3d(0, 1, 0));
        }

        @Nullable
        @Override
        public Vector3d velocity(Situation vessel) {
            Dock dock = vessel.dock();
            if (dock == null) {
                return null;
            }
            Vector3d spot = new Vector3d(dock.normal()).mul(dock.ready() ? -SEAT : STAND_OFF).add(dock.toFace());
            Quaterniond toShip = new Quaterniond(vessel.orientation()).conjugate();
            Vector3d closing = PositionHold.wanted(toShip.transform(spot), vessel.stopsPositive(), vessel.stopsNegative(), vessel.hold());
            return vessel.orientation().transform(closing).add(dock.faceVelocity());
        }

        @Nullable
        @Override
        public String ended(Situation vessel) {
            Dock dock = vessel.dock();
            return dock == null ? OUT_OF_RANGE : dock.refused() ? REFUSED : dock.waited() >= NOT_READY_TICKS ? NOT_READY : null;
        }
    }

    /** Hold the nose along a way in the world, given as a unit vector. */
    record FaceDirection(double x, double y, double z) implements Autopilot {
        /** @throws IllegalArgumentException for a part that is not a finite number: such a way would reach the steering as it is */
        public FaceDirection {
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
                throw new IllegalArgumentException("a direction needs three finite numbers");
            }
        }

        /**
         * The command for the way {@code (x, y, z)}, of any length a number can hold: only three zeros have no direction.
         *
         * @throws IllegalArgumentException for a part that is not a number or not finite (the message names the argument, as the Lua
         *                                  side's own do), or for three zeros
         */
        public static FaceDirection of(double x, double y, double z) {
            double[] parts = {x, y, z};
            double largest = 0.0;
            for (int i = 0; i < parts.length; i++) {
                if (!Double.isFinite(parts[i])) {
                    throw new IllegalArgumentException("bad argument #" + (i + 1) + " (number expected, got " + (Double.isNaN(parts[i]) ? "nan" : "inf") + ")");
                }
                largest = Math.max(largest, Math.abs(parts[i]));
            }
            if (largest == 0.0) {
                throw new IllegalArgumentException("a direction needs three numbers that are not all 0");
            }
            // By the largest part first, so that neither a huge way's squares overflow nor a tiny way's vanish.
            double sx = x / largest, sy = y / largest, sz = z / largest;
            double length = Math.sqrt(sx * sx + sy * sy + sz * sz);
            return new FaceDirection(sx / length, sy / length, sz / length);
        }

        @Override
        public String name() {
            return "faceDirection";
        }

        @Override
        public Vector3d facing(Situation vessel) {
            return new Vector3d(x, y, z);
        }
    }

    /**
     * Keep the nose along the way the vessel goes (prograde): against the vessel the Helm matches speed with, when it matches one (the
     * way the vessel goes past it, n1116z-ap-face-velocity-matched), else in the world. Too slow to be going anywhere, it has no wish:
     * a vessel that slows below {@link #SLOWEST} keeps its nose on the way until it is slower than {@link #KEEPS}, so a speed that
     * hovers about the one does not take the wish away and give it back every few ticks (n1116z-ap-face-hysteresis).
     */
    record FaceVelocity() implements Autopilot {
        /** Slower than this, in blocks a second, the vessel is going nowhere a nose could follow. */
        static final double SLOWEST = 0.1;
        /** Once the nose follows a way, slower than this the vessel is going nowhere it could keep following. */
        static final double KEEPS = 0.05;

        @Override
        public String name() {
            return "faceVelocity";
        }

        @Nullable
        @Override
        public Vector3d facing(Situation vessel) {
            Vector3d way = new Vector3d(vessel.velocity());
            if (vessel.matched() != null) {
                // Matched at its speed, the vessel goes nowhere: the way is the one it drifts past that vessel.
                way.sub(vessel.matched());
            }
            double speed = way.length();
            return Double.isFinite(speed) && speed >= (vessel.faced() ? KEEPS : SLOWEST) ? way.div(speed) : null;
        }
    }

    /**
     * Keep the Helm at a spot in the world: go there, no faster than the thrusters can stop from, and stay ({@link PositionHold}).
     * It never ends. It asks nothing of the heading: the script's RCS lock holds that, or another axis the script flies.
     */
    record HoldPosition(double x, double y, double z) implements Autopilot {
        /** @throws IllegalArgumentException for a part that is not a finite number, named as the Lua side's own errors name it */
        public HoldPosition {
            double[] parts = {x, y, z};
            for (int i = 0; i < parts.length; i++) {
                if (!Double.isFinite(parts[i])) {
                    throw new IllegalArgumentException("bad argument #" + (i + 1) + " (number expected, got " + (Double.isNaN(parts[i]) ? "nan" : "inf") + ")");
                }
            }
        }

        @Override
        public String name() {
            return "holdPosition";
        }

        @Nullable
        @Override
        public Vector3d facing(Situation vessel) {
            return null;
        }

        @Override
        public Vector3d velocity(Situation vessel) {
            Quaterniond toShip = new Quaterniond(vessel.orientation()).conjugate();
            Vector3d offset = toShip.transform(new Vector3d(x, y, z).sub(vessel.position()));
            Vector3d wanted = PositionHold.wanted(offset, vessel.stopsPositive(), vessel.stopsNegative(), vessel.hold());
            return vessel.orientation().transform(wanted);
        }
    }

    /**
     * Keep pace with {@code vessel}, the nearest other vessel in range when the script gave the command: the Helm's dampener holds the
     * vessel to that one's velocity, whatever the script set its own dampener to. The command owns its vessel (n1116z-ap-match-owns-target):
     * it is not the Helm's own match, which a pilot's Ctrl+Z and a script's {@code matchNearestVessel} make, and neither makes or ends the
     * other. It ends when that vessel is out of range or gone ({@link #OUT_OF_RANGE}).
     */
    record MatchVelocity(java.util.UUID vessel) implements Autopilot {
        @Override
        public String name() {
            return "matchVelocity";
        }

        @Nullable
        @Override
        public Vector3d facing(Situation vessel) {
            return null;
        }

        @Nullable
        @Override
        public Vector3d velocity(Situation vessel) {
            return vessel.matched() == null ? null : new Vector3d(vessel.matched());
        }

        @Nullable
        @Override
        public String ended(Situation vessel) {
            return vessel.matched() == null ? OUT_OF_RANGE : null;
        }

        @Override
        public boolean keepsPace() {
            return true;
        }
    }
}
