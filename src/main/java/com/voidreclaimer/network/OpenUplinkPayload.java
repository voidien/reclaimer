package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.BodyUplink;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: the Uplink key was pressed. */
public record OpenUplinkPayload() implements CustomPacketPayload {
    public static final Type<OpenUplinkPayload> TYPE = new Type<>(VoidReclaimer.id("open_uplink"));
    public static final StreamCodec<ByteBuf, OpenUplinkPayload> STREAM_CODEC = StreamCodec.unit(new OpenUplinkPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(OpenUplinkPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            BodyUplink.showPicker(player);
        }
    }
}
