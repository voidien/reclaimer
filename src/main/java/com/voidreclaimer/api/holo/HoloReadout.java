package com.voidreclaimer.api.holo;

import java.util.List;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * One kind of built-in readout a Holo Projector can show, registered in {@code void_reclaimer:holo_readout}. The sampler
 * reads the world into a plain snapshot on the server; the formatter turns the snapshot into lines and touches nothing
 * else, so it can be tested alone. Lines past the projector's caps are cut off.
 *
 * <p>A block can name the kind that reads it in the block data map {@link #BLOCK_MAP_ID} ({@code void_reclaimer:readout}, block to
 * readout id), which the Control Panel's rows and the Create Display Link source read through {@link Sampler#sampleBlock}.
 *
 * @param <S> the snapshot
 */
public record HoloReadout<S>(Sampler<S> sampler, Function<S, List<String>> formatter) {
    /** The block data map naming the readout kind that reads a block: {@code data/<ns>/data_maps/block/readout.json}, block to readout id. */
    public static final ResourceLocation BLOCK_MAP_ID = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "readout");

    /** Reads the world around a projector. */
    @FunctionalInterface
    public interface Sampler<S> {
        /** The snapshot for the projector at {@code pos}, or null when there is nothing to read. */
        @Nullable
        S sample(Level level, BlockPos pos);

        /**
         * The snapshot of the block at {@code pos} itself, for a block the {@link #BLOCK_MAP_ID} data map gives this kind (a Control
         * Panel row, a Display Link): null when that block has nothing to read. By default this is {@link #sample} at the block's
         * position, which reads around the block: the block itself when it is of this kind, and otherwise whatever this kind finds
         * nearest, a neighbour. A kind that searches for its block overrides this to read {@code pos} alone. Only the chunk of
         * {@code pos} is sure to be loaded when this is called: an implementation must not load any other (read a neighbour's
         * chunk with {@code getChunkNow}, never with {@code getBlockState} on a chunk that may not be there).
         */
        @Nullable
        default S sampleBlock(Level level, BlockPos pos) {
            return sample(level, pos);
        }
    }

    /** The lines to show now: none when there is nothing to read. */
    public List<String> lines(Level level, BlockPos pos) {
        S snapshot = sampler.sample(level, pos);
        return snapshot == null ? List.of() : formatter.apply(snapshot);
    }
}
