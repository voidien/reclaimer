package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: add this speed, in blocks a tick, to the local player's own. A player's flight is their client's, and the server holds
 * no speed of theirs to add to: a motion packet would set the client's speed to the server's stale one. Sent by a deliberate move that
 * changed the speed of what the player goes with: an orbit catch-up's hull, whose loose things each gain its change of speed
 * ({@code Jumps.carry}; the owner's "Build it" on row n1129o-catchup-player-kick, 2026-11-30). It follows the move's teleport, which the
 * client takes relative and so keeps the speed it had.
 * <p>{@code frame}: the vessel an armed guest back from a logout was carried with, whose frame their dampener keeps until they first steer
 * ({@code flight.ShipFrame#carried}; the owner's answer n1212b-q-rejoin-dampener-frame, 2026-12-12), as Sable does not track them to it again.
 * Empty for anyone else. It names where the hull's middle was at the carry too, so the frame's first seconds of coasting fall by the pull
 * there, as the hull does: the client's copy of the vessel is still gliding from the carry then and is not read (rejoin-coast-jump).
 * Who floats aboard a vessel that jumps is sent it too, and again as the hull's speed changes in that time ({@link Frame#follows}).
 */
public record AddSpeedPayload(double x, double y, double z, Optional<Frame> frame) implements CustomPacketPayload {
    public static final Type<AddSpeedPayload> TYPE = new Type<>(VoidReclaimer.id("add_speed"));

    /** Three doubles, to the last bit. */
    private static final StreamCodec<ByteBuf, Vec3> VEC3 = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, v -> v.x, ByteBufCodecs.DOUBLE, v -> v.y, ByteBufCodecs.DOUBLE, v -> v.z, Vec3::new);

    /**
     * The vessel whose frame the player keeps, where its middle was at the carry, in the world, and the hull's speed then, blocks a tick: the
     * client's coast starts from it, not from the body's own speed once the kick is added, which carries whatever the client had that the
     * server did not know of (1.6 b/s upward in the LAN look of rejoin-drift-cause, a guest coming out of the Helm's seat). {@code coasts}
     * false: the frame alone, read off the vessel from the first tick, as once a crossing's coast ends, or for one who stood on its deck
     * through a portal and walks beyond.
     * {@code by}: how far a jump moved the hull and the player with it, zero for anything else ({@code flight.ShipFrame#jumped}).
     */
    public record Frame(UUID vessel, Vec3 middle, Vec3 hull, boolean coasts, Vec3 by) {
        public static final StreamCodec<ByteBuf, Frame> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Frame::vessel,
                VEC3, Frame::middle,
                VEC3, Frame::hull,
                ByteBufCodecs.BOOL, Frame::coasts,
                VEC3, Frame::by,
                Frame::new);

        /** A frame no jump gave. */
        public Frame(UUID vessel, Vec3 middle, Vec3 hull, boolean coasts) {
            this(vessel, middle, hull, coasts, Vec3.ZERO);
        }

        /** A frame that coasts at first, as a catch-up's carry gives. */
        public Frame(UUID vessel, Vec3 middle, Vec3 hull) {
            this(vessel, middle, hull, true);
        }

        /** The frame of {@code vessel} alone: no speed, no coast. */
        public static Frame alone(UUID vessel) {
            return new Frame(vessel, Vec3.ZERO, Vec3.ZERO, false);
        }

        /**
         * The hull of {@code vessel} goes {@code hull} now, blocks a tick: for a coast that runs already, as a pilot steers soon after a jump
         * ({@code ship.jump.JumpedCrew}). It names no middle: the coast goes on from its own.
         */
        public static Frame follows(UUID vessel, Vec3 hull) {
            return new Frame(vessel, new Vec3(Double.NaN, Double.NaN, Double.NaN), hull);
        }

        /** The middle, or null where it is not a finite place: a word for a coast that runs already ({@link #follows}). */
        @javax.annotation.Nullable
        public Vec3 finiteMiddle() {
            return finite(middle);
        }

        /** The hull's speed, or null where it is not a finite speed (the coast then starts from the body's own). */
        @javax.annotation.Nullable
        public Vec3 finiteHull() {
            return finite(hull);
        }

        /** How far a jump moved the hull, or zero where that is not a finite way. */
        public Vec3 finiteBy() {
            return finite(by) == null ? Vec3.ZERO : by;
        }

        @javax.annotation.Nullable
        private static Vec3 finite(Vec3 v) {
            return Double.isFinite(v.x) && Double.isFinite(v.y) && Double.isFinite(v.z) ? v : null;
        }
    }

    public static final StreamCodec<ByteBuf, AddSpeedPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, AddSpeedPayload::x,
            ByteBufCodecs.DOUBLE, AddSpeedPayload::y,
            ByteBufCodecs.DOUBLE, AddSpeedPayload::z,
            ByteBufCodecs.optional(Frame.STREAM_CODEC), AddSpeedPayload::frame,
            AddSpeedPayload::new);

    /** Client-side receiver, installed by the client entrypoint; keeps this class free of client references. */
    public static volatile BiConsumer<Vec3, Optional<Frame>> clientHandler = (speed, frame) -> {};

    public static AddSpeedPayload of(Vec3 perTick) {
        return of(perTick, Optional.empty());
    }

    /** As {@link #of(Vec3)}, with the vessel whose frame the dampener keeps until the player first steers, and its middle at the carry. */
    public static AddSpeedPayload of(Vec3 perTick, Optional<Frame> frame) {
        return new AddSpeedPayload(perTick.x, perTick.y, perTick.z, frame);
    }

    /** The speed to add, or nothing for a payload that is not a finite speed. */
    public Vec3 speed() {
        return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z) ? new Vec3(x, y, z) : Vec3.ZERO;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the client's main thread, in order with the teleport sent before it. */
    static void handle(AddSpeedPayload payload, IPayloadContext context) {
        Vec3 speed = payload.speed();
        if (speed.lengthSqr() > 0.0 || payload.frame().isPresent()) {
            clientHandler.accept(speed, payload.frame());
        }
    }
}
