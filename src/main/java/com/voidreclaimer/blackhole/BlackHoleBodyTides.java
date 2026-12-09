package com.voidreclaimer.blackhole;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.CarriedEntities;
import com.voidreclaimer.api.event.BodyWornByBlackHoleEvent;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.OrbitMath;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A black hole's inner band wears the bodies in it, as it tears a vessel's blocks ({@link BlackHoleTides}; the owner's answer of
 * 2026-11-14): once a second, every section and module of a player's body (the main one or a shell being flown, loose or aboard a vessel)
 * lying between the edge and its kind's {@code inner_band} wears by {@code blackHoles.bodyWearPerSecond} at the edge, less the shallower it
 * lies ({@link OrbitMath#depth}), none at the band's outer side. It goes through {@link Wear#tide}, so a section's wear resistance counts and
 * it can be repaired, and it can wear a part right out, as a crash can, except thruster modules and the last section that can still move the
 * body, which keep 1%. An addon can change or stop it ({@link BodyWornByBlackHoleEvent}). Creative, spectating, dying and carried bodies
 * are left alone, as the edge leaves them ({@link BlackHoleEdge}); a parked shell is a loose thing, and not worn.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BlackHoleBodyTides {
    /** How often the band wears the bodies in it, in server ticks. */
    static final int EVERY = 20;

    private BlackHoleBodyTides() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        serverTick(event);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.BLACK_HOLE_BODY_TIDES, started);
    }

    private static void serverTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY != 0 || !(Config.BLACK_HOLE_BODY_WEAR.get() > 0)) {
            return;
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            wear(player, EVERY / 20.0);
        }
    }

    /**
     * {@code seconds} of the band's wear on {@code player}'s body, if it lies in a black hole's inner band and is not left alone, unless an
     * addon cancels it. What the server's tick does once a second for every player; GameTests call it directly.
     */
    public static void wear(ServerPlayer player, double seconds) {
        double perSecond = Config.BLACK_HOLE_BODY_WEAR.get();
        if (!(perSecond > 0) || !ModDimensions.isDeepSpace(player.level()) || sparedBy(player) != null) {
            return;
        }
        Vec3 at = player.getBoundingBox().getCenter();
        BlackHoles.Hole hole = BlackHolePull.nearest(player.serverLevel(), at.x, at.z);
        if (hole == null) {
            return;
        }
        double depth = OrbitMath.depth(at.distanceTo(hole.centre()), hole.edge(), hole.innerBand());
        float amount = amount(perSecond, depth, seconds);
        if (!(amount > 0f)) {
            return;
        }
        BodyWornByBlackHoleEvent worn = new BodyWornByBlackHoleEvent(player, hole.kindId(), hole.centre(), hole.edge(), depth, amount);
        if (!NeoForge.EVENT_BUS.post(worn).isCanceled() && worn.getAmount() > 0f) {
            Wear.tide(player, worn.getAmount());
        }
    }

    /**
     * How far out, in blocks, a black hole whose inner band reaches {@code innerBand} blocks wears the bodies in it, at {@code perSecond}
     * a second ({@code blackHoles.bodyWearPerSecond}): the band's outer side, or 0 when none wears. What a body's client is told
     * ({@code BlackHoleNearPayload#band}), so its HUD says parts wear only where they do. Pure, for unit tests.
     */
    public static double band(double innerBand, double perSecond) {
        return perSecond > 0 ? innerBand : 0.0;
    }

    /**
     * Why the band leaves {@code player}'s body alone, as {@link #wear} reads it ("creative", "spectating", "dying" or "carried"), or null
     * when it wears it. Read by {@code debug blackhole} too (n1201d-debug-blackhole-band).
     */
    @javax.annotation.Nullable
    public static String sparedBy(ServerPlayer player) {
        return sparedBy(player.isCreative(), player.isSpectator(), player.isDeadOrDying(), CarriedEntities.isCarried(player));
    }

    /** {@link #sparedBy(ServerPlayer)} from what it reads. Pure, for unit tests. */
    @javax.annotation.Nullable
    static String sparedBy(boolean creative, boolean spectating, boolean dying, boolean carried) {
        return creative ? "creative" : spectating ? "spectating" : dying ? "dying" : carried ? "carried" : null;
    }

    /**
     * {@code debug blackhole}'s inner band line (n1201d-debug-blackhole-band): the band's outer side, how deep {@code distance} blocks
     * from the centre lies in it, the wear a second there ({@link #amount}), and whether the body is spared ({@code spared}, null when
     * not). Pure, for unit tests.
     */
    public static String bandLine(double distance, double edge, double innerBand, double perSecond, @javax.annotation.Nullable String spared) {
        String side = String.format(java.util.Locale.ROOT, "Inner band: out to %.1f blocks from the centre (%.1f past the edge)", innerBand, innerBand - edge);
        if (!(perSecond > 0)) {
            return side + "; wears no body (blackHoles.bodyWearPerSecond is 0)";
        }
        double depth = OrbitMath.depth(distance, edge, innerBand);
        String at = depth > 0
                ? String.format(java.util.Locale.ROOT, "you are %.1f blocks out, %.2f deep in it: wear %.4f a second", distance, depth, amount(perSecond, depth, 1.0))
                : String.format(java.util.Locale.ROOT, "you are %.1f blocks out, outside it: no wear", distance);
        return side + "; " + at + (spared == null ? "; not spared" : "; spared: " + spared);
    }

    /** The wear over {@code seconds} at {@code depth} in the band, {@code perSecond} a second at the edge. Pure, for unit tests. */
    static float amount(double perSecond, double depth, double seconds) {
        if (!(perSecond > 0) || !(depth > 0) || !(seconds > 0)) {
            return 0f;
        }
        return (float) (perSecond * Math.min(1.0, depth) * seconds);
    }
}
