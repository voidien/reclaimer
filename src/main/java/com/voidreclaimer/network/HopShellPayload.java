package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.HopPicker;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: a shell was picked in the hop picker, from inside a shell. */
public record HopShellPayload(UUID shell) implements CustomPacketPayload {
    public static final Type<HopShellPayload> TYPE = new Type<>(VoidReclaimer.id("hop_shell"));
    public static final StreamCodec<ByteBuf, HopShellPayload> STREAM_CODEC = UUIDUtil.STREAM_CODEC.map(HopShellPayload::new, HopShellPayload::shell);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(HopShellPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            HopPicker.pick(player, payload.shell());
        }
    }
}
