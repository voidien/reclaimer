package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.ShellRow;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: opens the picker, at the seat at {@code seat}, or for the seat the body carries if there is none; with {@code hop}, from
 * inside a shell, where a pick is a hop ({@link com.voidreclaimer.link.HopPicker}).
 */
public record ShellListPayload(Optional<BlockPos> seat, List<ShellRow> rows, boolean hop) implements CustomPacketPayload {
    public static final Type<ShellListPayload> TYPE = new Type<>(VoidReclaimer.id("shell_list"));
    public static final StreamCodec<ByteBuf, ShellListPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), ShellListPayload::seat,
            ShellRow.STREAM_CODEC.apply(ByteBufCodecs.list()), ShellListPayload::rows,
            ByteBufCodecs.BOOL, ShellListPayload::hop,
            ShellListPayload::new);

    /** The picker at a seat, or the body's own. */
    public ShellListPayload(Optional<BlockPos> seat, List<ShellRow> rows) {
        this(seat, rows, false);
    }

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<ShellListPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(ShellListPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
