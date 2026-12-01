package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The black hole nearest a player, told once they come within {@code blackhole/BlackHoleWatch.WARN} times its reach, or none (black holes
 * Phase 2): its middle, edge radius, pull (GM, in blocks cubed per second squared) and reach, in blocks, and {@code band}, how far out
 * its inner band wears a body's parts ({@code blackhole/BlackHoleBodyTides}), in blocks: the band's outer side, or 0 where the server
 * wears none (known issue L163: a flying body was told nothing of the wear). The client keeps the last one for the pilot's HUD. Sent by
 * the server only when it changes; {@link #NONE} has an edge of 0.
 */
public record BlackHoleNearPayload(double x, double y, double z, double edge, double strength, double reach, double band)
        implements CustomPacketPayload {
    public static final BlackHoleNearPayload NONE = new BlackHoleNearPayload(0, 0, 0, 0, 0, 0, 0);
    public static final Type<BlackHoleNearPayload> TYPE = new Type<>(VoidReclaimer.id("black_hole_near"));
    /** Seven fields: {@code StreamCodec.composite} stops at six. */
    public static final StreamCodec<RegistryFriendlyByteBuf, BlackHoleNearPayload> STREAM_CODEC = NeoForgeStreamCodecs.composite(
            ByteBufCodecs.DOUBLE, BlackHoleNearPayload::x,
            ByteBufCodecs.DOUBLE, BlackHoleNearPayload::y,
            ByteBufCodecs.DOUBLE, BlackHoleNearPayload::z,
            ByteBufCodecs.DOUBLE, BlackHoleNearPayload::edge,
            ByteBufCodecs.DOUBLE, BlackHoleNearPayload::strength,
            ByteBufCodecs.DOUBLE, BlackHoleNearPayload::reach,
            ByteBufCodecs.DOUBLE, BlackHoleNearPayload::band,
            BlackHoleNearPayload::new);

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<BlackHoleNearPayload> clientHandler = payload -> {};

    /** Whether a black hole is near; {@link #NONE} is not. */
    public boolean near() {
        return edge > 0;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(BlackHoleNearPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
