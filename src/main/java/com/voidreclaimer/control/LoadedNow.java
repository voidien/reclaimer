package com.voidreclaimer.control;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Reading a place only if its chunk is loaded now (the owner's answer {@code n1209n-idea-loaded-chunk-now}): {@code getChunkNow}, which
 * never loads a chunk or waits for one. {@code Level.isLoaded} and {@code hasChunkAt} also count a chunk whose ticket is up but which is
 * still loading, and a block read there holds the server thread until it is done; a write or a look from afar can be sent again and
 * again (control/CLAUDE.md). Every read of a far place in {@code control/} and {@code network/} goes through here, and
 * {@code LoadedNowLintTest} refuses {@code isLoaded} and {@code hasChunkAt} there. Either side.
 */
public final class LoadedNow {
    private LoadedNow() {}

    /** The chunk {@code pos} is in, if it is loaded now; null outside the build height or when it is not. Never loads. */
    @Nullable
    public static LevelChunk chunk(Level level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos)) {
            return null;
        }
        return level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }

    /** Whether {@code pos}'s chunk is loaded now. */
    public static boolean loaded(Level level, BlockPos pos) {
        return chunk(level, pos) != null;
    }

    /** The block entity at {@code pos} if its chunk is loaded now, never made by the read ({@code CHECK}); null otherwise. */
    @Nullable
    public static BlockEntity blockEntity(Level level, BlockPos pos) {
        LevelChunk chunk = chunk(level, pos);
        return chunk == null ? null : chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK);
    }
}
