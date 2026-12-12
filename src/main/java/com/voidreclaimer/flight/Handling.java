package com.voidreclaimer.flight;

import com.google.common.collect.MapMaker;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.NaturalFields;
import com.voidreclaimer.space.OrbitPlot;
import java.lang.ref.WeakReference;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** A player's current handling. Kept here, not on {@link FlightStats}, since the api jar holds that record and none of the game. */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Handling {
    /**
     * What is kept of a player between calls. Its last look for the big rock whose gravity holds it: where and in which tick it looked,
     * and the rock as a flying body feels it ({@link #of} is asked several times a tick on each side, so the fields are read once for each
     * tick and place). And the rock's raise of its top speed as it eases off past a field's edge ({@link #ease}).
     * It holds its levels weakly: a client level holds its players, so a strong one here would keep the player key, and the old level
     * with it, alive after a dimension change or leaving a world (vanilla never takes the old LocalPlayer out of the old ClientLevel).
     */
    static final class Kept {
        @Nullable WeakReference<Level> lookLevel;
        long lookTick;
        @Nullable Vec3 lookAt;
        @Nullable OrbitPlot.Rock rock;
        @Nullable WeakReference<Level> easeLevel;
        /** Blocks a tick over the body's own top, carried from the raise of the tick before as it eases off. */
        double carried;
        /** The raise the body had this tick at its start: the rock's where it was, or what it carried, whichever was more. */
        double held;
    }

    /**
     * Side: both, by the player object's identity (weak keys: Entity.equals compares the id, and a singleplayer host's client and server
     * players share one), each read on its own thread, so the map is a concurrent one.
     */
    private static final Map<Player, Kept> KEPT = new MapMaker().weakKeys().makeMap();

    private Handling() {
    }

    /**
     * Current handling for a player, from the assembled body and any burn in progress (both sides; the client has the synced body). A flown
     * drone's body goes no faster than the drone itself ({@link DroneSpeed}), burn or not. In a big rock's natural gravity the top speed
     * rises to {@code flight.rockOrbitTopShare} of the speed of a circle round the rock where the body is ({@link FlightPhysics#rockTop}),
     * and past the field's edge eases off to its own over {@code flight.rockOrbitEaseSeconds} ({@link #ease}), on both sides, so the
     * server's speed check allows it too.
     */
    public static FlightStats of(Player player) {
        FlightStats own = own(player);
        Kept kept = kept(player);
        double raise = Math.max(raise(player, kept, own.maxSpeed()), same(kept.easeLevel, player.level()) ? kept.carried : 0.0);
        return raised(own, raise, BodyRules.droneBody(Bodies.data(player)) ? DroneSpeed.of(player) : Double.POSITIVE_INFINITY);
    }

    /**
     * {@code own} with its top speed {@code raise} blocks a tick higher, then capped at {@code cap} (a flown drone's speed, else
     * infinite), so a rock's gravity never takes a flown drone's body past the drone itself.
     */
    static FlightStats raised(FlightStats own, double raise, double cap) {
        if (!(raise > 0.0)) {
            return own;
        }
        FlightStats up = new FlightStats(own.mass(), own.thrust(), own.brakeForce(), own.maxSpeed() + raise, own.sideBrakeForce(), own.sideThrust());
        return FlightPhysics.capTopSpeed(up, cap);
    }

    /** Whether {@code ref} is {@code level} itself. */
    private static boolean same(@Nullable WeakReference<Level> ref, Level level) {
        return ref != null && ref.get() == level;
    }

    /** The body's handling before a rock's gravity raises its top speed: the burn, and a flown drone's cap. */
    private static FlightStats own(Player player) {
        FlightStats stats = Bodies.stats(player).flight();
        float factor = player.getData(ModAttachments.AFTERBURNER).speedFactor();
        FlightStats burned = factor > 1f ? new FlightStats(stats.mass(), stats.thrust(), stats.brakeForce(), stats.maxSpeed() * factor,
                stats.sideBrakeForce(), stats.sideThrust()) : stats;
        return BodyRules.droneBody(Bodies.data(player)) ? FlightPhysics.capTopSpeed(burned, DroneSpeed.of(player)) : burned;
    }

    /**
     * Once a tick on each side, before the body moves: the raise of the top speed the body had last tick eases off
     * ({@link FlightPhysics#easedRaise}) and is carried into this one, so past a field's edge the speed over its own top goes in a cushion,
     * not in one tick. A client keeps only its own player's.
     */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Pre event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        ease(event.getEntity());
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.HANDLING_EASE_ON_CLIENT, framed);
    }

    static void ease(Player player) {
        Level level = player.level();
        if (level.isClientSide() && !player.isLocalPlayer()) {
            return;
        }
        Kept kept = kept(player);
        if (!same(kept.easeLevel, level)) {
            kept.easeLevel = new WeakReference<>(level);
            kept.carried = 0.0;
            kept.held = 0.0;
        }
        if (kept.held == 0.0 && !ModDimensions.isDeepSpace(level)) {
            kept.carried = 0.0;
            return;
        }
        kept.carried = FlightPhysics.easedRaise(kept.held, Config.ROCK_ORBIT_EASE_SECONDS.get());
        kept.held = Math.max(raise(player, kept, own(player).maxSpeed()), kept.carried);
    }

    /** How far, blocks a tick, a big rock's gravity raises a top speed of {@code own} where the body is now: 0 out of every field. */
    private static double raise(Player player, Kept kept, double own) {
        double share = Config.ROCK_ORBIT_TOP_SHARE.get();
        if (!(share > 0.0)) {
            return 0.0;
        }
        Vec3 at = player.getBoundingBox().getCenter();
        return top(own, looked(player, kept, at), at, share) - own;
    }

    /**
     * {@code own}, blocks a tick, raised in the gravity of {@code rock} (as a flying body feels it, in blocks a second squared; none: not
     * raised) for a body's middle at {@code at}, to {@code share} of the circle's speed there.
     */
    static double top(double own, @Nullable OrbitPlot.Rock rock, Vec3 at, double share) {
        if (rock == null) {
            return own;
        }
        double perSecond = FlightStats.TICKS_PER_SECOND;
        return FlightPhysics.rockTop(own, rock.acceleration() / (perSecond * perSecond), at.distanceTo(rock.centre()), share);
    }

    /** A level unloading takes its players' kept looks and eases with it (the client's, after a dimension change or leaving a world). */
    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        forgetOnUnload(event.getLevel());
    }

    /** Forgets what is kept for the players of {@code level}, as it unloads. */
    public static void forgetOnUnload(net.minecraft.world.level.LevelAccessor level) {
        KEPT.keySet().removeIf(player -> player.level() == level);
    }

    /** Whether anything is kept for {@code player} (a test's look). */
    public static boolean keeps(Player player) {
        return KEPT.containsKey(player);
    }

    /** How many client players anything is kept for, for {@code /vrclient statics}. */
    public static int clientKept() {
        return (int) KEPT.keySet().stream().filter(player -> player.level().isClientSide()).count();
    }

    /** Forgets the client players, on leaving a world. */
    public static void forgetClient() {
        KEPT.keySet().removeIf(player -> player.level().isClientSide());
    }

    private static Kept kept(Player player) {
        return KEPT.computeIfAbsent(player, p -> new Kept());
    }

    /** {@link #felt} at {@code at}, read once for each tick and place the player is asked about. */
    @Nullable
    private static OrbitPlot.Rock looked(Player player, Kept kept, Vec3 at) {
        Level level = player.level();
        long tick = level.getGameTime();
        if (same(kept.lookLevel, level) && kept.lookTick == tick && at.equals(kept.lookAt)) {
            return kept.rock;
        }
        OrbitPlot.Rock rock = felt(level, at);
        kept.lookLevel = new WeakReference<>(level);
        kept.lookTick = tick;
        kept.lookAt = at;
        kept.rock = rock;
        return rock;
    }

    /**
     * The big rock whose natural gravity holds the player's body now, as a flying body feels it ({@link #felt(Level, Vec3)}), read once for
     * each tick and place on each side: the raised top speed and the Orbital Computer's circle (client/hud/ClientOrbit) read this one rock.
     */
    @Nullable
    public static OrbitPlot.Rock felt(Player player) {
        return looked(player, kept(player), player.getBoundingBox().getCenter());
    }

    /**
     * The big rock whose natural gravity holds {@code at} ({@link OrbitPlot#nearestRock}), as a flying body feels it ({@link #felt(OrbitPlot.Rock,
     * double)}). None outside deep space or out of every rock's field.
     */
    @Nullable
    static OrbitPlot.Rock felt(Level level, Vec3 at) {
        if (!ModDimensions.isDeepSpace(level)) {
            return null;
        }
        return felt(OrbitPlot.nearestRock(NaturalFields.at(level, at), at, NaturalFields.rules().reach()), Config.HOVER_WEIGHT_FACTOR.get());
    }

    /**
     * A big rock as a flying body feels it: its pull times {@code weightFactor} ({@code hoverWeightFactor}), since a rock reaches a flying
     * body only as the weight its thrusters cancel ({@link ThrusterFlight#weight}), not with the field's whole pull. Read with the whole
     * pull, the Orbital Computer's circle speed was about 2.9 times what a body needs (the rock-orbit spike, 2026-12-11). None for none.
     */
    @Nullable
    public static OrbitPlot.Rock felt(@Nullable OrbitPlot.Rock rock, double weightFactor) {
        return rock == null ? null : rock.pulling(weightFactor);
    }

    /** {@code debug flight}'s line on a big rock's gravity raising the top speed. */
    public static String rockLine(Player player) {
        Vec3 at = player.getBoundingBox().getCenter();
        Kept kept = kept(player);
        double own = own(player).maxSpeed();
        OrbitPlot.Rock rock = looked(player, kept, at);
        double perSecond = FlightStats.TICKS_PER_SECOND;
        double top = of(player).maxSpeed();
        String easing = kept.carried > 0.0 ? String.format(Locale.ROOT, ", easing off from %.1f over its own", kept.carried * perSecond) : "";
        if (rock == null) {
            return String.format(Locale.ROOT, "Top speed in a rock's gravity: %.1f b/s, no big rock's field here; its own %.1f%s",
                    top * perSecond, own * perSecond, easing);
        }
        double distance = at.distanceTo(rock.centre());
        return String.format(Locale.ROOT, "Top speed in a rock's gravity: %.1f b/s (its own %.1f, %s%s); %.0f blocks from the middle of the rock at %.0f %.0f %.0f,"
                        + " felt pull %.2f b/s², a circle there %.1f b/s, times rockOrbitTopShare %.2f", top * perSecond, own * perSecond,
                top > own ? "raised" : "not raised", easing, distance, rock.centre().x, rock.centre().y, rock.centre().z, rock.acceleration(),
                OrbitPlot.rockCircleSpeed(rock.acceleration(), distance), Config.ROCK_ORBIT_TOP_SHARE.get());
    }

    /** The body's own handling with no burn, as the body panel shows it: a flown drone's body still capped at the drone's speed, as in {@link #of}. */
    public static FlightStats unburned(Player player) {
        FlightStats stats = Bodies.stats(player).flight();
        return BodyRules.droneBody(Bodies.data(player)) ? FlightPhysics.capTopSpeed(stats, DroneSpeed.of(player)) : stats;
    }
}
