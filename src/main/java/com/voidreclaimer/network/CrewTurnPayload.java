package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.joml.Quaterniondc;
import org.joml.Quaternionf;

/**
 * Server to client: the turn in the world the very next teleport gives this player's view, as its ship's hull is turned under it (an
 * Atmospheric Portal crossing, {@code earth/ShipPortalTravel}: the set-down by the grid-aligned hull, then the hull's exact turn). The
 * teleport turns vanilla's yaw and pitch only; a flyer on thrusters turns the top of its screen by this too, so its roll
 * ({@code FLIGHT_ROLL}, its client's own) goes with the hull ({@code flight/CarriedRoll}; idea n1201f-flyer-roll-crossing). Sent on the
 * player's own connection (a LAN guest's too) just before that teleport, so the client reads it with the look it is turned from; a client
 * not flying on thrusters does nothing with it. {@code first} marks a crossing's first turn (the set-down): a client takes a later one
 * (the exact turn) only if it took that crossing's first, since the exact turn alone would tip its roll by the ship's tilt
 * ({@code flight/CrossingRoll#told}).
 */
public record CrewTurnPayload(Quaternionf turn, boolean first) implements CustomPacketPayload {
    public static final Type<CrewTurnPayload> TYPE = new Type<>(VoidReclaimer.id("crew_turn"));
    public static final StreamCodec<ByteBuf, CrewTurnPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.QUATERNIONF, CrewTurnPayload::turn,
            ByteBufCodecs.BOOL, CrewTurnPayload::first,
            CrewTurnPayload::new);

    /** Client-side receiver, installed by the client entrypoint; keeps this class free of client references. */
    public static volatile Consumer<CrewTurnPayload> clientHandler = payload -> {};

    /**
     * Tells {@code player}'s own client that the teleport sent next turns its view by {@code turn}, the crossing's {@code first} turn or a
     * later one; nothing for a fake player, which has none.
     */
    public static void tell(ServerPlayer player, Quaterniondc turn, boolean first) {
        if (player instanceof net.neoforged.neoforge.common.util.FakePlayer) {
            return;
        }
        PacketDistributor.sendToPlayer(player, new CrewTurnPayload(new Quaternionf((float) turn.x(), (float) turn.y(), (float) turn.z(), (float) turn.w()), first));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(CrewTurnPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
