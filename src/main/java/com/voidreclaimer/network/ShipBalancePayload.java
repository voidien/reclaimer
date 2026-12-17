package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.balance.ShipBalance;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the balance the HUD Link Mk II's balance view shows ({@code ship/balance/BalanceSync}): the ship the player is aboard
 * or looks at, or empty for no ship. Sent a few times a second while the view is on and the player's core carries the Mk II, whole each
 * time, so a client that lost one is right again at the next.
 */
public record ShipBalancePayload(Optional<ShipBalance> balance) implements CustomPacketPayload {
    public static final Type<ShipBalancePayload> TYPE = new Type<>(VoidReclaimer.id("ship_balance"));
    public static final StreamCodec<ByteBuf, ShipBalancePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(ShipBalance.STREAM_CODEC), ShipBalancePayload::balance,
            ShipBalancePayload::new);

    /** Client-side receiver, installed by the client entrypoint; keeps this class free of client references. */
    public static volatile Consumer<ShipBalancePayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(ShipBalancePayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
