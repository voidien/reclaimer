package com.voidreclaimer.body;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.body.assembly.StatDelta;
import com.voidreclaimer.registry.ModAttachments;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A big body's turn: the view moves at once and the body follows, as fast as its weight lets it, pushed off anything in its way. It runs
 * in flight and adrift (thrusters off in zero-G, {@code ThrusterFlight.adrift}), so a body that does neither simply points where it looks.
 * A small body has no state here and always points at its view.
 */
public final class BodyTurning {
    /** Further in a tick than any body flies: it was moved, by a teleport or a link, and starts again at its view. */
    private static final double JUMP = 16.0;
    /** How much faster than the body's rate the server lets a heading arrive, and over how many ticks at most. */
    private static final double TURN_ROOM = 1.5;
    private static final int MOST_TICKS_HEARD = 20;

    /** Where a heavy body points this tick and last, and where it was. Kept only while it flies, so it isn't saved. */
    public record State(@Nullable BodyHeading now, @Nullable BodyHeading before, int tick, @Nullable ResourceKey<Level> level, @Nullable Chassis chassis,
                        @Nullable Vec3 at) {
        public static final State NONE = new State(null, null, 0, null, null, null);
    }

    /**
     * What the server has heard of a big body's turn, for itself and for everyone who can see it: where it points while it isn't pointing
     * at its view, and its view's flight roll, which the server has no other way to know, so its boxes roll with it.
     *
     * @param lagging whether the body is behind its view at all; {@code yaw}, {@code pitch} and {@code roll} are its heading then
     * @param roll    while it isn't lagging, the view's roll
     * @param tick    the server's tick count when it heard
     */
    public record Heard(boolean lagging, float yaw, float pitch, float roll, int tick) {
        public static final Heard NONE = new Heard(false, 0f, 0f, 0f, 0);
        public static final StreamCodec<ByteBuf, Heard> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Heard::lagging,
                ByteBufCodecs.FLOAT, Heard::yaw,
                ByteBufCodecs.FLOAT, Heard::pitch,
                ByteBufCodecs.FLOAT, Heard::roll,
                ByteBufCodecs.VAR_INT, Heard::tick,
                Heard::new);

        BodyHeading heading() {
            return new BodyHeading(yaw, pitch, roll);
        }

