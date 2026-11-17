package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.FarScreenRow;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: the far screens list, the answer to {@link AskFarScreensPayload}, oldest machine first. */
public record FarScreenListPayload(List<FarScreenRow> rows) implements CustomPacketPayload {
    public static final Type<FarScreenListPayload> TYPE = new Type<>(VoidReclaimer.id("far_screen_list"));
    public static final StreamCodec<ByteBuf, FarScreenListPayload> STREAM_CODEC = FarScreenRow.STREAM_CODEC
            .apply(ByteBufCodecs.list(com.voidreclaimer.link.FarScreens.MOST)).map(FarScreenListPayload::new, FarScreenListPayload::rows);

    public FarScreenListPayload {
        rows = List.copyOf(rows);
    }

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<FarScreenListPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(FarScreenListPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
