package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: a vessel's ghosts as they stand (block wear PR 6b, {@code blockwear/GhostSync}): each place in the vessel's own blocks
 * and the block that was there, for the client to draw see-through. Sent to a player near the vessel when they change, and empty when the
 * player has gone out of reach or the vessel has none left, so the client forgets them. At most {@link #MOST} places: a crafted packet
 * can't make the client draw more.
 */
public record GhostsPayload(UUID vessel, List<BlockPos> places, List<BlockState> states) implements CustomPacketPayload {
    public static final Type<GhostsPayload> TYPE = new Type<>(VoidReclaimer.id("ghosts"));
    /** The most places one payload carries: the config's own top (65,536) is the most a vessel can keep. */
    public static final int MOST = 65_536;
    public static final StreamCodec<ByteBuf, GhostsPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, GhostsPayload::vessel,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MOST)), GhostsPayload::places,
            ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY).apply(ByteBufCodecs.list(MOST)), GhostsPayload::states,
            GhostsPayload::new);

    /** On the client, the renderer that keeps them ({@code client/render/WearGhostRenderer}); nothing on a server. */
    public static volatile Consumer<GhostsPayload> clientHandler = payload -> {};

    public GhostsPayload {
        places = List.copyOf(places);
        states = List.copyOf(states);
        if (places.size() != states.size()) {
            throw new IllegalArgumentException("ghosts: " + places.size() + " places and " + states.size() + " blocks");
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(GhostsPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
