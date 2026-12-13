package com.voidreclaimer.debug;

import com.voidreclaimer.flight.FlightAttitude;
import java.util.Locale;
import net.minecraft.world.phys.Vec3;

/**
 * The sums behind {@code /vrclient camcheck} ({@code client/debug/CamCheck}): the view a scripted cursor and roll keys should give, the
 * errors of the drawn camera against it, frame by frame, and the verdict. Pure, so it is unit tested; the client side only feeds it
 * what it drove and what the camera drew.
 */
public final class CamCheckMath {
    /** The largest angle, degrees, between the drawn camera's forward or up and the expected ones, any frame, for a PASS. */
    public static final double ANGLE_MAX = 1.0;
    /** The mean of that angle over the case, degrees, for a PASS. */
    public static final double ANGLE_MEAN = 0.3;
    /** The largest distance, blocks, between the drawn camera and where it should stand, for a PASS. */
    public static final double POSITION_MAX = 0.05;
    /** The largest one-frame turn beyond the one expected, degrees, for a PASS. */
    public static final double JITTER_DEGREES = 1.0;
    /** The largest one-frame move beyond the one expected, blocks, for a PASS. */
    public static final double JITTER_BLOCKS = 0.05;
    /** The most speed, blocks a second, the walk keys may give a body that should not be pushed by them, for a PASS. */
    public static final double PUSH_MAX = 0.1;
    /** Vanilla's {@code Entity.turn} scales the mouse's movement by this into degrees. */
    static final double TURN_DEGREES = 0.15;

    private CamCheckMath() {}

    /** Degrees a pixel of cursor movement turns the view at {@code sensitivity} (0 to 1, vanilla's option), cinematic camera off. */
    public static double degreesPerPixel(double sensitivity) {
        double d = sensitivity * 0.6 + 0.2;
        return d * d * d * 8.0 * TURN_DEGREES;
    }

