package com.voidreclaimer.ship;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.ShipPushedEvent;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BoxCollision;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.flight.ThrusterFlight;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A big body pushing a ship it has run into. Flight runs on the client, which says how fast the body was going that way. The server finds the
 * ship by its own boxes, so a client can only push what its body really touches, takes off what the hull was really doing there, which a client
 * can only guess at from the poses it smooths out, and passes the rest on as a hit that doesn't bounce: a ship ends up no faster than the body.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = com.voidreclaimer.VoidReclaimer.MOD_ID)
public final class ShipPush {
    /**
     * A hard landing on a deck, for {@code debug landing}: when, who, how fast it fell and how much of that pushed, in blocks a second, the
     * block it landed on, the impulse the deck took and the change in the deck's speed it made, in blocks a second.
     */
    public record Landing(long tick, String who, double fell, double pushed, String surface, double impulse, double deckChange) {}

    /** How many landings each deck keeps for {@code debug landing}. */
    static final int LANDINGS_KEPT = 8;
    /** Each level's decks' last landings, newest last: kept while the level is loaded, never saved. */
    private static final java.util.Map<net.minecraft.world.level.LevelAccessor, java.util.Map<java.util.UUID, java.util.Deque<Landing>>> LANDINGS =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** {@code ship}'s last hard landings, oldest first. */
    public static java.util.List<Landing> landings(ServerSubLevel ship) {
        var ships = LANDINGS.get(ship.getLevel());
        var kept = ships == null ? null : ships.get(ship.getUniqueId());
        return kept == null ? java.util.List.of() : java.util.List.copyOf(kept);
    }

    /** What {@code debug landing} says of {@code ship}'s last landings, newest first, as of tick {@code now}. */
    public static java.util.List<String> landingLines(ServerSubLevel ship, long now) {
        java.util.List<Landing> kept = landings(ship);
        java.util.List<String> lines = new java.util.ArrayList<>();
        String name = ship.getName() == null || ship.getName().isEmpty() ? ship.getUniqueId().toString().substring(0, 8) : ship.getName();
        if (kept.isEmpty()) {
            lines.add("No hard landing on " + name + " since its level loaded");
            return lines;
        }
        lines.add("Hard landings on " + name + ", newest first:");
        for (int i = kept.size() - 1; i >= 0; i--) {
            Landing landing = kept.get(i);
            lines.add(String.format(java.util.Locale.ROOT, "  %d ticks ago: %s fell at %.2f b/s onto %s; %s", now - landing.tick(), landing.who(), landing.fell(),
                    landing.surface(), landing.pushed() > 0.0 ? String.format(java.util.Locale.ROOT,
                            "pushed at %.2f b/s, impulse %.3f, the deck's speed changed %.4f b/s", landing.pushed(), landing.impulse(), landing.deckChange())
                            : "pushed nothing"));
        }
        return lines;
    }

    private static void keep(LivingEntity entity, ServerSubLevel ship, Vec3 feet, Vec3 speed, double pushed, double impulse, double deckChange) {
        double length = speed.length();
        net.minecraft.core.BlockPos under = net.minecraft.core.BlockPos.containing(length > 0.0 ? feet.add(speed.scale(0.2 / length)) : feet);
        String surface = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(entity.level().getBlockState(under).getBlock()).toString();
        var kept = LANDINGS.computeIfAbsent(entity.level(), key -> new java.util.concurrent.ConcurrentHashMap<>())
                .computeIfAbsent(ship.getUniqueId(), id -> new java.util.concurrent.ConcurrentLinkedDeque<>());
        kept.addLast(new Landing(entity.level().getGameTime(), entity.getName().getString(), length * FlightStats.TICKS_PER_SECOND,
                pushed * FlightStats.TICKS_PER_SECOND, surface, impulse, deckChange));
        while (kept.size() > LANDINGS_KEPT) {
            kept.pollFirst();
        }
    }

    @net.neoforged.bus.api.SubscribeEvent
    static void onLevelUnload(net.neoforged.neoforge.event.level.LevelEvent.Unload event) {
        LANDINGS.remove(event.getLevel());
    }
    /** How far past the speed lost to look: the body has stopped against the hull, a hair short of it. */
    private static final double REACH = 0.1;
    /** A client's word is held to this much of the body's top speed. */
    private static final double MOST = 1.5;

    private ShipPush() {}

