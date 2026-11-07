package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the outline of a station's preview (UI 6.1), what a sneak-use on its heart would gather or where it would land, and
 * the blocks that stop it. All in world coordinates. A hull too big to send whole sends only its bounds; {@link #CLEAR} takes the outline
 * away.
 *
 * @param setDown  whether it previews setting a station down, rather than assembling one
 * @param min      the lowest corner of the bounds, in blocks
 * @param max      the highest corner of the bounds, in blocks, the cell itself included
 * @param cells    every cell, or none when there are more than {@link #MAX_CELLS}
 * @param problems the cells in the way, or where the count stopped; at most {@link #MAX_PROBLEMS}
 */
public record StationPreviewPayload(boolean setDown, BlockPos min, BlockPos max, List<BlockPos> cells, List<BlockPos> problems)
        implements CustomPacketPayload {
    public static final Type<StationPreviewPayload> TYPE = new Type<>(VoidReclaimer.id("station_preview"));
    /** The most cells one preview sends: 8 bytes each, half of a packet's megabyte. */
    public static final int MAX_CELLS = 65_536;
    /** The most problem cells one preview sends. */
    public static final int MAX_PROBLEMS = 4_096;
    /** No preview: the outline goes. */
    public static final StationPreviewPayload CLEAR = new StationPreviewPayload(false, BlockPos.ZERO, BlockPos.ZERO, List.of(), List.of());

    public static final StreamCodec<ByteBuf, StationPreviewPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, StationPreviewPayload::setDown,
            BlockPos.STREAM_CODEC, StationPreviewPayload::min,
            BlockPos.STREAM_CODEC, StationPreviewPayload::max,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_CELLS)), StationPreviewPayload::cells,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_PROBLEMS)), StationPreviewPayload::problems,
            StationPreviewPayload::new);

    public StationPreviewPayload {
        cells = List.copyOf(cells);
        problems = List.copyOf(problems);
    }

    /** The preview of {@code cells} and {@code problems}, cut to what one packet carries. */
    public static StationPreviewPayload of(boolean setDown, List<BlockPos> cells, List<BlockPos> problems) {
        if (cells.isEmpty() && problems.isEmpty()) {
            return CLEAR;
        }
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (List<BlockPos> list : List.of(cells, problems)) {
            for (BlockPos pos : list) {
                minX = Math.min(minX, pos.getX());
                minY = Math.min(minY, pos.getY());
                minZ = Math.min(minZ, pos.getZ());
                maxX = Math.max(maxX, pos.getX());
                maxY = Math.max(maxY, pos.getY());
                maxZ = Math.max(maxZ, pos.getZ());
            }
        }
        return new StationPreviewPayload(setDown, new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ),
                cells.size() > MAX_CELLS ? List.of() : cells,
                problems.size() > MAX_PROBLEMS ? problems.subList(0, MAX_PROBLEMS) : problems);
    }

    /** Whether this takes the outline away: no cells, no problems and no bounds (a hull too big to send keeps its bounds). */
    public boolean clears() {
        return cells.isEmpty() && problems.isEmpty() && min.equals(BlockPos.ZERO) && max.equals(BlockPos.ZERO);
    }

    /** Client-side receiver, installed by the client entrypoint, so this common class stays loadable on a dedicated server. */
    public static volatile Consumer<StationPreviewPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(StationPreviewPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
