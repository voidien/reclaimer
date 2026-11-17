package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.FarMenus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: show me my far screens list (far machine screens, PR 3). The answer is a {@link FarScreenListPayload} with every row
 * as {@link FarMenus#rows} reads it now; the list's own player only, so it tells nothing of anyone else's.
 */
public record AskFarScreensPayload() implements CustomPacketPayload {
    public static final Type<AskFarScreensPayload> TYPE = new Type<>(VoidReclaimer.id("ask_far_screens"));
    public static final StreamCodec<ByteBuf, AskFarScreensPayload> STREAM_CODEC = StreamCodec.unit(new AskFarScreensPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(AskFarScreensPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && !player.isSpectator()) {
            PacketDistributor.sendToPlayer(player, new FarScreenListPayload(FarMenus.rows(player)));
        }
    }
}
