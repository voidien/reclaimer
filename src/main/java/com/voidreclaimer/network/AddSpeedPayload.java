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
 */
public record AddSpeedPayload(double x, double y, double z, Optional<Frame> frame) implements CustomPacketPayload {
    public static final Type<AddSpeedPayload> TYPE = new Type<>(VoidReclaimer.id("add_speed"));

    /** The vessel whose frame the player keeps, and where its middle was at the carry, in the world. */
    public record Frame(UUID vessel, Vec3 middle) {
        public static final StreamCodec<ByteBuf, Frame> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Frame::vessel,
                ByteBufCodecs.DOUBLE, frame -> frame.middle().x,
                ByteBufCodecs.DOUBLE, frame -> frame.middle().y,
                ByteBufCodecs.DOUBLE, frame -> frame.middle().z,
                (vessel, x, y, z) -> new Frame(vessel, new Vec3(x, y, z)));

        /** The middle, or null where it is not a finite place (the coast then falls by the pull where the body is). */
        @javax.annotation.Nullable
        public Vec3 finiteMiddle() {
            return Double.isFinite(middle.x) && Double.isFinite(middle.y) && Double.isFinite(middle.z) ? middle : null;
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
