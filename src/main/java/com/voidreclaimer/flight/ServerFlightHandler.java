package com.voidreclaimer.flight;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.tether.Tether;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Server side of thruster flight: charges energy for thrust and braking, and checks that the client-simulated
 * movement stays within the body's top speed.
 *
 * <p>The speed check looks at displacement over a one-second window rather than single ticks, so bunched-up move
 * packets don't cause false positives. A single-tick jump larger than any legal move is treated as a teleport and
 * restarts the window. On a violation the player is moved back to the start of the window and stopped.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ServerFlightHandler {
    static final int WINDOW_TICKS = 20;
    /** Larger than anything thrusters allow per tick, smaller than vanilla's own "moved too quickly" limit. */
    private static final double TELEPORT_JUMP = 8.0;
    /** The share of a ship's speed a body flying with it may seem to go faster than the ship, from how a client's moves arrive. */
    private static final double SHIP_SLACK = 0.25;
    /** Blocks a tick, plus a share of the ship's speed: beside a ship a body's moves come in bunches, so slower than this it is holding still. */
    static final double HOLDING_BY_A_SHIP = 0.05;
    static final double HOLDING_SHARE = 0.1;
    /** Slack for collision push-out and rounding. */
    private static final double SLACK_BLOCKS = 1.0;
    /** The fastest the wind can carry a body, in blocks a second, for anything that goes by speed. */
    public static final double MOST_WIND = 30.0;
    private static final int OVERLAP_CHECK_TICKS = 10;
    /** Deeper than rounding or a push being worked out, in blocks; relief sets a Colossus down only where its arms are shallower ({@code BodyHarm.spot}). */
    public static final double DEEP_OVERLAP = 0.5;
    private static final int DEEP_OVERLAP_TICKS = 40;

    private ServerFlightHandler() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        FlightTracker tracker = player.getData(ModAttachments.FLIGHT_TRACKER);
        // The move since the last tick, before it is noted: a body faster than a portal's pane is not missed by it.
        com.voidreclaimer.earth.PortalSweep.crossed(player, tracker.lastSeen());
        tracker.thrustDown(player.getData(ModAttachments.FLIGHT_INPUT).down(), player.position());
        tracker.saw(player.position());
        if (!ThrusterFlight.isActive(player)) {
            tracker.clear();
            return;
        }

        if (!player.getData(ModAttachments.BODY_HEARD).lagging()) {
            tracker.settle(com.voidreclaimer.body.BodyTurning.of(player));
        }
        // A vessel's frame, or the drift kept from the last one: a body still at a vessel's speed just past its frame is judged by its own speed.
        Vec3 carry = tracker.carry(ShipFrame.framed(player), ShipFrame.speed(player), Handling.of(player).maxSpeed());
        Vec3 position = tracker.inFrame(player.position(), carry);
        Vec3 previous = tracker.latest();
        double stepDistance = previous == null ? 0.0 : previous.distanceTo(position);
        if (stepDistance > TELEPORT_JUMP) {
            tracker.clear();
            stepDistance = 0.0;
        } else if (previous != null) {
            // Dust and braking read the step against the vessel's frame the body is in now, never against a drift: a body that drifts on
            // at a lost frame's speed scoops and brakes as fast as it goes in the world.
            stepDistance = position.subtract(previous).add(carry).subtract(ShipFrame.speed(player)).length();
        }

        tracker.setLastSpeed(stepDistance);
        double shipSpeed = ShipFrame.speed(player).length();
        chargeEnergy(player, shipSpeed > 0.0 ? tracker.steadySpeed(position, HOLDING_BY_A_SHIP + shipSpeed * HOLDING_SHARE) : stepDistance);
        if (Tether.isRecalling(player) || player.getData(ModAttachments.AFTERBURNER).fading()) {
            // The server itself started the winch, or the burn that is fading, which are faster than top speed: restart the window after it.
            tracker.clear();
        } else if (!Energy.isExempt(player) && (checkSpeed(player, tracker, position, carry) || checkOverlap(player, tracker, position))) {
            return;
        }
        tracker.record(position, Handling.of(player).maxSpeed(), WINDOW_TICKS);
    }

    /** Commands, ender pearls, chorus fruit etc. move the player legitimately. */
    @SubscribeEvent
    static void onTeleport(EntityTeleportEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.getData(ModAttachments.FLIGHT_TRACKER).clear();
            player.getData(ModAttachments.FLIGHT_TRACKER).forgetSeen();
        }
    }

    /**
     * A dimension change leaves the client with no attachments, so its copy of the keys starts empty, and it only reports a
     * change. Keys let go during the load would never be reported, and the server would go on charging for them. Keys still
     * held differ from the client's empty copy, so they are sent again.
     */
    @SubscribeEvent
    static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        event.getEntity().setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE);
        ShipFrame.changedDimension(event.getEntity());
    }

    /**
     * Charges a tick's flight energy for a body going {@code speed} blocks a tick from its frame: thrust, the hover share, and the brake
     * (the dampener's, or the speed limit near vessels', once). Public for the GameTests ({@code InteriorSpeedGameTests}).
     */
    public static void chargeEnergy(ServerPlayer player, double speed) {
        if (Energy.isExempt(player) || !Energy.canPowerSystems(player)) {
            return;
        }
        FlightInput input = player.getData(ModAttachments.FLIGHT_INPUT);
        double thrustPerTick = Config.THRUST_ENERGY_COST.get() / FlightStats.TICKS_PER_SECOND;
        double perTick;
        if (input.isThrusting()) {
            perTick = thrustPerTick;
            com.voidreclaimer.body.Wear.onThrustTick(player);
        } else {
            // Holding altitude under gravity spends the share of thrust that cancels weight, on top of any braking.
            double hover = hoverShare(player);
            perTick = hover * thrustPerTick;
            if (hover > 0.0) {
                com.voidreclaimer.body.Wear.onThrustTick(player);
            }
        }
        // The dampener's brake, or the speed limit near vessels braking a body down to it (thrust or no), costs the same, once a tick.
        if (ThrusterFlight.isBraking(player, input, speed)
                || InteriorSpeedLimit.braking(player, input, speed, Handling.of(player))) {
            perTick += Config.BRAKE_ENERGY_COST.get() / FlightStats.TICKS_PER_SECOND;
        }
        if (perTick <= 0.0) {
            return;
        }
        Energy.consume(player, (float) perTick * com.voidreclaimer.body.Bodies.stats(player).energyUse());
    }

    /** The share of thrust this player is spending to hold up its weight right now (0 in zero-G). */
    public static double hoverShare(Player player) {
        FlightStats stats = Handling.of(player);
        boolean dampener = player.getData(ModAttachments.FLIGHT_SETTINGS).dampener();
        boolean powered = Energy.canPowerSystems(player);
        double share = FlightPhysics.hoverShare(stats, ThrusterFlight.weight(player), dampener, powered);
        // Held against a black hole's weak pull, the thrusters spend its worth as they do a weight's; a body in a ship's frame falls with
        // its ship and holds against nothing (ThrusterFlight.step).
        if (ShipFrame.ship(player) == null) {
            share += FlightPhysics.heldShare(com.voidreclaimer.blackhole.BlackHoleGravity.perTick(player), stats, powered, dampener,
                    Config.BLACK_HOLE_DAMPENER_HOLD.get());
        }
        return Math.min(1.0, share);
    }

    /**
     * A body under power with the dampener on lands under control, however far it came down: vanilla's distance-based
     * damage would hurt every normal hover descent. A free fall (no power, or the dampener off) still hurts as in vanilla, unless a
     * Landing Module takes it.
     */
    @SubscribeEvent
    static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof Player player && !fallHurts(player)) {
            event.setCanceled(true);
        }
    }

    /** Whether vanilla's fall damage reaches this body. */
    public static boolean fallHurts(Player player) {
        return !(ThrusterFlight.isActive(player) && !Energy.isExempt(player) && Energy.canPowerSystems(player)
                && player.getData(ModAttachments.FLIGHT_SETTINGS).dampener())
                // A body held in a ship's frame falls along the frame's down, and is hurt by the frame's pull (space.hold.Holds).
                && (com.voidreclaimer.space.hold.Holds.isHeld(player) || !com.voidreclaimer.space.ZeroGravity.isZeroG(player))
                && Landers.of(player) == null;
    }

    /**
     * A big body's boxes are flown on the client, so the server looks now and then. A body held deep in a block for two seconds goes back
     * to where it was last clear, or to the nearest clear spot if that one is deep in something now (a block put on it); a hair of overlap, or a
     * body that has never been clear here, is left alone. Ships don't count: one can
     * move into a body by itself, and the client can't get out of that. Returns true if the player was corrected.
     */
    private static boolean checkOverlap(ServerPlayer player, FlightTracker tracker, Vec3 position) {
        if (player.tickCount % OVERLAP_CHECK_TICKS != 0) {
            return false;
        }
        var chassis = com.voidreclaimer.body.Bodies.view(player).chassis();
        // A walker's extra boxes are checked too (its arms; its trunk is vanilla's), Colossus PR 3a.
        if (com.voidreclaimer.body.BodyBoxes.kind(chassis) == com.voidreclaimer.body.BodyBoxes.Kind.VANILLA) {
            return false;
        }
        if (com.voidreclaimer.body.BoxCollision.overlap(player) < DEEP_OVERLAP) {
            tracker.clearOfBlocks(position, chassis);
            return false;
        }
        Vec3 clear = tracker.lastClear(chassis);
        if (clear == null || tracker.deepFor(OVERLAP_CHECK_TICKS) < DEEP_OVERLAP_TICKS) {
            return false;
        }
        Vec3 back = tracker.inWorld(clear);
        // A block put on a body that stood clear leaves its last clear spot, where it stands, deep in the block too: pulled back there it would
        // stay stuck and be pulled again. It goes to the nearest spot its boxes are clear at, and where there is none within reach it stays.
        if (com.voidreclaimer.body.BoxCollision.overlapAt(player, back) >= DEEP_OVERLAP) {
            var nearest = com.voidreclaimer.body.BoxCollision.nearestClear(player);
            if (nearest.isEmpty()) {
                VoidReclaimer.LOGGER.debug("{} is stuck inside something and no spot within reach is clear; leaving it", player.getName().getString());
                tracker.restartDeep();
                return false;
            }
            back = nearest.get();
        }
        VoidReclaimer.LOGGER.warn("{} stayed inside something for {} ticks; correcting", player.getName().getString(), DEEP_OVERLAP_TICKS);
        tracker.clear();
        pullBack(player, back);
        return true;
    }

    /** Beside a ship it keeps the ship's speed: stopped dead, it would be left behind for good. */
    private static void pullBack(ServerPlayer player, Vec3 to) {
        player.connection.teleport(to.x, to.y, to.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(ShipFrame.speed(player));
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }

    /** Returns true if the player was corrected. */
    private static boolean checkSpeed(ServerPlayer player, FlightTracker tracker, Vec3 position, Vec3 carry) {
        int ticks = tracker.size();
        if (ticks < WINDOW_TICKS) {
            return false;
        }
        // The oldest entry was recorded `ticks` ticks before the current position.
        Vec3 start = tracker.oldest();
        // In a big rock's gravity the top speed rises with the circle's speed there, and eases off past its edge (Handling): the highest top
        // the body had over the window, so a body that left a field, or dropped toward a rock, at the top it had is not pulled back for it.
        double half = player.getBbHeight() / 2.0;
        double top = Math.max(Handling.of(player).maxSpeed(), tracker.mostTop());
        // The wind over ruined Earth can carry the body faster than its own top speed.
        double maxSpeed = top
                // A client's moves come in bunches, and beside a ship each bunch carries the ship's speed too, which only the window's average takes off.
                + carry.length() * SHIP_SLACK
                + (player.level().dimension() == com.voidreclaimer.earth.RuinedEarth.DIMENSION ? Config.EARTH_WIND_SPEED.get() / 20.0 : 0.0)
                // A turn pushes a body off what it swings into, on top of its own speed.
                + (player.getData(ModAttachments.BODY_HEARD).lagging() ? com.voidreclaimer.body.BodyBoxes.MOST_PUSH : 0.0)
                // A fall into a black hole is not capped at the top speed (FlightPhysics.fallingTop). The window's ends as the tracker puts
                // them in the world (moved by what a ship carried), at the middle of the box, where the pull acts (BlackHoleGravity.perTick).
                + com.voidreclaimer.blackhole.BlackHoleGravity.mostFall(player, tracker.inWorld(start).add(0.0, half, 0.0),
                        tracker.inWorld(position).add(0.0, half, 0.0));
        double tolerance = Config.SPEED_CHECK_TOLERANCE.get();
        double moved = start.distanceTo(position);
        double allowed = FlightPhysics.allowedDistance(ticks, maxSpeed, tolerance, SLACK_BLOCKS);
        boolean exceeded = FlightPhysics.exceedsSpeedLimit(start, position, ticks, maxSpeed, tolerance, SLACK_BLOCKS);
        if (exceeded && tracker.leftDrift(Handling.of(player).maxSpeed())) {
            // Slowed off the drift kept from a vessel's frame (its client dropped the frame too, or it hit something): judged in the world from now.
            tracker.stats().recordExcused(player.level().getGameTime());
            tracker.clear();
            return false;
        }
        tracker.stats().record(moved, allowed, ticks, player.level().getGameTime(), exceeded);
        if (!exceeded) {
            return false;
        }
        VoidReclaimer.LOGGER.warn("{} moved {} blocks in {} ticks under thruster flight (allowed {}); correcting",
                player.getName().getString(), String.format("%.2f", moved), ticks, String.format("%.2f", allowed));
        tracker.clear();
        pullBack(player, tracker.inWorld(start));
        return true;
    }
}
