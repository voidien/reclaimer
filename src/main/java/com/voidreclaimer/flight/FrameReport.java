package com.voidreclaimer.flight;

import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.body.ShipMotion;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * {@code debug frame} and the frame-speed line of {@code debug flight} and the photo facts (n1130y-debug-frame, n1201d-debug-frame-speeds,
 * n1129f-debug-flight-frame-line): the speed of the ship a body flies relative to ({@link ShipFrame}), where the body is, three ways side by
 * side. The reading flight goes by ({@link ShipMotion#speedAt}), the plain average over its window, and on the server Sable's own point speed;
 * with the fit's share of the reading, the poses it read, and the pull at the ship's middle, by which a plain average lags a falling ship
 * (known issue L154). The one-step-move fix and the catch-up kick were reasoned out from code because nothing showed these together.
 * Read only: {@link ShipMotion#reading} adds no pose. {@link #frameLine} and {@link #lines} are plain functions of {@link Facts}.
 */
public final class FrameReport {
    private FrameReport() {}

    /**
     * One side's reading of a frame, speeds in blocks a second.
     *
     * @param ship    the frame's ship by name, or null for no frame
     * @param poses   the poses the reading went by; 0 for a ship this side holds no history of
     * @param span    ticks from the oldest of them to the newest
     * @param ago     game ticks since the newest pose
     * @param fit     the fit's speed, or null when the poses are too few for one
     * @param sable   Sable's own speed of that point, or null on a client, which has none
     * @param framed  the speed the frame flies by now ({@link ShipFrame#speed}): the reading, but while a pick settles or a carry coasts
     * @param fastest the longest single step between poses, as a speed
     * @param pull    a black hole's pull at the ship's middle, in blocks a second squared
     */
    public record Facts(@Nullable String ship, int poses, long span, long ago, Vec3 read, Vec3 average, @Nullable Vec3 fit, Vec3 share,
                        @Nullable Vec3 sable, Vec3 framed, double fastest, double pull) {}

    /**
     * The fit's share of the reading on the axis where the fit and the plain average differ most, which is the one a drift shows on: NaN
     * without a fit.
     */
    static double share(Facts f) {
        if (f.fit() == null) {
            return Double.NaN;
        }
        Vec3 gap = f.fit().subtract(f.average());
        double x = Math.abs(gap.x);
        double y = Math.abs(gap.y);
        double z = Math.abs(gap.z);
        return x >= y && x >= z ? f.share().x : y >= z ? f.share().y : f.share().z;
    }

    /**
     * How far behind a plain average reads a ship that falls by {@code pull} (b/s²) over a window of {@code span} ticks, in b/s: the plain
     * average is the speed half a window ago.
     */
    static double lag(double pull, long span) {
        return pull * span / 2.0 / FlightStats.TICKS_PER_SECOND;
    }

    /** The one line: the frame ship, its speed three ways, the fit's share and window, and the pull, its lag and whether it falls. */
    public static String frameLine(Facts f) {
        if (f.ship() == null) {
            return "Frame speeds: no ship's frame";
        }
        if (f.poses() < 2) {
            return "Frame speeds on " + f.ship() + ": " + (f.poses() == 0 ? "no poses of it held on this side" : "one pose held, no speed yet")
                    + "; the frame flies by " + two(f.framed().length()) + " b/s";
        }
        double share = share(f);
        String fit = Double.isNaN(share)
                ? "no fit (" + f.poses() + " poses over " + f.span() + " ticks; a fit needs " + ShipMotion.FIT_FROM_POSES + ")"
                : "the fit's share " + two(share) + " (" + f.poses() + " poses over " + f.span() + " ticks)";
        String pull = f.pull() > 0.0
                ? "pull at its middle " + two(f.pull()) + " b/s2, so it falls and a plain average lags it " + two(lag(f.pull(), f.span())) + " b/s"
                : "no pull at its middle, so it does not fall";
        return "Frame speeds on " + f.ship() + ": read " + two(f.read().length()) + " b/s, plain " + ShipMotion.WINDOW + "-tick average "
                + two(f.average().length()) + " b/s, Sable's own " + (f.sable() == null ? "server only" : two(f.sable().length()) + " b/s")
                + "; " + fit + "; " + pull;
    }

    /** The lines of {@code debug frame} after the frame's own readout: the speeds by axis, the pose history and what the frame flies by. */
    public static List<String> lines(Facts f) {
        List<String> lines = new ArrayList<>();
        lines.add(frameLine(f));
        if (f.ship() == null || f.poses() < 2) {
            return lines;
        }
        lines.add("By axis, b/s: read " + vec(f.read()) + ", plain average " + vec(f.average()) + ", fit " + (f.fit() == null ? "none" : vec(f.fit()))
                + ", Sable's own " + (f.sable() == null ? "server only" : vec(f.sable())) + "; the fit's share " + vec(f.share())
                + (f.sable() == null ? "" : "; read less Sable's " + two(f.read().subtract(f.sable()).length()) + " b/s"));
        lines.add("Pose history: " + f.poses() + " poses over " + f.span() + " ticks (window " + ShipMotion.WINDOW + ", a fit from "
                + ShipMotion.FIT_FROM_POSES + " poses), the newest " + f.ago() + (f.ago() == 1 ? " tick" : " ticks") + " ago; the longest step between poses "
                + two(f.fastest()) + " b/s (a one-step move is taken out of the history before it is read)");
        double off = f.framed().subtract(f.read()).length();
        lines.add("The frame flies by " + two(f.framed().length()) + " b/s" + (off < 0.005 ? ", the reading"
                : ", " + two(off) + " b/s off the reading: a pick with the key settling, or a carried frame coasting"));
        return lines;
    }

    private static String vec(Vec3 v) {
        return "(" + two(v.x) + ", " + two(v.y) + ", " + two(v.z) + ")";
    }

    private static String two(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    /** This side's facts for {@code player}'s frame, read from the game: Sable's speed only on the server. */
    public static Facts facts(Player player) {
        double per = FlightStats.TICKS_PER_SECOND;
        Vec3 framed = ShipFrame.speed(player).scale(per);
        SubLevel ship = ShipFrame.ship(player);
        if (ship == null) {
            return new Facts(null, 0, 0L, 0L, Vec3.ZERO, Vec3.ZERO, null, Vec3.ZERO, null, framed, 0.0, 0.0);
        }
        String name = String.valueOf(ship.getName());
        Vec3 at = player.position();
        ShipMotion.Reading reading = ShipMotion.reading(player.level(), ship, at);
        Vec3 middle = new Vec3(ship.logicalPose().position().x(), ship.logicalPose().position().y(), ship.logicalPose().position().z());
        double pull = com.voidreclaimer.blackhole.BlackHoleGravity.perTickAt(player.level(), middle).length() * per * per;
        Vec3 sable = player.level() instanceof ServerLevel server ? com.voidreclaimer.ship.motion.ShipHistory.pointVelocity(server, ship.getUniqueId(), at) : null;
        if (reading == null) {
            return new Facts(name, 0, 0L, 0L, Vec3.ZERO, Vec3.ZERO, null, Vec3.ZERO, sable, framed, 0.0, pull);
        }
        return new Facts(name, reading.poses(), reading.span(), Math.max(0L, player.level().getGameTime() - reading.newest()), reading.read().scale(per),
                reading.average().scale(per), reading.fit() == null ? null : reading.fit().scale(per), reading.share(), sable, framed,
                reading.fastest() * per, pull);
    }

    /** {@code debug frame [player]}: the server's frame, its readout, and the lines above; the client's copy is the photo facts'. */
    public static List<String> lines(ServerPlayer player) {
        List<String> lines = new ArrayList<>();
        lines.add("Frame of " + player.getScoreboardName() + ", as the server has it: " + ShipFrame.readout(player));
        lines.addAll(lines(facts(player)));
        lines.add("The client's copy, which the body flies by: the photo facts' lines `Client: flies in` and `Client: frame speeds` (quick.sh photo)");
        return lines;
    }
}
