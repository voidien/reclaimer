package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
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
 */
public record AddSpeedPayload(double x, double y, double z) implements CustomPacketPayload {
    public static final Type<AddSpeedPayload> TYPE = new Type<>(VoidReclaimer.id("add_speed"));

    public static final StreamCodec<ByteBuf, AddSpeedPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, AddSpeedPayload::x,
            ByteBufCodecs.DOUBLE, AddSpeedPayload::y,
            ByteBufCodecs.DOUBLE, AddSpeedPayload::z,
            AddSpeedPayload::new);

    /** Client-side receiver, installed by the client entrypoint; keeps this class free of client references. */
    public static volatile Consumer<Vec3> clientHandler = speed -> {};

    public static AddSpeedPayload of(Vec3 perTick) {
        return new AddSpeedPayload(perTick.x, perTick.y, perTick.z);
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
        if (speed.lengthSqr() > 0.0) {
            clientHandler.accept(speed);
        }
    }
}
