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
import net.neoforged.neoforge.common.NeoForge;

/**
 * What G-force does to a player's body (G-force, step 3a; docs/design/plans.md, "G-force"). Each tick its held load over the held limit
 * harms it a little ({@link GForceHarm#held}), and a reading of how it moved over the instant limit at once, on the crash curve
 * ({@link GForceHarm#instant}). The harm, a share of its health under its plating, wears its frame (the core section) first, then its
 * other sections and its modules in a random order drawn each tick, each only down to half its condition, where it would start to lose
 * effect and the body health ({@link Wear#room}; modules wear too by the owner's answer of 2026-11-13, Running page row
 * {@code n1113v-gforce-frame-parts}); what none of them has room for hurts it as {@code fly_into_wall}. A crash is harmed by {@link BodyCrash},
 * which hands its harm to {@link #harm} (step 3c), so the instant rule here reads only how the body moved ({@link GForceTrack#motion}) and
 * a hit is not charged twice; its share of the held load still counts here.
 */
public final class GForceBodyHarm {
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
     * Harms {@code player}'s body by {@code share} of its health under its plating: the frame wears first, then the other sections and the
     * modules in a random order, each down to half its condition, then health, which is owed on {@code track} until it comes to {@link GForceHarm#LEAST_HURT}. The
     * body is stored once, however many sections wear.
     */
    public static void harm(ServerPlayer player, GForceTrack track, double share) {
        if (!(share > 0.0) || !player.isAlive()) {
            return;
        }
        BodyData body = Bodies.data(player);
        List<Part> order = new ArrayList<>();
        String frame = body.coreSocket();
        if (!body.section(frame).isEmpty()) {
            order.add(new Part(frame, null));
        }
        // The other sections and every module, the frame's own too, in one random order: a module is a part as a section is.
        List<Part> rest = new ArrayList<>();
        for (String socket : body.sections().keySet()) {
            if (!socket.equals(frame)) {
                rest.add(new Part(socket, null));
            }
        }
        for (BodyData.Mount mount : body.modules().keySet()) {
            rest.add(new Part(mount.socket(), mount));
        }
        rest.sort(Part.ORDER);
        Util.shuffle(rest, player.getRandom());
        order.addAll(rest);
        double[] rooms = new double[order.size()];
        for (int i = 0; i < rooms.length; i++) {
            Part part = order.get(i);
            rooms[i] = part.mount() == null ? Wear.room(player, part.socket()) : Wear.room(player, part.mount());
        }
        double[] spread = GForceHarm.spread(share, rooms, Config.GFORCE_WEAR_PER_HARM.get());
        Map<String, Float> sections = new HashMap<>();
        Map<BodyData.Mount, Float> modules = new HashMap<>();
        for (int i = 0; i < rooms.length; i++) {
            if (spread[i] > 0.0) {
                Part part = order.get(i);
                float amount = (float) Math.min(spread[i], Float.MAX_VALUE);
                if (part.mount() == null) {
                    sections.put(part.socket(), amount);
                } else {
                    modules.put(part.mount(), amount);
                }
            }
        }
        Wear.addAll(player, sections, modules);
        track.owe(spread[rooms.length]);
    }

    /** A part G-force can wear: the section in {@code socket}, or the module on {@code mount} when there is one. */
    private record Part(String socket, @javax.annotation.Nullable BodyData.Mount mount) {
        /** A fixed order to shuffle from, so the same random draws give the same order: by socket, its section before its modules. */
        static final java.util.Comparator<Part> ORDER = java.util.Comparator.comparing(Part::socket)
                .thenComparing(part -> part.mount() == null ? -1 : part.mount().kind().ordinal())
                .thenComparingInt(part -> part.mount() == null ? -1 : part.mount().index());
    }

    /**
     * Takes the health owed on {@code track} once it comes to {@link GForceHarm#LEAST_HURT} and vanilla's grace would not swallow it
     * ({@link GForceHarm#due}). What is owed is cleared as it is taken, so a hurt that something refuses (a respawn's grace, an addon) is
     * lost, never charged twice.
     */
    public static void pay(ServerPlayer player, GForceTrack track) {
        double owed = track.owe(0.0);
        if (!(owed > 0.0)) {
            return;
        }
        float damage = GForceHarm.due(owed, Bodies.healthUnderPlating(player), player.invulnerableTime);
        if (damage > 0f && player.isAlive()) {
            track.paid();
            player.hurt(player.serverLevel().damageSources().flyIntoWall(), damage);
        }
    }
}