    /** The angle between two directions, degrees, 0 to 180. */
    public static double degreesBetween(Vec3 a, Vec3 b) {
        double la = a.length();
        double lb = b.length();
        if (la < 1.0e-9 || lb < 1.0e-9) {
            return 0.0;
        }
        return Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, a.dot(b) / (la * lb)))));
    }

    /** Yaw, pitch and roll (vanilla's, roll positive to the right) of a view looking along {@code forward} with {@code up} its top. */
    public static FlightAttitude angles(Vec3 forward, Vec3 up) {
        Vec3 f = forward.normalize();
        Vec3 u = up.normalize();
        return FlightAttitude.of(new FlightAttitude.Basis(f, u, f.cross(u)), 0f);
    }

    /**
     * The camera's view with the orbit camera's offsets on the body's {@code view} ({@code client/camera/OrbitCamera}, pitch stopped at
     * ±90): a rolled body's camera rolls so the body's own up is the top of the screen ({@code client/camera/FlightCamera}), an unrolled
     * one's not at all.
     */
    public static FlightAttitude orbitView(FlightAttitude view, float yawOffset, float pitchOffset) {
        float yaw = view.yaw() + yawOffset;
        float pitch = Math.max(-90f, Math.min(90f, view.pitch() + pitchOffset));
        if (view.roll() == 0f) {
            return FlightAttitude.level(yaw, pitch);
        }
        return new FlightAttitude(yaw, pitch, FlightAttitude.rollToward(yaw, pitch, view.basis().up(), 0f));
    }

    /** Where a third-person camera should stand: {@code distance} back from {@code eye} along {@code forward}. */
    public static Vec3 behind(Vec3 eye, Vec3 forward, double distance) {
        return eye.subtract(forward.normalize().scale(distance));
    }

    /**
     * The view the script should give: the turn at the tick's end, and how much the roll keys rolled it in the tick, which the camera
     * draws spread over the tick ({@code ClientFlightRoll.roll}); a cursor turn shows at once.
     */
    public static final class Expected {
        private FlightAttitude attitude;
        private double rollLag;

        public Expected(FlightAttitude start) {
            this.attitude = start;
        }

        /**
         * The cursor turned the view by {@code yaw} and {@code pitch} degrees: about the body's own axes ({@code aboutBody}, a flyer's or
         * an adrift rolled body's, {@link FlightAttitude#mouseTurn}), else vanilla's level turn with pitch stopped at ±90.
         */
        public void turn(double yaw, double pitch, boolean aboutBody, boolean free) {
            attitude = aboutBody ? attitude.mouseTurn(free, yaw, pitch) : attitude.turnLevel(yaw, pitch);
        }

        /** A tick ended in which the roll keys rolled the view {@code degrees} (0 for none). */
        public void tick(double degrees) {
            rollLag = degrees;
            if (degrees != 0.0) {
                attitude = attitude.roll(degrees);
            }
        }

        /** The view as drawn {@code partial} of the way through the tick. */
        public FlightAttitude drawn(float partial) {
            return rollLag == 0.0 ? attitude : attitude.roll(-rollLag * (1.0 - partial));
        }

        /** The view at the tick's end. */
        public FlightAttitude attitude() {
            return attitude;
        }
    }

    /** One drawn frame: the expected camera forward, up and position, and the drawn ones. */
    public record Frame(Vec3 expectedForward, Vec3 expectedUp, Vec3 expectedPos, Vec3 forward, Vec3 up, Vec3 pos) {
        /** How far the drawn camera is turned off the expected one, degrees: the larger of its forward's and its up's angles. */
        public double angleError() {
            return Math.max(degreesBetween(expectedForward, forward), degreesBetween(expectedUp, up));
        }

        public double positionError() {
            return expectedPos.distanceTo(pos);
        }
    }

    /** A case's frames added up: errors, the largest jumps and the speed the walk keys gave, and its verdict against the limits above. */
    public static final class Tally {
        private int frames;
        private double angleMax;
        private double angleSum;
        private double positionMax;
        private double jitterDegrees;
        private double jitterBlocks;
        private double push = -1.0;
        private Frame last;

        /** Adds a frame; {@code jumpOk} for the first frame after a change that moves the camera at once (a perspective switch). */
        public void add(Frame frame, boolean jumpOk) {
            frames++;
            double angle = frame.angleError();
            angleMax = Math.max(angleMax, angle);
            angleSum += angle;
            positionMax = Math.max(positionMax, frame.positionError());
            if (last != null && !jumpOk) {
                double turned = Math.max(
                        Math.abs(degreesBetween(last.forward, frame.forward) - degreesBetween(last.expectedForward, frame.expectedForward)),
                        Math.abs(degreesBetween(last.up, frame.up) - degreesBetween(last.expectedUp, frame.expectedUp)));
                jitterDegrees = Math.max(jitterDegrees, turned);
                Vec3 moved = frame.pos.subtract(last.pos);
                Vec3 expectedMoved = frame.expectedPos.subtract(last.expectedPos);
                jitterBlocks = Math.max(jitterBlocks, moved.subtract(expectedMoved).length());
            }
            last = frame;
        }

        /** The speed, blocks a second, the walk keys gave a body they should not push; the largest noted is kept. */
        public void notePush(double blocksPerSecond) {
            push = Math.max(push, blocksPerSecond);
        }

        public int frames() {
            return frames;
        }

        public double angleMax() {
            return angleMax;
        }

        public double angleMean() {
            return frames == 0 ? 0.0 : angleSum / frames;
        }

        public double positionMax() {
            return positionMax;
        }

        public double jitterDegrees() {
            return jitterDegrees;
        }

        public double jitterBlocks() {
            return jitterBlocks;
        }

        /** Whether every number is within its limit; a case that drew no frames never passes. */
        public boolean pass() {
            return frames > 0 && angleMax <= ANGLE_MAX && angleMean() <= ANGLE_MEAN && positionMax <= POSITION_MAX
                    && jitterDegrees <= JITTER_DEGREES && jitterBlocks <= JITTER_BLOCKS && push <= PUSH_MAX;
        }

        /** The case's line in chat and the log. */
        public String summary(String name) {
            String pushed = push < 0.0 ? "" : String.format(Locale.ROOT, ", walk-key push %.3f b/s (limit %.2f)", push, PUSH_MAX);
            return String.format(Locale.ROOT,
                    "%s: %s, %d frames, angle max %.3f° mean %.3f° (limits %.1f/%.1f), position max %.3f b (limit %.2f),"
                            + " jitter %.3f° %.3f b (limits %.1f/%.2f)%s",
                    name, pass() ? "PASS" : "WARN", frames, angleMax, angleMean(), ANGLE_MAX, ANGLE_MEAN, positionMax, POSITION_MAX,
                    jitterDegrees, jitterBlocks, JITTER_DEGREES, JITTER_BLOCKS, pushed);
        }
    }

    /** The CSV's first line. */
    public static final String CSV_HEADER = "frame,time_s,phase,exp_yaw,exp_pitch,exp_roll,exp_x,exp_y,exp_z,"
            + "act_yaw,act_pitch,act_roll,act_x,act_y,act_z,body_x,body_y,body_z,speed_bps,angle_err,pos_err,view_yaw,view_pitch,flight_roll";

    /**
     * One frame's CSV line, the columns of {@link #CSV_HEADER}; the last three are the game's own values that frame: the player's view
     * yaw and pitch and the flight roll, as the camera handlers read them, so a WARN can be told from a fault in the sums.
     */
    public static String csvRow(int frame, double seconds, int phase, Frame f, Vec3 body, double speed, float viewYaw, float viewPitch,
            float flightRoll) {
        FlightAttitude e = angles(f.expectedForward, f.expectedUp);
        FlightAttitude a = angles(f.forward, f.up);
        return String.format(Locale.ROOT, "%d,%.4f,%d,%.3f,%.3f,%.3f,%.4f,%.4f,%.4f,%.3f,%.3f,%.3f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.5f,%.3f,%.3f,%.3f",
                frame, seconds, phase, e.yaw(), e.pitch(), e.roll(), f.expectedPos.x, f.expectedPos.y, f.expectedPos.z,
                a.yaw(), a.pitch(), a.roll(), f.pos.x, f.pos.y, f.pos.z, body.x, body.y, body.z, speed, f.angleError(), f.positionError(), viewYaw, viewPitch, flightRoll);
    }
}
