package com.voidreclaimer.flight;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.asteroid.AsteroidTugBlockEntity;
import com.voidreclaimer.asteroid.DriftingRocks;
import com.voidreclaimer.asteroid.Fracture;
import com.voidreclaimer.ship.Aboard;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The speed limit near vessels (the owner's answer of 2026-12-13, n1213a-q-interior-speed, from a play test: "flying around the ship, I
 * almost died just navigating"). Inside the bounds of the vessel or station a body flies relative to ({@link ShipFrame}), widened by
 * {@link #MARGIN}, its thrust takes it no faster than {@code flight.interiorSpeedLimit} from that vessel where the body is, and a body
 * arriving faster is braked down to it at the dampener's rate ({@link SpeedLimit#held}). A loose or drifting rock is no vessel here.
 * <p>Only the flight step is held ({@link ThrusterFlight#step}): pushes, jumps and the vessel's own motion go on unlimited until the next
 * step brakes them. Each player switches it with a key, kept in the client config ({@link #wanted}); the client holds back its own thrust,
 * and tells the server whether it wants the limit with its thruster input ({@link FlightInput#speedLimit}). Braking a body down to the limit
 * costs energy as the dampener's brake does (the owner's answer of 2026-12-13, n1213a-q-interior-speed-energy; {@link #braking}), charged
 * on the server once a tick where both brake; riding at or under the limit costs nothing beyond the thrust. No saved data.
 */
public final class InteriorSpeedLimit {
    private InteriorSpeedLimit() {}

    /** How far outside a vessel's world bounds, in blocks, the limit already holds: a hatch's frame or a deck's edge counts as inside. */
    public static final double MARGIN = 2.0;

    /** The HUD keeps the limit's word for this many ticks after it last held, so a body riding at the limit shows it steadily. */
    public static final int SHOWN_TICKS = 5;

    /**
     * Whether this player wants the limit: the client sets it to its config's key toggle ({@code ClientConfig.SPEED_LIMIT_NEAR_VESSELS});
     * elsewhere (the GameTest server's players) on, the default. Side: both.
     */
    public static volatile Predicate<Player> wanted = player -> true;

    /** The tick of each player's on which the limit last held it. Side: both, as {@link ThrusterFlight}'s maps. */
    private static final java.util.Map<Player, Integer> HELD = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** The limit from the config, in blocks a tick: 0 for none. */
    public static double limitPerTick() {
        return Config.INTERIOR_SPEED_LIMIT.get() / FlightStats.TICKS_PER_SECOND;
    }

    /** Whether {@code name} is a rock's: a drifting rock, a towed one or a broken-off piece, none of them a vessel or station. */
    public static boolean isRock(@Nullable String name) {
        return DriftingRocks.NAME.equals(name) || AsteroidTugBlockEntity.ROCK_NAME.equals(name) || Fracture.PIECE_NAME.equals(name);
    }

    /** The vessel whose bounds hold {@code player} for the limit, or null: its frame's vessel, if no rock and the body is within its bounds. */
    @Nullable
    public static SubLevel around(Player player) {
        SubLevel ship = ShipFrame.ship(player);
        if (ship == null || isRock(ship.getName())) {
            return null;
        }
        return SpeedLimit.inside(Aboard.distance(ship.boundingBox(), player.getBoundingBox().getCenter()), MARGIN) ? ship : null;
    }

    /**
     * The velocity {@code after} a flight step from {@code before}, held to the limit when it applies: the player wants it, the config sets
     * one, the body's systems are powered and it has thrust to brake with, and it is inside a vessel's bounds ({@link #around}).
     */
    public static Vec3 apply(Player player, Vec3 before, Vec3 after, FlightStats stats, boolean powered) {
        double limit = limitPerTick();
        if (limit <= 0.0 || !powered || stats.acceleration() <= 0.0 || !wanted.test(player) || around(player) == null) {
            return after;
        }
        Vec3 frame = ShipFrame.speed(player);
        if (SpeedLimit.holds(after, frame, limit)) {
            HELD.put(player, player.tickCount);
        }
        return SpeedLimit.held(before, after, frame, limit, stats.brakeDeceleration());
    }

    /** How much faster than the limit, in blocks a tick, the server must see a body go before it charges the limit's braking. */
    public static final double BRAKING_SLACK = 1.0E-3;

    /**
     * Whether the limit is braking {@code player} this tick, for the energy it costs ({@code ServerFlightHandler}, at the dampener's brake's
     * rate): its client wants the limit ({@code input}), the config sets one, the body has thrust to brake with, it is inside a vessel's
     * bounds ({@link #around}) and it goes faster from that vessel than the limit ({@code speed}, blocks a tick, as the server measured it).
     * Power is the caller's to check. Side: server.
     */
    public static boolean braking(Player player, FlightInput input, double speed, FlightStats stats) {
        double limit = limitPerTick();
        return input.speedLimit() && limit > 0.0 && stats.acceleration() > 0.0 && speed > limit + BRAKING_SLACK && around(player) != null;
    }

    /** Whether the limit held {@code player} within the last {@link #SHOWN_TICKS} ticks, for the HUD's word. */
    public static boolean holding(Player player) {
        Integer tick = HELD.get(player);
        return tick != null && player.tickCount - tick >= 0 && player.tickCount - tick <= SHOWN_TICKS;
    }

    /** The {@code debug flight} line: whether the limit applies by the server's frame, and why; the key's state lives on the client. */
    public static String line(Player player) {
        SubLevel ship = ShipFrame.ship(player);
        String name = ship == null ? null : String.valueOf(ship.getName());
        double distance = ship == null ? 0.0 : Aboard.distance(ship.boundingBox(), player.getBoundingBox().getCenter());
        return "Speed limit near vessels, by the server's frame: " + SpeedLimit.reason(Config.INTERIOR_SPEED_LIMIT.get(), name,
                ship != null && isRock(ship.getName()), distance, MARGIN) + " (each player's key for it is kept on their client)";
    }
}
