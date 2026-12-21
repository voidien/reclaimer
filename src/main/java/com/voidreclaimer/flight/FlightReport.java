package com.voidreclaimer.flight;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * {@code debug flight}: why a body's thrust is what it is, in one call (the owner's answer of 2026-11-26 on n1126b-crawl-debug-line, from
 * replay finding 69: for six minutes W moved a Mech half a block a second with a top speed of 10.6, thrusters on and no HOVER word, while
 * Space pushed as usual; {@code body get} gave only the top speed). It says whether the body flies at all and if not why, the thrust keys
 * the client last asked for, the power and dampener, the net thrust after what holds the body up, and the top speed in force with what
 * sets it. {@link #describe} and {@link #top} are plain functions of numbers, so the wording and the choice of reason are tested here.
 */
public final class FlightReport {
    private FlightReport() {}

    /** The top speed in force, in blocks a second, and what sets it. */
    public record Top(double perSecond, String reason) {}

    /**
     * What a read of a body's flight holds, in blocks a tick and blocks a tick squared as the game has them.
     *
     * @param notFlying    why the body does not fly by thrusters now, or null when it does
     * @param droneCap     a flown drone's own top speed, or NaN for a body that is not a drone
     * @param cloudDensity the dust cloud's density at the body, 0 outside one
     */
    public record Facts(String name, @Nullable String notFlying, int forward, int side, int up, boolean boost, boolean engaged, boolean powered,
                        float energy, float capacity, boolean dampener, double bodyTop, double burn, double droneCap, double cloudDensity,
                        double cloudPenalty, double acceleration, double weight, double support, double pull, double speed) {}

    /**
     * The top speed in force and its reason: the body's own top speed, times an Afterburner's factor while one burns, held to a flown
     * drone's cap, and in a dust cloud times {@code 1 - penalty * density}. The lowest of them is what thrust cannot push past.
     */
    public static Top top(double bodyTop, double burn, double droneCap, double cloudDensity, double cloudPenalty) {
        double speed = bodyTop;
        String reason = "the body's own top speed";
        if (burn > 1.0) {
            speed = bodyTop * burn;
            reason = "the body's top speed with an Afterburner burning (x" + one(burn) + ")";
        }
        if (!Double.isNaN(droneCap) && droneCap < speed) {
            speed = droneCap;
            reason = "a flown drone's own top speed";
        }
        if (cloudDensity > 0.0) {
            double factor = Math.max(0.0, 1.0 - cloudPenalty * cloudDensity);
            if (factor < 1.0) {
                speed *= factor;
                reason = "a dust cloud (density " + two(cloudDensity) + " leaves " + Math.round(factor * 100.0) + "% of " + (burn > 1.0 || !Double.isNaN(droneCap) ? "the top speed" : "the body's top speed") + ")";
            }
        }
        return new Top(speed * FlightStats.TICKS_PER_SECOND, reason);
    }

    /** The lines of the report. */
    public static List<String> describe(Facts f) {
        double per = FlightStats.TICKS_PER_SECOND;
        List<String> lines = new ArrayList<>();
        lines.add(f.name() + ": " + (f.notFlying() == null ? "flies by thrusters" : "does not fly by thrusters: " + f.notFlying()));
        String asked = (f.forward() == 0 ? "" : (f.forward() > 0 ? " forward (W)" : " back (S)")) + (f.side() == 0 ? "" : (f.side() > 0 ? " right (D)" : " left (A)"))
                + (f.up() == 0 ? "" : (f.up() > 0 ? " up (Space)" : " down (Shift)"));
        lines.add("Thrust asked, as the server last heard it:" + (asked.isEmpty() ? " no key held" : asked) + (f.boost() ? ", boost held" : "") + (f.engaged() ? ", engaged" : ""));
        lines.add("Systems: " + (f.powered() ? "powered" : "NO POWER, so no thrust and no dampener") + " (energy " + Math.round(f.energy()) + " of " + Math.round(f.capacity())
                + "), dampener " + (f.dampener() ? "on" : "off"));
        double net = Math.max(0.0, f.acceleration() - f.support());
        lines.add("Thrust: " + two(f.acceleration() * per * per) + " b/s2 from the thrusters; the weight here is " + two(f.weight() * per * per) + " b/s2, of which they spend "
                + two(f.support() * per * per) + " b/s2 holding the body up, and a black hole's pull is " + two(f.pull() * per * per) + " b/s2: " + two(net * per * per) + " b/s2 left to push");
        Top top = top(f.bodyTop(), f.burn(), f.droneCap(), f.cloudDensity(), f.cloudPenalty());
        lines.add("Top speed in force: " + one(top.perSecond()) + " b/s, set by " + top.reason() + "; the body's own is " + one(f.bodyTop() * per) + " b/s");
        lines.add("Moving at " + one(f.speed() * per) + " b/s");
        return lines;
    }

    /**
     * How far {@code player} moves a tick, as the server sees it: its client's last move ({@link ServerPlayer#getKnownMovement}), as a
     * player's client moves it, or for a body the server moves itself (one held in a ship's frame, {@code space/hold}) the server's own speed.
     * A player's own speed on the server is not its client's: vanilla's server step of it ends each tick at one tick of gravity, -0.0784 b/t
     * on the ground, so a body standing still on ruined Earth read "Moving at 1.6 b/s" (playthrough 2026-12-20, item 97; mech-walk-sync).
     */
    static net.minecraft.world.phys.Vec3 moved(ServerPlayer player) {
        return seen(com.voidreclaimer.space.hold.Holds.isHeld(player), player.getKnownMovement(), player.getDeltaMovement());
    }

    /** The speed a report reads, blocks a tick: the server's {@code own} for a body it moves itself ({@code serverMoves}), else the client's last {@code move}. */
    static net.minecraft.world.phys.Vec3 seen(boolean serverMoves, net.minecraft.world.phys.Vec3 move, net.minecraft.world.phys.Vec3 own) {
        return serverMoves ? own : move;
    }

    private static String one(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String two(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    /** Why a body does not fly by thrusters now, in the order {@link ThrusterFlight#isActive} asks; null when it does. */
    @Nullable
    public static String inactiveReason(Player player) {
        if (ThrusterFlight.isActive(player)) {
            return null;
        }
        if (player.isSpectator()) {
            return "a spectator";
        }
        if (player.isPassenger()) {
            return "riding something";
        }
        if (player.isFallFlying()) {
            return "gliding on elytra";
        }
        if (com.voidreclaimer.space.hold.Holds.isHeld(player)) {
            return "held by a rock or a frame (it walks there; Space lets go)";
        }
        if (com.voidreclaimer.api.CarriedEntities.isCarried(player)) {
            return "carried by another mod";
        }
        if (ThrusterFlight.switchedOff(player)) {
            return "the thrusters are switched off (X)";
        }
        if (!com.voidreclaimer.space.ZeroGravity.isZeroG(player)) {
            if (!ThrusterFlight.canHover(player)) {
                return "gravity here and the body cannot hover in it";
            }
            if (ThrusterFlight.walks(player) && !player.getData(ModAttachments.FLIGHT_INPUT).engaged()) {
                return "it walks on gravity until its thrusters are engaged (hold Space)";
            }
        }
        return "creative mode without creative thrusters";
    }

    /** The report for one player, read from the game. */
    public static List<String> lines(ServerPlayer player) {
        FlightStats stats = Handling.of(player);
        FlightStats body = Bodies.stats(player).flight();
        FlightInput input = player.getData(ModAttachments.FLIGHT_INPUT);
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        boolean powered = Energy.canPowerSystems(player);
        boolean dampener = player.getData(ModAttachments.FLIGHT_SETTINGS).dampener();
        double weight = ThrusterFlight.weight(player);
        double support = FlightPhysics.weightSupport(stats, weight, dampener, powered);
        double burn = player.getData(ModAttachments.AFTERBURNER).speedFactor();
        double droneCap = BodyRules.droneBody(Bodies.data(player)) ? DroneSpeed.of(player) : Double.NaN;
        FlightPhysics.CloudDrag cloud = ThrusterFlight.cloudDrag(player);
        Facts facts = new Facts(player.getScoreboardName(), inactiveReason(player), input.forwardAxis(), input.strafeAxis(), input.verticalAxis(), input.boost(),
                input.engaged(), powered, energy.energy(), energy.capacity(), dampener, body.maxSpeed(), burn, droneCap, cloud.density(), cloud.speedPenalty(),
                stats.acceleration(), weight, support, com.voidreclaimer.blackhole.BlackHoleGravity.perTick(player).length(), moved(player).length());
        List<String> lines = describe(facts);
        // The ship the server flies the body relative to. The client works out its own and flies by that one: the photo facts print it.
        lines.add("Ship frame, as the server has it: " + ShipFrame.readout(player) + "; in that frame the body moves at "
                + one(moved(player).subtract(ShipFrame.speed(player)).length() * FlightStats.TICKS_PER_SECOND) + " b/s (the client's own frame: photo facts, `Client: flies in`)");
        // The frame's speed three ways, its window and the pull it falls by (n1201d-debug-frame-speeds, n1129f-debug-flight-frame-line).
        lines.add(FrameReport.frameLine(FrameReport.facts(player)));
        lines.add(InteriorSpeedLimit.line(player));
        lines.add(OutsidePush.line(player));
        lines.add(AddedSpeed.line(player));
        lines.add(Handling.rockLine(player));
        return lines;
    }
}
