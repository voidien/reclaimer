package com.voidreclaimer.flight;

import com.voidreclaimer.discovery.comet.CometTails;
import com.voidreclaimer.Config;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.blackhole.BlackHoleGravity;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.ZeroGravity;
import com.voidreclaimer.tether.Tether;
import com.voidreclaimer.tether.TetherData;
import com.voidreclaimer.tether.TetherPhysics;
import com.voidreclaimer.earth.RuinedEarth;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.LivingEntityMovementExtension;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * Zero-G thruster flight shared by both sides.
 *
 * <p>Thrust is relative to the view: forward/back along the look vector, strafe along the view's right vector, up/down along the
 * view's up vector, all turned by the body's roll about its look ({@link #attitude}). With the inertial dampener on,
 * the body brakes to a stop whenever no thrust key is held, and while one is held it brakes the drift off the
 * thrust's direction, so velocity follows the nose. There is no drag otherwise, so with the dampener off the body
 * drifts until it thrusts the other way. Speed is hard-capped by {@link FlightStats#maxSpeed()}. In low
 * power mode thrusters and dampener are offline and the body drifts. A clipped Tether Anchor leashes the body, and
 * the tether recall winch pulls it toward the anchor faster than top speed.
 *
 * <p>The local client simulates the movement (via {@code LivingEntityTravelMixin}); the server checks the result
 * in {@link ServerFlightHandler}.
 */
public final class ThrusterFlight {
    private ThrusterFlight() {}

    /** Whether the player moves by thrusters right now instead of vanilla movement. */
    public static boolean isActive(Player player) {
        // A body held in a ship's frame walks there (space.hold): it is only held while it doesn't fly.
        // Another mod carrying it (a Hypertubes trip) sets its position each tick: thrusters, and the server's checks of them, stand down.
        if (player.isSpectator() || player.isPassenger() || player.isFallFlying() || com.voidreclaimer.space.hold.Holds.isHeld(player)
                || com.voidreclaimer.api.CarriedEntities.isCarried(player) || switchedOff(player)) {
            return false;
        }
        if (!ZeroGravity.isZeroG(player)
                && (!canHover(player) || walks(player) && !player.getData(ModAttachments.FLIGHT_INPUT).engaged())) {
            return false;
        }
        return !player.isCreative() || player.getData(ModAttachments.FLIGHT_SETTINGS).creativeThrusters();
    }

    /**
     * Whether the body flies on thrusters where gravity is back (ruined Earth, or a Gravity Generator's field it can stand under): any
     * body with thrust at all. A body with no thrust cannot hold itself up, so it walks like a normal player instead of being stuck.
     */
    public static boolean canHover(Player player) {
        Level level = player.level();
        boolean gravity = RuinedEarth.is(level) || ModDimensions.isDeepSpace(level) && !ZeroGravity.isZeroG(player);
        return gravity && Handling.of(player).thrust() > 0.0;
    }

    /** A body with legs (the Mech) on ground with gravity: it walks, and its thrusters fire only while engaged. */
    public static boolean walks(Player player) {
        return com.voidreclaimer.body.Bodies.walks(player);
    }

    /**
     * Whether the body has a thruster switch (X): every body has (the owner's answer of 2026-11-11; it was only one with legs or a Mag
     * Boots module). Kept as the one place that says so.
     */
    public static boolean hasSwitch(Player player) {
        return true;
    }

    /** Whether the body has Mag Boots: legs, which have them built in, or a Mag Boots module ({@link BootModules}). */
    public static boolean hasBoots(Player player) {
        return walks(player) || BootModules.of(player) != null;
    }

    /**
     * Whether the body has switched its thrusters off ({@link FlightSettings#thrustersOff}, X on foot): it never flies or engages them,
     * in zero-G either, where it drifts. Every body has the switch ({@link #hasSwitch}), which this still asks.
     */
    public static boolean switchedOff(Player player) {
        return player.getData(ModAttachments.FLIGHT_SETTINGS).thrustersOff() && hasSwitch(player);
    }

    /**
     * Whether the body is adrift (the owner's ask of 2026-12-13: the view turned upright when the thrusters went off, with no gravity to
     * turn it): thrusters switched off ({@link #switchedOff}) in zero-G ({@link ZeroGravity#isZeroG}), with nothing seating, holding or
     * carrying it. Nothing turns a body there, so it keeps the attitude it had, its flight roll too ({@link #keepsAttitude}).
     */
    public static boolean adrift(Player player) {
        return switchedOff(player) && !player.isSpectator() && !player.isPassenger() && !player.isFallFlying()
                && !com.voidreclaimer.space.hold.Holds.isHeld(player) && !com.voidreclaimer.api.CarriedEntities.isCarried(player)
                && ZeroGravity.isZeroG(player);
    }

    /**
     * Whether the body keeps its own attitude, its flight roll ({@link ModAttachments#FLIGHT_ROLL}) and the mouse turning about its
     * rolled axes: on thrusters ({@link #isActive}) or adrift ({@link #adrift}). Anything else (a hold, a seat, gravity) levels the view.
     */
    public static boolean keepsAttitude(Player player) {
        return isActive(player) || adrift(player);
    }

    /** Whether this body could fire its thrusters here but is walking until they are engaged. */
    public static boolean canEngage(Player player) {
        if (switchedOff(player)) {
            return false;
        }
        // Held in a ship's frame it walks in the frame's gravity, whichever way that pulls, and takes off from there; and in a field that
        // would hold it, it lands there as it would under gravity.
        boolean framed = com.voidreclaimer.space.hold.Holds.isHeld(player) || com.voidreclaimer.space.hold.Holds.wouldHoldWalking(player);
        boolean gravity = canHover(player) || framed && Handling.of(player).thrust() > 0.0;
        return gravity && walks(player) && !player.isSpectator() && !player.isPassenger()
                && (!player.isCreative() || player.getData(ModAttachments.FLIGHT_SETTINGS).creativeThrusters());
    }

    /** How far under a body's feet, along its weight's down, ground still counts as landed on. */
    public static final double LANDED_DEPTH = 0.1;

    /**
     * Whether a walking body's thrusters are engaged next tick ({@link FlightInput#engagedNext}), with {@code upHeld} for Space. In a ship's
     * field that would hold it if it walked ({@link com.voidreclaimer.space.hold.Holds#wouldHoldWalking}) the body is not in zero-G for
     * this, whichever way the field pulls, and it has landed when it rests on something along the pull: so a Mech that flies down onto a
     * wall walks there, held, as one landing on a floor does (held bodies, plan step 2.9).
     */
    public static boolean engagedNext(Player player, boolean upHeld) {
        if (switchedOff(player)) {
            return false;
        }
        boolean framed = com.voidreclaimer.space.hold.Holds.wouldHoldWalking(player);
        boolean landed = player.onGround()
                || framed && com.voidreclaimer.body.BoxCollision.restsAlong(player, down(player), LANDED_DEPTH);
        return FlightInput.engagedNext(walks(player), ZeroGravity.isZeroG(player) && !framed, canEngage(player), landed, upHeld);
    }

    /**
     * The acceleration (blocks/tick²) the thrusters must cancel here, along {@link #down}: 0 in zero-G, else gravity times the config
     * factor. In deep space that gravity is a Gravity Generator's pull, whichever way it points.
     */
    public static double weight(Player player) {
        if (ModDimensions.isDeepSpace(player.level())) {
            return ZeroGravity.pullOn(player).length() * Config.HOVER_WEIGHT_FACTOR.get();
        }
        if (ZeroGravity.isZeroG(player.level(), player.blockPosition())) {
            return 0.0;
        }
        return player.getAttributeValue(Attributes.GRAVITY) * Config.HOVER_WEIGHT_FACTOR.get();
    }

    /** Which way the weight pulls, a unit vector: straight down on a planet, toward a Gravity Generator's pull in deep space. */
    public static Vec3 down(Player player) {
        if (ModDimensions.isDeepSpace(player.level())) {
            Vec3 pull = ZeroGravity.pullOn(player);
            if (pull.lengthSqr() > 0.0) {
                return pull.normalize();
            }
        }
        return FlightPhysics.DOWN;
    }

    /**
     * The speed that went into what was hit: what the hit boxes took, and what vanilla's box took on an axis it collided on. The dampener's
     * share went in {@code step}, and vanilla also slows a body in a cobweb or on soul sand, which is no crash.
     */
    private static Vec3 lostToWhatWasHit(Player player, Vec3 wanted, Vec3 kept) {
        Vec3 after = player.getDeltaMovement();
        Vec3 byVanilla = new Vec3(player.horizontalCollision ? kept.x - after.x : 0.0, player.verticalCollision ? kept.y - after.y : 0.0,
                player.horizontalCollision ? kept.z - after.z : 0.0);
        return wanted.subtract(kept).add(byVanilla);
    }

    /** Under this share of its speed over the last second, which comes down slowly ({@link #hullLastSecond}), the hull itself is stopping ({@link HullStop}). */
    private static final double SLOWING = 0.95;

    /** What a stopping hull has taken off each body aboard it so far. Side: both, as {@link #ASKED}. */
    private static final java.util.Map<Player, HullStop> STOPS = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /**
     * How long back the hull's fastest tick counts for {@link #hullSpeed}: when the game hitches, a client's copy of a ship stands still for
     * three or four ticks and then flies on. At 3 such a hitch read as a ship that stopped, and a pilot who had just got up at 8 b/s lost half
     * of it on the windscreen (play run 52). A ship that really stops is felt as a crash this many ticks on, a third of a second.
     */
    private static final int HULL_TICKS = 7;
    /** The most the hull's own ticks count for over its speed read over the last 20, which a hitch of four or five brings down by up to a third. */
    private static final double OVER_AVERAGE = 1.5;

    /**
     * The speed of the hull round {@code player}, when all it can touch in a move of {@code wanted} is the ship it flies with; else
     * {@link Vec3#ZERO} (that very object). Vanilla and Sable take a body's speed off along whatever it touches as if that stood still, so for the move
     * the body has only its speed from the hull, and the hull's is put back after: a wall, a leaning floor or a corner then takes nothing but
     * what the body had over the ship. Before, one touch cost a body loose in a ship at 8 b/s a third of its speed and the ship flew on
     * without it; the client's copy of the ship missing one tick is enough for one (play run 35, 2026-12-23). With another ship, a rock or a
     * block of the world within its reach this tick it is as it always was.
     */
    private static Vec3 hullSpeed(Player player, Vec3 wanted) {
        dev.ryanhcode.sable.sublevel.SubLevel ship = ShipFrame.ship(player);
        if (ship == null || Tether.isRecalling(player)) {
            return Vec3.ZERO;
        }
        Vec3 frame = ShipFrame.speed(player);
        if (frame.lengthSqr() < 1.0E-8 || !com.voidreclaimer.body.BoxCollision.onlyShipNear(player, ship, wanted)
                || !player.level().noBlockCollision(player, player.getBoundingBox().expandTowards(wanted)) || com.voidreclaimer.body.BoxCollision.rockAhead(player, wanted)) {
            return Vec3.ZERO;
        }
        // The frame's speed is fitted to the last second's poses: right for a ship that speeds up, but a hitch or a stop bends the fit down to nothing
        // within ticks. The plain average comes down slowly then, so the faster of the two is the measure, and the hull's own last ticks say how it goes.
        Vec3 average = com.voidreclaimer.body.ShipMotion.secondAt(player.level(), ship, player.position());
        Vec3 most = frame.lengthSqr() >= average.lengthSqr() ? frame : average;
        double speed = most.length();
        double lately = com.voidreclaimer.body.ShipMotion.fastestLately(player.level(), ship, player.position(), most.scale(1.0 / speed), HULL_TICKS);
        return lately <= 0.0 ? Vec3.ZERO : most.scale(Math.min(OVER_AVERAGE, lately / speed));
    }

    /** How fast the ship {@code player} flies with went over the last second, by its average or its fitted speed, whichever is more: blocks a tick. */
    private static double hullLastSecond(Player player) {
        dev.ryanhcode.sable.sublevel.SubLevel ship = ShipFrame.ship(player);
        double frame = ShipFrame.speed(player).length();
        return ship == null ? frame : Math.max(frame, com.voidreclaimer.body.ShipMotion.secondAt(player.level(), ship, player.position()).length());
    }

    /**
     * The speed of a body that went {@code before} into a move, when {@code left} is what the move left of its speed from a hull going {@code hull}:
     * its own, to the bit, if nothing was taken. Pure.
     */
    static Vec3 withHull(Vec3 before, Vec3 left, Vec3 hull) {
        return left.equals(before.subtract(hull)) ? before : left.add(hull);
    }

    /** How fast {@code speed} was going the way {@code hit} points: nothing if it was going the other way. */
    private static Vec3 along(Vec3 speed, Vec3 hit) {
        Vec3 way = hit.normalize();
        return way.scale(Math.max(0.0, speed.dot(way)));
    }

    /** Hears a body losing more speed than is safe. Installed by the client entrypoint, which keeps this class free of client-only references. */
    public static volatile java.util.function.Consumer<Vec3> crashed = lost -> {};

    /** Hears a big body stopped by something with a ship near it, and how fast it was going that way. Installed by the client entrypoint, as {@link #crashed} is. */
    public static volatile java.util.function.Consumer<Vec3> pushed = lost -> {};

    /** Too little to tell the server about: a body at rest against a hull loses this much to rounding alone. */
    private static final double SMALLEST_PUSH = 1.0E-4;
    /** With no thrust held, too little to be a push: the wind alone leans a body on a hull with about this much. */
    private static final double SMALLEST_DRIFT = 0.01;

    /**
     * A body leaving a moving ship keeps its speed as Sable's inherited velocity, which Sable adds to every move and fades only at the end of
     * vanilla travel, the method this class replaces. Left there it carries the body on for good, unseen by the HUD and out of the dampener's
     * reach, so it goes into the momentum.
     */
    private static void takeShipSpeed(Player player) {
        Vector3d inherited = ((LivingEntityMovementExtension) player).sable$getInheritedVelocity();
        if (inherited.lengthSquared() > 0.0) {
            // Who got up from a seat this tick has the ship's speed already (ShipFrame.tick).
            if (!ShipFrame.gaveSpeed(player)) {
                player.addDeltaMovement(new Vec3(inherited.x, inherited.y, inherited.z));
            }
            inherited.zero();
        }
    }

    /** Drops the speed Sable has {@code player} inherit from a ship it left, for a body given that speed another way. */
    static void dropShipSpeed(Player player) {
        ((LivingEntityMovementExtension) player).sable$getInheritedVelocity().zero();
    }

    /** The speed a flyer asked for in a flight tick, before what it met bent it, and on which of its ticks. */
    private record Asked(Vec3 speed, int tick) {}

    /*
     * Side: both. Written by the flight tick, which runs for the local player on its client; read by the hold on either side. Keyed by Entity.equals, the id, so a singleplayer host's server player finds its own client's entry, bounded
     * by the tick check in askedSpeed; a LAN guest's server player finds none.
     */
    private static final java.util.Map<Player, Asked> ASKED = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /**
     * The speed {@code entity} asked for in its flight tick just past, before vanilla's collision bent it, or null if it didn't fly then.
     * A body a ship's field takes as it lands keeps this, not what the collision left: landing straight onto a tilted deck, vanilla stops
     * the fall into the slope one axis at a time and leaves the rest of the approach as a shove along it (the owner's report of
     * 2026-11-09, {@code Holds.relativeSpeed}).
     */
    @javax.annotation.Nullable
    public static Vec3 askedSpeed(net.minecraft.world.entity.Entity entity) {
        if (!(entity instanceof Player player)) {
            return null;
        }
        Asked asked = ASKED.get(player);
        return asked != null && player.tickCount - asked.tick() <= 1 ? asked.speed() : null;
    }

    /** The tick of each player's on which the server last moved it (a teleport), till its next flight tick. Client only. Side: client. */
    private static final java.util.Map<Player, Integer> MOVED = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** The server moved the local player {@code player} (a teleport): kept for {@link #movedByServer} till it flies again. */
    public static void serverMoved(Player player) {
        MOVED.put(player, player.tickCount);
        DeckRest.forget(player);
    }

    /**
     * Whether the server moved {@code entity} this tick or the last, and it has not flown since: its place is the server's, as the server
     * had the world then, so a hold whose word comes with it is the server's to place ({@code Holds.applySync}). Its own place read through
     * this client's copy of a moving ship, which lags the server's, would put it ticks of the ship's travel off where the server stood it.
     */
    public static boolean movedByServer(net.minecraft.world.entity.Entity entity) {
        Integer tick = entity instanceof Player player ? MOVED.get(player) : null;
        return tick != null && entity.tickCount - tick <= 1;
    }

    /** Replaces vanilla travel for the local player: apply thrust, then move with collisions and no drag. */
    public static void travel(Player player) {
        com.voidreclaimer.debug.CarriedTrace.travelStart(player);
        MOVED.remove(player);
        OutsidePush.entering(player, player.getDeltaMovement());
        takeShipSpeed(player);
        // A big body turns first, so thrust goes where it now points. A push off a wall is a move, not a speed: it stays out of the momentum.
        Vec3 push = com.voidreclaimer.body.BodyTurning.turn(player);
        if (push.lengthSqr() > 0.0) {
            player.move(MoverType.SELF, push);
        }
        // A coasting carried frame keeps the body with this client's copy of the hull, which moves on at the server's pace: the move by the
        // server's ticks past one, a move and not a speed (ShipFrame.coastCarry; rejoin-drift-cause).
        // Its speed is put back after: vanilla's move zeroes an axis that hits a block, and a paced move against the hull's motion (a pace
        // under 1) would zero a resting body's speed on the trailing side, as the Helm's base did in the coast (rejoin-drift-cause review).
        // A body resting on a ship under way is moved back to its place on it the same way (DeckRest).
        Vec3 paced = ShipFrame.coastCarry(player).add(DeckRest.move(player));
        if (paced.lengthSqr() > 0.0) {
            Vec3 speed = player.getDeltaMovement();
            player.move(MoverType.SELF, paced);
            player.setDeltaMovement(speed);
        }
        Vec3 carried = player.getDeltaMovement();
        Vec3 wanted = step(player, carried, player.getData(ModAttachments.FLIGHT_INPUT));
        ASKED.put(player, new Asked(wanted, player.tickCount));
        com.voidreclaimer.body.BodyBoxes.Moved moved = com.voidreclaimer.body.BoxCollision.move(player, wanted);
        Vec3 hull = hullSpeed(player, wanted);
        player.setDeltaMovement(moved.speed().subtract(hull));
        player.move(MoverType.SELF, moved.move());
        if (hull != Vec3.ZERO) {
            // Sable's own collision effects (a landing's sound, a bounce) measure what it had against the hull's speed themselves.
            var info = ((dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension) player).sable$getCollisionInfo();
            if (info != null) {
                info.preDeltaMovement = moved.speed();
            }
            Vec3 left = player.getDeltaMovement();
            // Sable leaves a body moving up as it is when the move itself went down, so under the ceiling of a ship that sinks it is stopped here.
            if (info != null && info.verticalCollision && info.motion != null && (info.motion.y - moved.move().y) * left.y < -1.0E-9) {
                left = left.multiply(1.0, 0.0, 1.0);
            }
            player.setDeltaMovement(withHull(moved.speed(), left, hull));
        }
        Vec3 lost = lostToWhatWasHit(player, wanted, moved.speed());
        boolean shipNear = lost.lengthSqr() > SMALLEST_PUSH * SMALLEST_PUSH && com.voidreclaimer.body.BoxCollision.nearShip(player);
        // A client's idea of a hull's speed is a guess from poses it is smoothing out, so against a ship it says how fast the body was going
        // that way, and the server takes off what the hull was really doing.
        Vec3 hit = shipNear ? along(wanted, lost) : lost;
        // A crash is the speed the body brought into the contact. This tick's thrust only pushes: held into a wall it would be a hit every
        // tick, a G-force load that builds and kills. A push on a ship still takes the thrust, which is what moves the ship.
        Vec3 crash = FlightPhysics.broughtIn(carried, hit);
        // On the hull of the ship it flies with, how hard it hit is what the hull took off it, not how fast the two fly.
        Vec3 took = hull == Vec3.ZERO ? crash : FlightPhysics.broughtIn(carried.subtract(hull), lost);
        boolean slowing = hull != Vec3.ZERO && hull.length() < SLOWING * hullLastSecond(player);
        Vec3 felt = STOPS.computeIfAbsent(player, body -> new HullStop()).tick(player.tickCount, took, slowing);
        if (felt.length() * FlightStats.TICKS_PER_SECOND > com.voidreclaimer.body.BodyCrash.reportedFrom() && !Tether.isRecalling(player)) {
            // The server takes the hull's speed off what it hears, so what the hull still does goes on top.
            crashed.accept(felt.add(along(hull, felt)));
        }
        double smallest = player.getData(ModAttachments.FLIGHT_INPUT).isThrusting() ? SMALLEST_PUSH : SMALLEST_DRIFT;
        if (shipNear && lost.lengthSqr() > smallest * smallest && hit.lengthSqr() > 0.0 && !Tether.isRecalling(player)) {
            pushed.accept(hit);
        }
        player.calculateEntityAnimation(true);
        calmWalkBob(player);
        DeckRest.moved(player);
        OutsidePush.leaving(player, player.getDeltaMovement());
        com.voidreclaimer.debug.CarriedTrace.travelEnd(player);
    }

    /**
     * Touching a wall or floor sets {@code onGround}, which makes vanilla's walking view-bob (and limb swing) kick in,
     * so a drone resting against the floor of a tunnel would bob. Thrusters never walk: keep the bob at zero.
     * Runs after vanilla's per-tick bob update, so the rendered bob is zero.
     */
    public static void calmWalkBob(Player player) {
        player.bob = 0f;
        player.oBob = 0f;
    }

    /**
     * Which way a flying body's thrust axes point: where it points ({@link com.voidreclaimer.body.BodyTurning#of}, a big body's heading
     * lagging its view, its roll too), else its view rolled by its flight roll ({@link ModAttachments#FLIGHT_ROLL}; held bodies, plan step 2.10).
     */
    public static FlightAttitude attitude(Player player) {
        com.voidreclaimer.body.BodyHeading heading = com.voidreclaimer.body.BodyTurning.of(player);
        // A big body's heading carries its roll: as it turns on its own client, and as the server heard it there.
        boolean heard = !player.level().isClientSide() && Double.isFinite(com.voidreclaimer.body.BodyTurning.degreesPerTick(player));
        float roll = com.voidreclaimer.body.BodyTurning.turning(player) || heard ? heading.roll() : player.getData(ModAttachments.FLIGHT_ROLL);
        return new FlightAttitude(heading.yaw(), heading.pitch(), roll);
    }

    /** The most a flying body rolls in a tick, in degrees ({@link FlightPhysics#rollPerTick}), by the config's roll speed and the body's roll gyros. */
    public static double rollPerTick(Player player) {
        return FlightPhysics.rollPerTick(Config.FLIGHT_ROLL_RATE.get(), com.voidreclaimer.body.Bodies.view(player).stats().rollBoost(),
                com.voidreclaimer.body.BodyTurning.degreesPerTick(player));
    }

    /** The thrust an input asks for, a vector of up to unit length per axis, along the body's rolled axes ({@link #attitude}). */
    public static Vec3 thrust(Player player, FlightInput input) {
        return attitude(player).basis().along(input.forwardAxis(), input.strafeAxis(), input.verticalAxis());
    }

    /** One tick of thruster physics for this player, plus the tether: returns the new velocity. */
    public static Vec3 step(Player player, Vec3 velocity, FlightInput input) {
        FlightStats stats = Handling.of(player);
        Vec3 frame = ShipFrame.speed(player);
        double weight = weight(player);
        // A black hole's pull, which the dampener does not hold against (FlightPhysics.fall) unless it is weaker than a share of the body's
        // thrust (FlightPhysics.holdsAgainst). A ship in its reach falls by the pull at its middle (BlackHolePull), and its frame takes that
        // up as it speeds up (ShipFrame.speed, next tick), so the body is judged from the frame less the ship's fall this tick: the step
        // feels only the tide, the pull where the body is less the ship's (a few hundredths of a b/s² a block off the middle), which the
        // dampener holds against as against any weak pull, and the body moves by the frame, as the ship does. Before, the whole pull went on
        // after the step, unbraked: a body beside an orbiting deck rode a tick's fall ahead of it, wandering a block, and the tide crept it
        // off (frame-tidal-hold). A carried frame's coast is a frame too, its vessel loaded on this side or not (rejoin-coast-jump).
        boolean framed = ShipFrame.ship(player) != null || ShipFrame.coastFall(player) != null;
        Vec3 falls = framed ? shipPull(player) : Vec3.ZERO;
        // A coast that moves on at the server's pace takes the body's own pull at that pace too, so the tide is the hull's (rejoin-drift-cause).
        double pace = ShipFrame.coastPace(player);
        Vec3 pull = BlackHoleGravity.perTick(player).scale(pace).subtract(falls);
        // The hold is judged on a tick's pull, the paced pull over its pace: the share of thrust scales with it (rejoin-drift-cause review).
        double holdShare = ShipFrame.holdShareAtPace(Config.BLACK_HOLE_DAMPENER_HOLD.get(), pace);
        boolean powered = Energy.canPowerSystems(player);
        Vec3 next = FlightPhysics.step(
                velocity.subtract(frame.subtract(falls)),
                thrust(player, input),
                powered,
                player.getData(ModAttachments.FLIGHT_SETTINGS).dampener(),
                stats,
                cloudDrag(player),
                weight,
                down(player),
                com.voidreclaimer.earth.EarthWind.at(player.level(), player.position()),
                FlightPhysics.sideShare(input),
                pull,
                holdShare,
                framed ? 0.0 : BlackHoleGravity.escape(player)).add(frame);
        // Inside a vessel's bounds thrust stops at the speed limit near vessels, measured from the vessel (n1213a-q-interior-speed).
        next = InteriorSpeedLimit.apply(player, velocity, next, stats, powered);
        if (com.voidreclaimer.debug.CarriedTrace.running(player)) {
            com.voidreclaimer.debug.CarriedTrace.step(player, frame, falls, pull, FlightPhysics.holdsAgainst(pull, stats, powered,
                    player.getData(ModAttachments.FLIGHT_SETTINGS).dampener(), holdShare), velocity, next, ShipFrame.coastLeft(player));
        }
        // A Landing Module brakes a fall toward the ground under it, so only under a pull a body could stand on.
        double falling = ZeroGravity.isZeroG(player) ? 0.0 : weight;
        return tether(player, Landers.brake(player, next, stats.maxSpeed(), falling), stats);
    }

    /**
     * The pull the ship whose frame {@code player} flies in falls by this tick, blocks a tick: the black hole's at the ship's middle, as the
     * ship layer gives it ({@link com.voidreclaimer.blackhole.BlackHolePull#pull}); on a client, by the hole the server told of. None
     * without a frame, and none where the body feels no pull of its own for being out of deep space or carried by another mod. While a
     * carried frame coasts, the pull it fell by ({@link ShipFrame#coastFall}), not one read at this side's copy of the vessel: a client's
     * copy glides from the carry for about two seconds, tens of blocks off the hull, and the pull there, against the body's, flung a guest
     * off the deck at up to 10 b/s (rejoin-coast-jump).
     */
    public static Vec3 shipPull(Player player) {
        Vec3 coasting = ShipFrame.coastFall(player);
        if (coasting != null) {
            return coasting;
        }
        dev.ryanhcode.sable.sublevel.SubLevel ship = ShipFrame.ship(player);
        if (ship == null || !ModDimensions.isDeepSpace(player.level()) || com.voidreclaimer.api.CarriedEntities.isCarried(player)) {
            return Vec3.ZERO;
        }
        org.joml.Vector3dc middle = ship.logicalPose().position();
        return BlackHoleGravity.perTickAt(player.level(), new Vec3(middle.x(), middle.y(), middle.z()));
    }

    /** The recall winch overrides thrust; otherwise a clipped tether acts as a leash. */
    private static Vec3 tether(Player player, Vec3 velocity, FlightStats stats) {
        Vec3 anchor = Tether.anchorPoint(player);
        if (anchor == null) {
            return velocity;
        }
        TetherData data = Tether.data(player);
        Vec3 center = player.getBoundingBox().getCenter();
        if (data.recalling()) {
            return TetherPhysics.recall(velocity, anchor.subtract(center), Tether.recallSpeed(player),
                    stats.acceleration() * Config.RECALL_SPEED_FACTOR.get());
        }
        if (data.clipped()) {
            return FlightPhysics.capSpeed(TetherPhysics.leash(velocity, center.subtract(anchor), Config.TETHER_LENGTH.get()),
                    stats.maxSpeed());
        }
        return velocity;
    }

    /**
     * Drag from the dust cloud around the player, thickened by a cloud bloom and thinned by a wreck surfacing under way, or a comet's tail,
     * whichever is denser; the same on client and server (a shared seed, and the bloom, the surfacing and the comet's place as the level's
     * synced discoveries say).
     */
    static FlightPhysics.CloudDrag cloudDrag(Player player) {
        DustField field = DustField.of(player.level());
        net.minecraft.world.phys.Vec3 centre = player.getBoundingBox().getCenter();
        double cloud = field == null ? 0.0 : com.voidreclaimer.discovery.bloom.CloudBlooms.boost(player.level(), centre,
                com.voidreclaimer.discovery.WreckSurfacings.thin(player.level(), centre, field.sample(centre).density()));
        double density = Math.max(cloud, CometTails.density(player.level(), centre));
        if (density <= 0.0) {
            return FlightPhysics.CloudDrag.NONE;
        }
        return new FlightPhysics.CloudDrag(density, Config.CLOUD_DRAG.get(), Config.CLOUD_SPEED_PENALTY.get());
    }

    /** Whether the dampener is braking this tick (for energy cost). */
    public static boolean isBraking(Player player, FlightInput input, double speed) {
        return !input.isThrusting() && speed > 1.0E-3 && player.getData(ModAttachments.FLIGHT_SETTINGS).dampener();
    }
}
