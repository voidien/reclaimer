package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.BlockNames;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the answer to {@link AskBlockNamePayload}, the block at {@code pos} in the player's own level and its own name ({@link
 * BlockNames#name}), or none when it has none. Sent only for a block the player reaches in a loaded chunk; nothing is sent otherwise.
 *
 * @param pos  the place asked for
 * @param name the block's own name, at most {@link #NAME_CHARS} characters, or empty when it shows its block's name
 */
public record BlockNamePayload(BlockPos pos, Optional<String> name) implements CustomPacketPayload {
    public static final Type<BlockNamePayload> TYPE = new Type<>(VoidReclaimer.id("block_name"));
    /** The most characters of a name sent: a block's cap ({@link BlockNames#MAX_LENGTH}), longer names (an anvil's) cut. */
    public static final int NAME_CHARS = BlockNames.MAX_LENGTH;
    public static final StreamCodec<ByteBuf, BlockNamePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, BlockNamePayload::pos,
            ByteBufCodecs.optional(ByteBufCodecs.stringUtf8(NAME_CHARS)), BlockNamePayload::name,
            BlockNamePayload::new);

    public BlockNamePayload {
        pos = pos.immutable();
    }

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<BlockNamePayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(BlockNamePayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
