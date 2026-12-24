package com.voidreclaimer.space.hold;

import com.google.common.collect.MapMaker;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.space.ZeroGravity;
import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Off a deck (the owner's ask of 2026-11-19, Space Engineers' way): a player whose thrusters are switched off and who is let go by a frame
 * in zero-G (walked off its edge, jumped, or its boots let go) keeps going at the speed it left with, where vanilla's air drag used to
 * stop it a few blocks out. Its own speed over the frame's is kept up to {@link #MOST_OWN}, a sprint's walk ("walking speed only"); the
 * frame's own motion is kept whole, so it drifts on beside a moving ship. No drag and no push of its own: with no thrust and nothing
 * underfoot it can't change course. The drift ends at the first thing it meets, a frame taking it, its thrusters coming on, or a field.
 *
 * <p>Players only: a mob let go is moved by vanilla as before. The local player's drift is its client's ({@code LivingEntityTravelMixin});
 * the server's copy only marks it, as for thruster flight.
 */
public final class Drift {
    /** The most of its own speed, over the frame's at its feet, a body takes off a deck: a sprint's walk, in blocks a tick. */
    public static final double MOST_OWN = 0.3;

    /**
     * The bodies drifting, on both sides. Keyed by the entity object itself, never by its {@code equals}: an entity's {@code equals}
     * compares its id, and a singleplayer host's own client player has its server player's id, so a set keyed so let the server's
     * {@link #stop} clear the mark the host's client reads (as {@code BroughtIn}'s record once did). Weak keys, so a body gone is
     * forgotten; Guava's map is safe across the two sides' threads.
     */
    private static final Set<Entity> DRIFTING = Collections.newSetFromMap(new MapMaker().weakKeys().makeMap());

    private Drift() {}

    /**
     * {@code entity} has just been let go by {@code frame} with its speed in the world set: a player that can drift starts to, keeping the
     * frame's speed at its feet and up to {@link #MOST_OWN} of its own on top. Anything else is not drifting. {@code deck} is the speed,
     * in blocks a tick, of the deck a body held in the world's frame rode or kept on leaving it, counted as the frame's (the reviewer's
     * finding: else a body let go off a moving deck had the deck's speed cut to a walk); null for a ship's frame, whose own is measured.
     */
    static void start(Entity entity, UUID frame, @javax.annotation.Nullable Vec3 deck) {
        if (!(entity instanceof Player player) || !keeps(player)) {
            DRIFTING.remove(entity);
            return;
        }
        var ship = Holds.isWorld(frame) ? null : Holds.ship(entity.level(), frame);
        Vec3 frameSpeed = deck != null ? deck : ship == null ? Vec3.ZERO : com.voidreclaimer.body.ShipMotion.speedAt(entity.level(), ship, entity.position());
        entity.setDeltaMovement(frameSpeed.add(capped(entity.getDeltaMovement().subtract(frameSpeed))));
        DRIFTING.add(entity);
    }

    /** {@code player} has just got up from a seat aboard a ship going {@code ship}: one that can drift starts to at that speed. False for any other. */
    public static boolean leaveSeat(Player player, Vec3 ship) {
        if (!keeps(player)) {
            return false;
        }
        player.setDeltaMovement(ship);
        DRIFTING.add(player);
        return true;
    }

    /** {@code own} shortened to {@link #MOST_OWN} if it is longer, its way kept. */
    public static Vec3 capped(Vec3 own) {
        double length = own.length();
        return length > MOST_OWN ? own.scale(MOST_OWN / length) : own;
    }

    public static boolean isDrifting(Entity entity) {
        return DRIFTING.contains(entity);
    }

    /** Ends {@code entity}'s drift, if it has one. */
    public static void stop(Entity entity) {
        DRIFTING.remove(entity);
    }

    /**
     * What vanilla's travel may push {@code player} by, given the walk keys' {@code input} (the owner's question of 2026-12-13: "without
     * thrusters you can move around laterally in space; how can the body move without thrusters?"): nothing for a body adrift
     * ({@link ThrusterFlight#adrift}) with nothing underfoot to push off, else the input as it is. Vanilla's air control was moving it.
     */
    public static net.minecraft.world.phys.Vec3 ownPush(Player player, net.minecraft.world.phys.Vec3 input) {
        return ThrusterFlight.adrift(player) && !player.onGround() ? net.minecraft.world.phys.Vec3.ZERO : input;
    }

    /** Whether {@code player} may drift where it is: thrusters switched off, not held, and in zero-G with no field's pull on it. */
    static boolean keeps(Player player) {
        return ThrusterFlight.switchedOff(player) && !Holds.isHeld(player) && !player.isSpectator() && !player.isPassenger()
                && ZeroGravity.isZeroG(player) && ZeroGravity.pullOn(player).lengthSqr() == 0.0;
    }

    /**
     * One tick of {@code player}'s drift, in place of vanilla's travel: it moves by its speed, meeting blocks and ships as any move does,
     * and keeps that speed. False, doing nothing, when it isn't drifting or its drift ends before it moves; one that meets something
     * stops drifting there, and what the move left of its speed goes to vanilla's drag from the next tick.
     */
    public static boolean travel(Player player) {
        if (!DRIFTING.contains(player)) {
            return false;
        }
        if (!keeps(player)) {
            DRIFTING.remove(player);
            return false;
        }
        Vec3 wanted = player.getDeltaMovement();
        com.voidreclaimer.body.BodyBoxes.Moved moved = com.voidreclaimer.body.BoxCollision.move(player, wanted);
        player.setDeltaMovement(moved.speed());
        player.move(net.minecraft.world.entity.MoverType.SELF, moved.move());
        if (!moved.normals().isEmpty() || player.horizontalCollision || player.verticalCollision) {
            DRIFTING.remove(player);
        }
        player.calculateEntityAnimation(true);
        ThrusterFlight.calmWalkBob(player);
        return true;
    }
}
