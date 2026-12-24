package com.voidreclaimer.flight;

import com.google.common.collect.MapMaker;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.tether.Tether;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Keeps the place on a ship of a body that rests in its frame (deck-rest-place, 2026-12-24). The frame's speed is read over the last second
 * ({@link com.voidreclaimer.body.ShipMotion#speedAt}), so while the ship starts or ends a turn it is a little behind, and a speed read late on
 * a turning ship always points a little outward: the slips never cancel. A passenger resting on a deck crept off the stern at about 0.2 blocks
 * a second while the pilot steered with small corrections. The body is moved back, gently and by at most {@link #MOST}, to the place on the
 * hull where it came to rest. A hard spin throws a body off faster than that, as before: boots, a seat or a Gravity Generator hold it there.
 *
 * <p>A body with its dampener on and no thrust key down takes its place once it has no speed of its own against a ship under way.
 * The move is a move and not a speed, like {@link ShipFrame#coastCarry}. Side: where the body flies, in play its client.
 */
public final class DeckRest {
    private DeckRest() {}

    /** The most a resting body is moved back in a tick, in blocks: half a block a second, half of what the server takes for holding still. */
    static final double MOST = 0.025;
    /** The share of the way back taken each tick. */
    static final double GAIN = 0.05;
    /** The share of a tick's reading taken into the smoothed one: a client's copy of a ship jumps by a tick's travel now and then. */
    static final double SMOOTH = 0.1;
    /** Further off its place than this, plus a tick of the ship's travel, the body was thrown or carried off: where it is now is its place. */
    static final double LET_GO = 2.0;
    /** Slower than this against the ship, in blocks a tick, a body is at rest on it, and takes its place. */
    static final double STILL = 1.0E-3;
    /** A ship slower than this where the body is, in blocks a tick, is not under way: nothing to hold against. */
    static final double UNDER_WAY = 0.005;

    /** The readings a place is the middle of, one a tick: a client's copy of a ship can be a tick behind on any one of them. */
    static final int READINGS = 20;
    /** A way back shorter than this, in blocks, is not walked: a second move each tick for nothing anyone sees. */
    static final double ENOUGH = 1.0E-3;

    /**
     * A resting body: the ship, its place in the ship's own coordinates (the middle of the {@code readings} so far, up to {@link #READINGS}),
     * how far off it is (the way back, smoothed; none till the place is taken), and the tick read.
     */
    record Rest(UUID ship, Vec3 place, Vec3 back, int readings, int tick) {}

    /** Who rests where. Side: both, keyed by identity, so a singleplayer host's client and server players keep their own. */
    private static final Map<Player, Rest> RESTS = new MapMaker().weakKeys().makeMap();

    /** The move that takes {@code player} back toward its place this tick; {@link Vec3#ZERO} for one that does not rest. */
    static Vec3 move(Player player) {
        Rest rest = RESTS.get(player);
        SubLevel ship = ShipFrame.ship(player);
        if (rest == null || ship == null || !rest.ship().equals(ship.getUniqueId()) || player.tickCount - rest.tick() > 1 || !mayRest(player)) {
            return Vec3.ZERO;
        }
        return toward(rest.back());
    }

    /** Reads where {@code player} is on its ship, once its flight step has moved it. */
    static void moved(Player player) {
        SubLevel ship = ShipFrame.ship(player);
        Vec3 frame = ShipFrame.speed(player);
        Rest rest = RESTS.get(player);
        boolean same = rest != null && ship != null && rest.ship().equals(ship.getUniqueId()) && player.tickCount - rest.tick() <= 1;
        // A place is taken at rest and kept through a tick or two of not quite: as a turn starts, the frame's speed can jump by more than the
        // dampener brakes in a tick, and a place taken anew each time would keep every creep.
        if (ship == null || !mayRest(player) || frame.length() <= UNDER_WAY || !same && !rests(player.getDeltaMovement(), frame)) {
            RESTS.remove(player);
            return;
        }
        Vec3 at = player.position();
        if (!same || rest.readings() < READINGS) {
            Vec3 here = ship.logicalPose().transformPositionInverse(at);
            int readings = same ? rest.readings() + 1 : 1;
            RESTS.put(player, new Rest(ship.getUniqueId(), same ? middle(rest.place(), here, readings) : here, Vec3.ZERO, readings, player.tickCount));
            return;
        }
        Vec3 back = smoothed(rest.back(), ship.logicalPose().transformPosition(rest.place()).subtract(at));
        if (back.length() > LET_GO + frame.length()) {
            RESTS.remove(player);
            return;
        }
        RESTS.put(player, new Rest(ship.getUniqueId(), rest.place(), back, READINGS, player.tickCount));
    }

    /** Forgets where {@code player} rested: the server moved it. */
    static void forget(Player player) {
        RESTS.remove(player);
    }

    private static boolean mayRest(Player player) {
        return !player.getData(ModAttachments.FLIGHT_INPUT).isThrusting() && player.getData(ModAttachments.FLIGHT_SETTINGS).dampener()
                && ShipFrame.coastLeft(player) == 0 && !Tether.isRecalling(player);
    }

    /** Whether a body going {@code speed} rests on a ship that goes {@code frame} where the body is, and is under way. Pure. */
    static boolean rests(Vec3 speed, Vec3 frame) {
        return frame.length() > UNDER_WAY && speed.distanceTo(frame) < STILL;
    }

    /** The middle of {@code readings} places, the last of them {@code now} and {@code before} the middle of the others. Pure. */
    static Vec3 middle(Vec3 before, Vec3 now, int readings) {
        return before.lerp(now, 1.0 / readings);
    }

    /** The way back after a reading of {@code now}. Pure. */
    static Vec3 smoothed(Vec3 before, Vec3 now) {
        return before.lerp(now, SMOOTH);
    }

    /** A tick's move along the way {@code back}. Pure. */
    static Vec3 toward(Vec3 back) {
        if (back.length() < ENOUGH) {
            return Vec3.ZERO;
        }
        Vec3 step = back.scale(GAIN);
        double length = step.length();
        return length <= MOST ? step : step.scale(MOST / length);
    }
}