    /** How fast {@code player}'s body was going into something, in blocks a tick. */
    public static void heard(ServerPlayer player, Vec3 going) {
        double perSecond = FlightStats.TICKS_PER_SECOND;
        double speed = going.length();
        if (!Double.isFinite(speed) || speed <= 0.0 || !player.isAlive() || player.isSpectator() || !ThrusterFlight.isActive(player)
                || com.voidreclaimer.tether.Tether.isRecalling(player) || Config.BODY_PUSH_MASS.get() <= 0.0) {
            return;
        }
        double most = Handling.of(player).maxSpeed() * MOST;
        Vec3 capped = speed > most ? going.scale(most / speed) : going;
        BoxCollision.ShipContact contact = BoxCollision.shipAhead(player, capped.normalize().scale(capped.length() + REACH));
        if (contact == null || !(contact.ship() instanceof ServerSubLevel ship) || ship.getMassTracker() == null) {
            return;
        }
        Vec3 push = closing(ship, contact.point(), capped);
        if (push.lengthSqr() == 0.0) {
            return;
        }
        if (canceled(new ShipPushedEvent(player, push))) {
            return;
        }
        double impulse = ShipPushMath.pushMass(Bodies.stats(player).mass() * Config.BODY_PUSH_MASS.get(), ship.getMassTracker().getMass(), Config.BODY_PUSH_MOST.get()) * perSecond;
        Vector3d inShip = new Quaterniond(Ships.orientation(ship)).conjugate().transform(new Vector3d(push.x, push.y, push.z)).mul(impulse);
        Vec3 at = ship.logicalPose().transformPositionInverse(contact.point());
        // Straight on the body: a force group is only read inside a physics tick, and Sable takes this in the ship's own coordinates.
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        if (body != null && body.isValid()) {
            // Only part of a hit acts where it lands: a light ship hit off-centre spun at 422 degrees a second. The rest goes through its middle.
            double spin = Config.BODY_PUSH_SPIN.get();
            body.applyLinearImpulse(new Vector3d(inShip).mul(1.0 - spin));
            body.applyImpulseAtPoint(new Vector3d(at.x, at.y, at.z), new Vector3d(inShip).mul(spin));
        }
    }

    /**
     * A held body landing on {@code ship}'s deck after a fall (the owner's answer of 2026-11-11): the ship is woken, since a slow one
     * sleeps, and pushed by the body's mass and speed, as a flying body's hit pushes it. A mob pushes too, with a mass by its size
     * ({@link #landingMass}); anything else that lives, an armour stand say, pushes nothing. {@code feet} and {@code speed} (blocks a tick, the
     * way it fell) are in the ship's own coordinates, where the server swept the fall itself, so the speed is already the two's closing
     * speed. A landing slower than config {@code bodyLandSpeed} pushes nothing: a jump on a deck gave the ship nothing when it left.
     * Of that speed only {@code pushes} blocks a tick pushes, the speed the body came into the ship's field with (the owner's answer of
     * 2026-11-11 to the ledge drive): the field pulled the deck toward the falling body, so the rest cancels, and only wakes the ship.
     * {@link ShipPushedEvent} is posted for every such landing, with a zero push when nothing pushes.
     */
    public static void landed(LivingEntity entity, ServerSubLevel ship, Vec3 feet, Vec3 speed, double pushes) {
        double perSecond = FlightStats.TICKS_PER_SECOND;
        double least = Config.BODY_LAND_SPEED.get();
        double length = speed.length();
        if (!Double.isFinite(length) || !Double.isFinite(feet.lengthSqr()) || least <= 0.0 || length * perSecond < least
                || !entity.isAlive() || entity.isSpectator() || Config.BODY_PUSH_MASS.get() <= 0.0 || ship.getMassTracker() == null) {
            return;
        }
        double mass = landingMass(entity);
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        if (!(mass > 0.0) || body == null || !body.isValid()) {
            return;
        }
        var physics = dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem.get(entity.level());
        if (physics != null) {
            physics.getPipeline().wakeUp(ship);
        }
        // Every hard landing posts the event (the owner's answer of 2026-11-12): one that only wakes the ship has a zero push.
        Vec3 push = pushes > 0.0 ? speed.scale(Math.min(pushes, length) / length) : Vec3.ZERO;
        Quaterniond turn = new Quaterniond(Ships.orientation(ship));
        Vector3d inWorld = turn.transform(new Vector3d(push.x, push.y, push.z));
        Vector3d fell = turn.transform(new Vector3d(speed.x, speed.y, speed.z));
        if (canceled(new ShipPushedEvent(entity, new Vec3(inWorld.x, inWorld.y, inWorld.z), new Vec3(fell.x, fell.y, fell.z)))
                || !(pushes > 0.0)) {
            keep(entity, ship, feet, speed, 0.0, 0.0, 0.0);
            return;
        }
        double impulse = ShipPushMath.pushMass(mass * Config.BODY_PUSH_MASS.get(), ship.getMassTracker().getMass(), Config.BODY_PUSH_MOST.get()) * perSecond;
        Vector3d inShip = new Vector3d(push.x, push.y, push.z).mul(impulse);
        keep(entity, ship, feet, speed, push.length(), inShip.length(), inShip.length() / ship.getMassTracker().getMass());
        double spin = Config.BODY_PUSH_SPIN.get();
        body.applyLinearImpulse(new Vector3d(inShip).mul(1.0 - spin));
        body.applyImpulseAtPoint(new Vector3d(feet.x, feet.y, feet.z), new Vector3d(inShip).mul(spin));
    }