        /** The view as the server has it: the player's yaw and pitch, and the roll it heard. */
        BodyHeading view(Player player) {
            return new BodyHeading(player.getYRot(), player.getXRot(), lagging ? 0f : roll);
        }
    }

    private BodyTurning() {}

    /** Turned one tick ago or just now: anything older is a body that stopped flying, and it picks up at its view. */
    private static boolean live(Player player, State state) {
        return state.now() != null && player.tickCount - state.tick() <= 1;
    }

    /** Where {@code player}'s body points: its own turn on the client that flies it, what the server heard anywhere else. */
    public static BodyHeading of(Player player) {
        // Parked in a ship's frame it points where the frame carries it, whatever its view does.
        BodyHeading parked = com.voidreclaimer.space.hold.Holds.parkedHeading(player);
        if (parked != null) {
            return parked;
        }
        State state = player.getData(ModAttachments.BODY_TURN);
        if (live(player, state)) {
            return state.now();
        }
        Heard heard = player.getData(ModAttachments.BODY_HEARD);
        return heard.lagging() ? heard.heading() : heard.view(player);
    }

    /**
     * The roll the server last heard from {@code player}'s client for a view it has caught up with, any body's (a small one's too): what
     * another player's client draws that body rolled by. 0 while a big body lags its view, whose heading carries its roll.
     */
    public static float heardRoll(Player player) {
        Heard heard = player.getData(ModAttachments.BODY_HEARD);
        return heard.lagging() ? 0f : heard.roll();
    }

    /** Whether {@code player}'s big body is turning on this side now: in flight, on the client that flies it. */
    public static boolean turning(Player player) {
        return live(player, player.getData(ModAttachments.BODY_TURN));
    }

    /** Where any body points: a player's as {@link #of(Player)}, anything else's along its view. */
    public static BodyHeading of(LivingEntity entity) {
        if (entity instanceof Player player) {
            return of(player);
        }
        BodyHeading parked = com.voidreclaimer.space.hold.Holds.parkedHeading(entity);
        return parked != null ? parked : new BodyHeading(entity.getYRot(), entity.getXRot());
    }

    /**
     * A big body let go by the frame it was parked in keeps pointing where it stood ({@code heading}) and turns to its view from there
     * at its own rate, so its boxes don't jump: on the client that flies it its turn starts there, and the server takes it as the last
     * word heard, which holds the client's next words to the body's rate. A body that doesn't fly on drops back to its view, as any does.
     */
    public static void resume(Player player, BodyHeading heading) {
        BodyView body = Bodies.view(player);
        if (Double.isInfinite(rate(body.stats()))) {
            return;
        }
        if (player instanceof ServerPlayer server) {
            player.setData(ModAttachments.BODY_HEARD, new Heard(true, heading.yaw(), heading.pitch(), heading.roll(), server.getServer().getTickCount()));
        } else if (player.isLocalPlayer()) {
            player.setData(ModAttachments.BODY_TURN, new State(heading, heading, player.tickCount, player.level().dimension(), body.chassis(), player.position()));
        }
    }

    /** Where a heavy body points between ticks, for drawing it; null for a body that points at its view. */
    @Nullable
    public static BodyHeading at(Player player, float partialTick) {
        State state = player.getData(ModAttachments.BODY_TURN);
        if (!live(player, state)) {
            Heard heard = player.getData(ModAttachments.BODY_HEARD);
            return heard.lagging() ? heard.heading() : null;
        }
        return state.before().lerp(state.now(), partialTick);
    }

    /**
     * The flying client says where the body points, or that it has caught up and how its view is rolled. The client is trusted no
     * further than the body could turn since the last word, with some room for packets arriving in bunches: a body that says more is held
     * to that. The view's roll is taken as the view's yaw and pitch are.
     */
    public static void heard(ServerPlayer player, boolean lagging, float yaw, float pitch, float roll) {
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch) || !Float.isFinite(roll)) {
            return;
        }
        double rate = rate(Bodies.view(player).stats());
        int tick = player.getServer().getTickCount();
        // A body too small to turn with weight has no heading of its own, only its view's roll, which the others' clients draw it with.
        if (!lagging || Double.isInfinite(rate)) {
            player.setData(ModAttachments.BODY_HEARD, new Heard(false, 0f, 0f, Mth.wrapDegrees(roll), tick));
            return;
        }
        Heard last = player.getData(ModAttachments.BODY_HEARD);
        // Not the view now: the packet that moved it lands first, so it is where the body is turning to. The body starts from where it pointed.
        BodyHeading from = last.lagging() ? last.heading() : player.getData(ModAttachments.FLIGHT_TRACKER).settled(last.view(player));
        int ticks = last.lagging() ? Mth.clamp(tick - last.tick(), 0, MOST_TICKS_HEARD) : 1;
        BodyHeading now = from.atMost(new BodyHeading(yaw, Mth.clamp(pitch, -90f, 90f), Mth.wrapDegrees(roll)), rate * TURN_ROOM * ticks);
        player.setData(ModAttachments.BODY_HEARD, new Heard(true, now.yaw(), now.pitch(), now.roll(), tick));
    }

    /** The most {@code stats} can turn in a tick, in degrees, by the config. */
    private static double rate(BodyStats stats) {
        return BodyHeading.degreesPerTick(stats, Config.BODY_TURN_FACTOR.get(), Config.BODY_TURN_SLOWEST.get(), Config.BODY_TURN_FASTEST.get());
    }

    /** The most {@code player}'s body can turn in a tick, in degrees, by the config: infinite for a body too small to turn with weight. */
    public static double degreesPerTick(Player player) {
        return rate(Bodies.view(player).stats());
    }

    /** The most a body of {@code stats} can turn in a tick, in degrees, by the config: infinite for one too small to turn with weight. */
    public static double degreesPerTick(BodyStats stats) {
        return rate(stats);
    }

    /** The config's turn numbers, for the screens that show a body's turn speed. */
    public static StatDelta.TurnLimits limits() {
        return new StatDelta.TurnLimits(Config.BODY_TURN_FACTOR.get(), Config.BODY_TURN_SLOWEST.get(), Config.BODY_TURN_FASTEST.get());
    }

    /** The boxes of {@code view}'s fitted sections at {@code heading}. */
    static List<BodyBoxes.Box> place(LivingEntity body, BodyView view, BodyHeading heading) {
        BodyData data = view.data();
        // A walker's extra boxes stand upright, turned by its heading's yaw only (Colossus PR 3a).
        BodyHeading turn = BodyBoxes.kind(view.chassis()) == BodyBoxes.Kind.EXTRA ? new BodyHeading(heading.yaw(), 0f, 0f) : heading;
        return BodyBoxes.place(view.chassis(), socket -> !data.section(socket).isEmpty(), body.position(), turn.rotation(), view.stats().scale());
    }

    /** Turns the body one tick toward the view. Returns how far that pushed it: a move to make, not a speed. */
    public static Vec3 turn(Player player) {
        // The view's whole turn, its flight roll too: a big body rolls with it, at its turn rate.
        BodyHeading view = new BodyHeading(player.getYRot(), player.getXRot(), player.getData(ModAttachments.FLIGHT_ROLL));
        BodyView body = Bodies.view(player);
        double rate = rate(body.stats());
        if (Double.isInfinite(rate)) {
            player.setData(ModAttachments.BODY_TURN, State.NONE);
            return Vec3.ZERO;
        }
        State state = player.getData(ModAttachments.BODY_TURN);
        ResourceKey<Level> level = player.level().dimension();
        Vec3 at = player.position();
        if (!live(player, state) || !level.equals(state.level()) || !body.chassis().equals(state.chassis()) || state.at().distanceToSqr(at) > JUMP * JUMP) {
            player.setData(ModAttachments.BODY_TURN, new State(view, view, player.tickCount, level, body.chassis(), at));
            return Vec3.ZERO;
        }
        BodyHeading now = state.now();
        // A view the mouse already holds to the body's rate (CraftTurn) is followed as it is: easing would leave the body trailing it.
        BodyHeading next = player.getData(ModAttachments.DIRECT_TURN) ? now.atMost(view, rate) : now.toward(view.yaw(), view.pitch(), view.roll(), rate);
        BodyHeading.Turn turn = next.equals(now) ? new BodyHeading.Turn(now, shovedBy(player, body, now)) : now.turn(next, heading -> place(player, body, heading), blocksFor(player, body, now, next));
        player.setData(ModAttachments.BODY_TURN, new State(turn.heading(), now, player.tickCount, level, body.chassis(), at));
        return turn.push();
    }

    /**
     * A ship that moves into a still body shoves it along, the way a turn into a wall does. A body in motion needs none of this: its own
     * move sees the ship. Up to {@link BodyBoxes#MOST_PUSH} a tick: a ship that outruns that gets ahead of it, and the push catches up if it can.
     */
    private static Vec3 shovedBy(Player player, BodyView body, BodyHeading heading) {
        if (!BoxCollision.nearShip(player)) {
            return Vec3.ZERO;
        }
        List<BodyBoxes.Box> boxes = place(player, body, heading);
        List<BodyBoxes.Box> ships = BoxCollision.shipsNear(player.level(), boxes, BodyBoxes.MOST_PUSH);
        return ships.isEmpty() ? Vec3.ZERO : BodyBoxes.pushOut(boxes, ships);
    }

    /** Everything near the body where it is and where it would be: a block missing from where it is reads as a body less buried than it is. */
    private static List<BodyBoxes.Box> blocksFor(Player player, BodyView body, BodyHeading now, BodyHeading next) {
        List<BodyBoxes.Box> both = new ArrayList<>(place(player, body, now));
        both.addAll(place(player, body, next));
        return BoxCollision.solidsNear(player, both, Vec3.ZERO, BodyBoxes.MOST_PUSH);
    }
}
