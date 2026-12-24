package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to whoever sits at a Crew Station, or at a Helm whose controls are not simply theirs: who has the controls. Sent when it changes
 * and now and then. The pilot of a vessel with no crew is never sent one.
 *
 * @param chair    the chair of the one it is sent to: it says nothing of another chair
 * @param helm     the Helm the chair works with, or empty for a Crew Station on a vessel with none
 * @param flies    whether the one it is sent to flies
 * @param flier    the name of the one who flies, or {@code ""}
 * @param computer whether a computer flies
 * @param dampener whether the dampener of whatever flies or holds the vessel is on
 * @param rcsLock  whether its RCS lock is on
 */
public record CrewControlsPayload(BlockPos chair, Optional<BlockPos> helm, boolean flies, String flier, boolean computer, boolean dampener,
                                  boolean rcsLock) implements CustomPacketPayload {
    public static final Type<CrewControlsPayload> TYPE = new Type<>(VoidReclaimer.id("crew_controls"));
    public static final StreamCodec<ByteBuf, CrewControlsPayload> STREAM_CODEC = StreamCodec.of((buffer, payload) -> {
        BlockPos.STREAM_CODEC.encode(buffer, payload.chair);
        ByteBufCodecs.optional(BlockPos.STREAM_CODEC).encode(buffer, payload.helm);
        ByteBufCodecs.STRING_UTF8.encode(buffer, payload.flier);
        buffer.writeByte((payload.flies ? 1 : 0) | (payload.computer ? 2 : 0) | (payload.dampener ? 4 : 0) | (payload.rcsLock ? 8 : 0));
    }, buffer -> {
        BlockPos chair = BlockPos.STREAM_CODEC.decode(buffer);
        Optional<BlockPos> helm = ByteBufCodecs.optional(BlockPos.STREAM_CODEC).decode(buffer);
        String flier = ByteBufCodecs.STRING_UTF8.decode(buffer);
        int flags = buffer.readByte();
        return new CrewControlsPayload(chair, helm, (flags & 1) != 0, flier, (flags & 2) != 0, (flags & 4) != 0, (flags & 8) != 0);
    });

    /** Client-side receiver, installed by the client entrypoint. */
    public static volatile Consumer<CrewControlsPayload> clientHandler = payload -> {};

    /** What the sitter of a Crew Station with no Helm to work with is told. */
    public static CrewControlsPayload seatOnly(BlockPos chair) {
        return new CrewControlsPayload(chair, Optional.empty(), false, "", false, false, false);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(CrewControlsPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
