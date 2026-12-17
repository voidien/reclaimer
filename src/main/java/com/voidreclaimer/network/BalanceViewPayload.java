package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.balance.BalanceSync;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: the HUD Link Mk II's balance view turned on or off ({@code ship/balance/BalanceSync}). The client sends it when its
 * player turns the view, and the server sends the balance only while it is on; never saved, so a client that joins again starts it off.
 */
public record BalanceViewPayload(boolean on) implements CustomPacketPayload {
    public static final Type<BalanceViewPayload> TYPE = new Type<>(VoidReclaimer.id("balance_view"));
    public static final StreamCodec<ByteBuf, BalanceViewPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, BalanceViewPayload::on,
            BalanceViewPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(BalanceViewPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            BalanceSync.view(player, payload.on());
        }
    }
}
