package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The black hole nearest a player, told once they come within {@code blackhole/BlackHoleWatch.WARN} times its reach, or none (black holes
 * Phase 2): its middle, edge radius, pull (GM, in blocks cubed per second squared) and reach, in blocks. The client keeps the last one
 * for the pilot's HUD. Sent by the server only when it changes; {@link #NONE} has an edge of 0. {@code frameHeld}: the ship whose frame the
 * player flies in is held still by a Station Anchor, so the body feels the pull in it as outside a ship ({@code flight/ShipFrame#fallsWith},
 * black holes Phase 5); false with no frame.
 */
public record BlackHoleNearPayload(double x, double y, double z, double edge, double strength, double reach, boolean frameHeld) implements CustomPacketPayload {
    public static final BlackHoleNearPayload NONE = new BlackHoleNearPayload(0, 0, 0, 0, 0, 0);
    public static final Type<BlackHoleNearPayload> TYPE = new Type<>(VoidReclaimer.id("black_hole_near"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BlackHoleNearPayload> STREAM_CODEC = StreamCodec.of((buffer, payload) -> {
        buffer.writeDouble(payload.x);
        buffer.writeDouble(payload.y);
        buffer.writeDouble(payload.z);
        buffer.writeDouble(payload.edge);
        buffer.writeDouble(payload.strength);
        buffer.writeDouble(payload.reach);
        buffer.writeBoolean(payload.frameHeld);
    }, buffer -> new BlackHoleNearPayload(buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble(),
            buffer.readDouble(), buffer.readBoolean()));

    /** One with no frame held. */
    public BlackHoleNearPayload(double x, double y, double z, double edge, double strength, double reach) {
        this(x, y, z, edge, strength, reach, false);
    }

    /** The same black hole, told with {@code held} as its {@link #frameHeld}. */
    public BlackHoleNearPayload withFrameHeld(boolean held) {
        return held == frameHeld ? this : new BlackHoleNearPayload(x, y, z, edge, strength, reach, held);
    }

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
