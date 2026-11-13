package com.voidreclaimer.body;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.GForceEvent;
import com.voidreclaimer.flight.GForce;
import com.voidreclaimer.flight.GForceHarm;
import com.voidreclaimer.flight.GForceTrack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.common.NeoForge;

/**
 * What G-force does to a player's body (G-force, step 3a; docs/design/plans.md, "G-force"). Each tick its held load over the held limit
 * harms it a little ({@link GForceHarm#held}), and a reading of how it moved over the instant limit at once, on the crash curve
 * ({@link GForceHarm#instant}). The harm, a share of its health under its plating, wears its frame (the core section) first, then its
 * other sections in a random order drawn each tick, each only down to half its condition, where it would start to lose effect and the body
 * health ({@link Wear#room}); what none of them has room for hurts it as {@code fly_into_wall}. A crash still hurts through
 * {@link BodyCrash}'s own rule until it is folded in, so it is not charged twice: only its share of the held load counts here.
 */
public final class GForceBodyHarm {
    /** The least health a hurt takes, in points: smaller harm is gathered until it comes to this, as a hurt every tick would be lost to vanilla's half second of grace. */
    public static final float LEAST_HURT = 1.0f;
    /** Vanilla's grace after a hurt: a smaller hurt is lost while the time left is over this. */
    private static final int GRACE_FROM = 10;

    private GForceBodyHarm() {}

    /** One tick of G-force on {@code player}'s body, after the meter read it ({@code track}). A creative or spectating body owes nothing. */
    public static void feel(ServerPlayer player, GForceTrack track) {
        if (player.isCreative() || player.isSpectator()) {
            track.paid();
            return;
        }
        if (!player.isAlive()) {
            return;
        }
        double held = GForceHarm.held(track.load(), Config.GFORCE_HELD_LIMIT.get(), Config.GFORCE_HELD_HARM.get());
        double top = GForce.impact(Bodies.stats(player).flight().maxSpeed());
        double instant = GForceHarm.instant(track.motion(), Config.GFORCE_INSTANT_LIMIT.get(), top, Config.CRASH_AT_TOP_SPEED.get());
        if (held + instant > 0.0) {
            GForceEvent event = new GForceEvent(player, track.reading(), track.load(), held, instant);
            if (!NeoForge.EVENT_BUS.post(event).isCanceled()) {
                harm(player, track, event.getHarm());
            }
        }
        pay(player, track);
    }

    /**
     * Harms {@code player}'s body by {@code share} of its health under its plating: the frame wears first, then the other sections in a
     * random order, each down to half its condition, then health, which is owed on {@code track} until it comes to {@link #LEAST_HURT}. The
     * body is stored once, however many sections wear.
     */
    public static void harm(ServerPlayer player, GForceTrack track, double share) {
        if (!(share > 0.0) || !player.isAlive()) {
            return;
        }
        BodyData body = Bodies.data(player);
        List<String> order = new ArrayList<>();
        String frame = body.coreSocket();
        if (!body.section(frame).isEmpty()) {
            order.add(frame);
        }
        List<String> rest = new ArrayList<>(body.sections().keySet());
        rest.remove(frame);
        rest.sort(null);
        Util.shuffle(rest, player.getRandom());
        order.addAll(rest);
        double[] rooms = new double[order.size()];
        for (int i = 0; i < rooms.length; i++) {
            rooms[i] = Wear.room(player, order.get(i));
        }
        double[] spread = GForceHarm.spread(share, rooms, Config.GFORCE_WEAR_PER_HARM.get());
        Map<String, Float> wear = new HashMap<>();
        for (int i = 0; i < rooms.length; i++) {
            if (spread[i] > 0.0) {
                wear.put(order.get(i), (float) Math.min(spread[i], Float.MAX_VALUE));
            }
        }
        Wear.addAll(player, wear);
        track.owe(spread[rooms.length]);
    }

    /**
     * Takes the health owed on {@code track} once it comes to {@link #LEAST_HURT} and vanilla's grace would not swallow it. What is owed is
     * cleared as it is taken, so a hurt that something refuses (a respawn's grace, an addon) is lost, never charged twice.
     */
    public static void pay(ServerPlayer player, GForceTrack track) {
        double owed = track.owe(0.0);
        if (!(owed > 0.0)) {
            return;
        }
        float damage = (float) Mth.clamp(owed * Bodies.healthUnderPlating(player), 0.0, Float.MAX_VALUE);
        if (damage >= LEAST_HURT && player.invulnerableTime <= GRACE_FROM && player.isAlive()) {
            track.paid();
            player.hurt(player.serverLevel().damageSources().flyIntoWall(), damage);
        }
    }
}