    /**
     * What {@code entity} weighs when it lands, in a body's units of mass: a player's body, a shell or a wreck its own mass, a mob its box's volume in blocks
     * times config {@code mobPushMass} (the owner's answer of 2026-11-11), anything else nothing.
     */
    static double landingMass(LivingEntity entity) {
        if (entity instanceof ServerPlayer player) {
            return Bodies.stats(player).mass();
        }
        if (entity instanceof com.voidreclaimer.link.BodyHost) {
            // A shell or a wreck is a body, with a body's mass.
            return Bodies.stats(entity).mass();
        }
        return entity instanceof Mob ? ShipPushMath.mobMass(entity.getBbWidth(), entity.getBbHeight(), Config.MOB_PUSH_MASS.get()) : 0.0;
    }

    /** What a hit on a ship really takes from {@code player}: {@link #closing}, and of that only what a ship of that mass could stop. Unchanged if no ship is in the way. */
    public static Vec3 lostTo(ServerPlayer player, Vec3 speed) {
        double length = speed.length();
        if (length <= 0.0) {
            return speed;
        }
        Vec3 ahead = speed.scale((length + REACH) / length);
        BoxCollision.ShipContact contact = BoxCollision.shipAhead(player, ahead);
        Vec3 point = contact == null ? player.position() : contact.point();
        // A body flying with a ship reports its speed in the world, and touched the hull where its client draws it: the server's hull has moved
        // on and isn't ahead of it, so it is closed with its own ship unless real rock is in the way.
        SubLevelAccess hit = contact != null ? contact.ship() : BoxCollision.rockAhead(player, ahead) ? null : ShipFrame.ship(player);
        if (!(hit instanceof ServerSubLevel ship)) {
            return speed;
        }
        double shipMass = ship.getMassTracker() == null ? 0.0 : ship.getMassTracker().getMass();
        return closing(ship, point, speed).scale(ShipPushMath.bodyLoses(Bodies.stats(player).mass() * Config.BODY_PUSH_MASS.get(), shipMass));
    }

    /** {@code speed} in blocks a tick, less what {@code ship} is doing that way at {@code point}: nothing if the hull is pulling away. */
    private static Vec3 closing(ServerSubLevel ship, Vec3 point, Vec3 speed) {
        Vec3 way = speed.normalize();
        double hull = hullSpeed(ship, point).dot(way) / FlightStats.TICKS_PER_SECOND;
        return way.scale(Math.max(0.0, speed.length() - hull));
    }

    /** How fast the hull at {@code point} is moving, in the world, in blocks a second: the ship's speed and what its spin adds there. */
    static Vec3 hullSpeed(ServerSubLevel ship, Vec3 point) {
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        if (body == null || !body.isValid()) {
            return Vec3.ZERO;
        }
        Vector3d speed = body.getLinearVelocity(new Vector3d());
        Vector3d spin = body.getAngularVelocity(new Vector3d());
        var middle = ship.getMassTracker() == null || ship.getMassTracker().getCenterOfMass() == null ? null : ship.getMassTracker().getCenterOfMass();
        Vec3 centre = middle == null ? new Vec3(ship.logicalPose().position().x(), ship.logicalPose().position().y(), ship.logicalPose().position().z())
                : ship.logicalPose().transformPosition(new Vec3(middle.x(), middle.y(), middle.z()));
        Vector3d arm = new Vector3d(point.x - centre.x, point.y - centre.y, point.z - centre.z);
        spin.cross(arm);
        return new Vec3(speed.x + spin.x, speed.y + spin.y, speed.z + spin.z);
    }

    /**
     * Whether an addon cancelled {@code event}. A handler that throws is logged ({@link com.voidreclaimer.ship.motion.ShipEvents}) and
     * the push goes on as if no addon had answered: this runs inside a body's or a mob's own tick, which a throw would end.
     */
    private static boolean canceled(ShipPushedEvent event) {
        ShipPushedEvent asked = com.voidreclaimer.ship.motion.ShipEvents.ask(event, "the push goes on as if no addon had answered");
        return asked != null && asked.isCanceled();
    }
}
