package com.voidreclaimer.debug;

import com.voidreclaimer.flight.FlightAttitude;
import java.util.Locale;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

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
     * The camera's view with the orbit camera's offsets (Free Look's swing) on the body's {@code view} ({@code client/camera/OrbitCamera}):
     * an unrolled body's added to its yaw and pitch, pitch stopped at ±90; a rolled body's about its own axes as the screen shows them,
     * the yaw offset about its up and the pitch offset about its right ({@link FlightAttitude#turn}), so a sideways cursor swings the view
     * along the screen's sideways line whatever the roll (known issue L18), with the body's up rolled only by the pitch offset at the
     * screen's top ({@code client/camera/FlightCamera}).
     */
    public static FlightAttitude orbitView(FlightAttitude view, float yawOffset, float pitchOffset) {
        if (view.roll() == 0f) {
            return FlightAttitude.level(view.yaw() + yawOffset, Math.max(-90f, Math.min(90f, view.pitch() + pitchOffset)));
        }
        return view.turn(yawOffset, pitchOffset);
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

    /**
     * The drawn camera's jumps from one frame to the next, across the moments a frame takes the body and lets it go (camcheck-board-leave),
     * where no expected view is known: the camera may ease its roll there ({@code client/camera/CameraSettle}), at most {@code easeRate}
     * degrees a second, but should never turn faster than that in a frame, and its place off the body's feet should only turn with it or
     * swing round the feet no faster than that ease, not jump. Each frame: its forward, up and place, and the body's feet as drawn.
     */
    /**
     * What a case aboard saw while it waited for its body to be placed (held and standing with a look, or seated), so an ABORTED line
     * says what it waited for and what it saw instead, with no dig through the log (camera-harness).
     */
    public static final class SetupWatch {
        private int ticks;
        private int held;
        private int standing;
        private int looked;
        private int seated;
        private String last = "nothing";

        /** One tick of the wait: what held the body, and {@code seen}, the client's own words for where it was. */
        public void tick(boolean isHeld, boolean isStanding, boolean hasLook, boolean isSeated, String seen) {
            ticks++;
            held += isHeld ? 1 : 0;
            standing += isHeld && isStanding ? 1 : 0;
            looked += isHeld && hasLook ? 1 : 0;
            seated += isSeated ? 1 : 0;
            last = seen;
        }

        public int ticks() {
            return ticks;
        }

        /** The words an ABORTED line gets after its reason: {@code waitedFor} the state the case needed. */
        public String words(String waitedFor) {
            if (ticks == 0) {
                return "; waited for " + waitedFor + ", but no tick of the wait was watched";
            }
            return String.format(Locale.ROOT, "; waited %d ticks for %s: held %d of them (standing %d, with a look %d), seated %d;"
                    + " last seen: %s", ticks, waitedFor, held, standing, looked, seated, last);
        }
    }

    public static final class Jumps {
        private final double easeRate;
        private Vec3 lastForward;
        private Vec3 lastUp;
        private Vec3 lastOffset;
        private int frames;
        private double turnExcess;
        private double moveMax;
        private int turnAt = -1;
        private int moveAt = -1;

        public Jumps(double easeRate) {
            this.easeRate = easeRate;
        }

        /** Adds a frame drawn {@code seconds} after the last. */
        public void add(Vec3 forward, Vec3 up, Vec3 pos, Vec3 feet, double seconds) {
            add(forward, up, pos, feet, 0.0, seconds);
        }

        /**
         * Adds a frame drawn {@code seconds} after the last, the body's eyes {@code eyeHeight} from its feet: they may swing round the
         * feet that far out even when the camera stands nearer them (a big body's cockpit).
         */
        public void add(Vec3 forward, Vec3 up, Vec3 pos, Vec3 feet, double eyeHeight, double seconds) {
            Vec3 f = forward.normalize();
            Vec3 u = up.normalize();
            Vec3 offset = pos.subtract(feet);
            if (lastForward != null) {
                double turned = Math.max(degreesBetween(lastForward, f), degreesBetween(lastUp, u));
                double excess = turned - easeRate * Math.min(seconds, 0.1);
                if (excess > turnExcess) {
                    turnExcess = excess;
                    turnAt = frames;
                }
                // The last offset in the last camera's axes, laid on this camera's: what a camera turning about the body would give.
                Vec3 lastRight = lastForward.cross(lastUp);
                Vec3 right = f.cross(u);
                Vec3 carried = f.scale(lastOffset.dot(lastForward)).add(u.scale(lastOffset.dot(lastUp))).add(right.scale(lastOffset.dot(lastRight)));
                // Past what the eyes may swing round the feet at the ease's rate in the frame: a held body let go eases them from the frame's
                // up to the world's (client/camera/EyeSettle), a leviathan's two dozen blocks over a second, which is not a jump.
                double eased = Math.max(lastOffset.length(), eyeHeight) * Math.toRadians(easeRate * Math.min(seconds, 0.1));
                double moved = Math.max(0.0, offset.subtract(carried).length() - eased);
                if (moved > moveMax) {
                    moveMax = moved;
                    moveAt = frames;
                }
            }
            frames++;
            lastForward = f;
            lastUp = u;
            lastOffset = offset;
        }

        public int frames() {
            return frames;
        }

        /** The most a frame turned past the ease's rate, degrees (never below 0 once two frames are in). */
        public double turnExcess() {
            return turnExcess;
        }

        /** The most the camera's place off the feet moved in a frame beyond the turn and the ease's swing, blocks. */
        public double moveMax() {
            return moveMax;
        }

        public boolean pass() {
            return frames > 1 && turnExcess <= JITTER_DEGREES && moveMax <= JITTER_BLOCKS;
        }

        public String words() {
            return String.format(Locale.ROOT, ", frame to frame (%d frames): a frame's turn past the ease %.3f° (limit %.1f, frame %d),"
                    + " a jump off the feet past the ease %.3f b (limit %.2f, frame %d)", frames, Math.max(0.0, turnExcess), JITTER_DEGREES, turnAt, moveMax,
                    JITTER_BLOCKS, moveAt);
        }
    }

    /** The least share of the vessel's roll the drawn camera may show, and the most, for a PASS: a halved tilt reads 0.5. */
    public static final double RATIO_MIN = 0.95;
    public static final double RATIO_MAX = 1.05;
    /** The most frames the drawn camera's roll may trail the vessel's, for a PASS. */
    public static final int LAG_MAX = 1;
    /** Frames looked back for the lag. */
    static final int LAG_SEARCH = 30;
    /** Less roll of the vessel than this over the case, degrees, gives no ratio or lag. */
    static final double ROLL_RANGE_MIN = 5.0;

    /**
     * The vessel's roll and the drawn camera's, frame by frame, at a Helm (the owner's "a lag behind the camera, or the tilt halved"):
     * each unwrapped, so a roll past ±180 keeps counting; the share of the vessel's roll the camera shows (the slope of one against the
     * other, from the first frame) and how many frames the camera trails it (the shift that fits them best).
     */
    public static final class RollTrack {
        private final java.util.List<double[]> rows = new java.util.ArrayList<>();
        private double lastVessel = Double.NaN;
        private double lastDrawn = Double.NaN;
        private double vessel;
        private double drawn;

        public void add(double vesselRoll, double drawnRoll) {
            vessel = Double.isNaN(lastVessel) ? vesselRoll : vessel + wrap(vesselRoll - lastVessel);
            drawn = Double.isNaN(lastDrawn) ? drawnRoll : drawn + wrap(drawnRoll - lastDrawn);
            lastVessel = vesselRoll;
            lastDrawn = drawnRoll;
            rows.add(new double[] {vessel, drawn});
        }

        /** Whether the vessel rolled enough over the case for a ratio and a lag. */
        public boolean rolled() {
            double low = Double.MAX_VALUE;
            double high = -Double.MAX_VALUE;
            for (double[] r : rows) {
                low = Math.min(low, r[0]);
                high = Math.max(high, r[0]);
            }
            return !rows.isEmpty() && high - low >= ROLL_RANGE_MIN;
        }

        /** The share of the vessel's roll the camera showed, at the best lag; NaN when it hardly rolled. */
        public double ratio() {
            return rolled() ? slope(lag()) : Double.NaN;
        }

        /** The frames the camera trails the vessel, 0 to {@link #LAG_SEARCH}: the shift with the least misfit once scaled. */
        public int lag() {
            int best = 0;
            double bestMiss = Double.MAX_VALUE;
            for (int k = 0; k <= Math.min(LAG_SEARCH, rows.size() / 2); k++) {
                double a = slope(k);
                double miss = 0.0;
                int n = 0;
                for (int i = k; i < rows.size(); i++) {
                    double d = rows.get(i)[1] - rows.get(0)[1] - a * (rows.get(i - k)[0] - rows.get(0)[0]);
                    miss += d * d;
                    n++;
                }
                miss /= Math.max(1, n);
                if (miss < bestMiss - 1.0e-9) {
                    bestMiss = miss;
                    best = k;
                }
            }
            return best;
        }

        private double slope(int k) {
            double vv = 0.0;
            double vd = 0.0;
            for (int i = k; i < rows.size(); i++) {
                double v = rows.get(i - k)[0] - rows.get(0)[0];
                double d = rows.get(i)[1] - rows.get(0)[1];
                vv += v * v;
                vd += v * d;
            }
            return vv < 1.0e-9 ? Double.NaN : vd / vv;
        }

        /** Whether the camera showed the vessel's whole roll, on time; true when the vessel hardly rolled. */
        public boolean pass() {
            if (!rolled()) {
                return true;
            }
            double r = ratio();
            return r >= RATIO_MIN && r <= RATIO_MAX && lag() <= LAG_MAX;
        }

        /** The words added to the case's line. */
        public String words() {
            if (!rolled()) {
                return ", vessel roll under " + (int) ROLL_RANGE_MIN + "°: no ratio or lag";
            }
            return String.format(Locale.ROOT, ", roll shown %.3f of the vessel's (limits %.2f-%.2f), trailing %d frames (limit %d)", ratio(),
                    RATIO_MIN, RATIO_MAX, lag(), LAG_MAX);
        }
    }

    private static double wrap(double degrees) {
        double d = degrees % 360.0;
        if (d >= 180.0) {
            d -= 360.0;
        } else if (d < -180.0) {
            d += 360.0;
        }
        return d;
    }

    /** How far behind {@code eye} a camera at {@code at} stands along the view {@code forward}: its distance, whatever is off the line. */
    public static double drawnDistance(Vec3 eye, Vec3 forward, Vec3 at) {
        return eye.subtract(at).dot(forward.normalize());
    }

    /** A direction turned by an orientation: a frame's own (ship coordinates) direction as the world sees it. */
    public static Vec3 turned(Quaterniondc orientation, Vec3 local) {
        Vector3d v = orientation.transform(new Vector3d(local.x, local.y, local.z));
        return new Vec3(v.x, v.y, v.z);
    }

    /** {@link #turned} the other way: a world direction in a frame's own coordinates. */
    public static Vec3 unturned(Quaterniondc orientation, Vec3 world) {
        Vector3d v = orientation.transformInverse(new Vector3d(world.x, world.y, world.z));
        return new Vec3(v.x, v.y, v.z);
    }

    /** {@code up} laid square to {@code forward} and made a unit vector, so it can be a view's top; null when it lies along the forward. */
    public static Vec3 squareUp(Vec3 up, Vec3 forward) {
        Vec3 f = forward.normalize();
        Vec3 u = up.subtract(f.scale(up.dot(f)));
        return u.lengthSqr() < 1.0e-6 ? null : u.normalize();
    }

    /** The angle, degrees, of the turn from one orientation to another: 0 when they are the same, 180 at most. */
    public static double turnDegrees(Quaterniondc a, Quaterniondc b) {
        double dot = Math.abs(a.x() * b.x() + a.y() * b.y() + a.z() * b.z() + a.w() * b.w())
                / Math.sqrt(a.lengthSquared() * b.lengthSquared());
        return Math.toDegrees(2.0 * Math.acos(Math.min(1.0, dot)));
    }

    /** The most a frame-riding case's frame turned from where it started, degrees, under which its line says the frame hardly turned. */
    public static final double FRAME_TURN_MIN = 5.0;
    /** The largest gap, degrees, between the hull as Sable draws it and {@code renderPose}, for a PASS. */
    public static final double HULL_DEGREES = 0.1;
    /** The largest gap, blocks, between a point of the hull as Sable draws it and as {@code renderPose} places it, for a PASS. */
    public static final double HULL_BLOCKS = 0.01;

    /**
     * The hull as Sable draws it (its render data's transformation, read after the solid blocks are drawn) against {@code renderPose}
     * as the camera check read it that frame: the largest turn and distance between the two, and how many frames were read.
     */
    public static final class HullGap {
        private int frames;
        private double degrees;
        private double blocks;

        public void add(double degreesOff, double blocksOff) {
            frames++;
            degrees = Math.max(degrees, degreesOff);
            blocks = Math.max(blocks, blocksOff);
        }

        public int frames() {
            return frames;
        }

        public boolean pass() {
            return frames == 0 || degrees <= HULL_DEGREES && blocks <= HULL_BLOCKS;
        }

        /** The words added to the case's line. */
        public String words() {
            if (frames == 0) {
                return ", hull as drawn not read (no render data)";
            }
            return String.format(Locale.ROOT, ", hull vs renderPose max %.3f° %.4f b over %d frames (limits %.1f/%.2f)", degrees, blocks,
                    frames, HULL_DEGREES, HULL_BLOCKS);
        }
    }

    /** The words a frame-riding case's line gets for how far its frame turned: a frame that hardly turned tested little. */
    public static String frameWords(double turned) {
        return String.format(Locale.ROOT, ", frame turned up to %.1f°%s", turned,
                turned < FRAME_TURN_MIN ? " (hardly: the spin never took?)" : "");
    }

    private static final java.util.regex.Pattern ROW = java.util.regex.Pattern.compile(
            "^(\\S+): (PASS|WARN|ABORTED|SKIP)(?:.*?angle max ([0-9.]+)°)?(?:.*?jitter ([0-9.]+)°)?(?:.*?roll shown ([0-9.]+))?(?:.*?trailing (\\d+) frames)?");

    /** A case's line ({@link Tally#summary}, with a Helm's roll words) as one row of the end table: name, verdict and the numbers. */
    public static String tableRow(String line) {
        java.util.regex.Matcher m = ROW.matcher(line);
        if (!m.find()) {
            return line;
        }
        return String.format(Locale.ROOT, "%-24s %-7s %8s %8s %6s %4s", m.group(1), m.group(2), m.group(3) == null ? "-" : m.group(3) + "°",
                m.group(4) == null ? "-" : m.group(4) + "°", m.group(5) == null ? "-" : m.group(5), m.group(6) == null ? "-" : m.group(6));
    }

    /** The CSV's first line. */
    public static final String CSV_HEADER = "frame,time_s,phase,exp_yaw,exp_pitch,exp_roll,exp_x,exp_y,exp_z,"
            + "act_yaw,act_pitch,act_roll,act_x,act_y,act_z,body_x,body_y,body_z,speed_bps,angle_err,pos_err,view_yaw,view_pitch,flight_roll,"
            + "vessel_roll";

    /**
     * One frame's CSV line, the columns of {@link #CSV_HEADER}; the last three are the game's own values that frame: the player's view
     * yaw and pitch and the flight roll, as the camera handlers read them, then the vessel's roll about the view at a Helm (NaN
     * elsewhere), so a WARN can be told from a fault in the sums.
     */
    public static String csvRow(int frame, double seconds, int phase, Frame f, Vec3 body, double speed, float viewYaw, float viewPitch,
            float flightRoll, double vesselRoll) {
        FlightAttitude e = angles(f.expectedForward, f.expectedUp);
        FlightAttitude a = angles(f.forward, f.up);
        return String.format(Locale.ROOT, "%d,%.4f,%d,%.3f,%.3f,%.3f,%.4f,%.4f,%.4f,%.3f,%.3f,%.3f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.5f,%.3f,%.3f,%.3f,%.3f",
                frame, seconds, phase, e.yaw(), e.pitch(), e.roll(), f.expectedPos.x, f.expectedPos.y, f.expectedPos.z,
                a.yaw(), a.pitch(), a.roll(), f.pos.x, f.pos.y, f.pos.z, body.x, body.y, body.z, speed, f.angleError(), f.positionError(), viewYaw, viewPitch, flightRoll, vesselRoll);
    }
}
