package com.voidreclaimer.hull;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.world.AuxiliaryLightManager;

/** The light a block gives by what its block entity holds: its chunk keeps it, where the light engine can read it from any thread. */
final class KeptLight {
    private KeptLight() {}

    /**
     * Keeps {@code light} for the block at {@code pos}. Only in a chunk of {@code level}'s own: a schematic's level hands out the chunks of the
     * world it lies in, whose blocks at that place have a light of their own.
     */
    static void set(@Nullable Level level, BlockPos pos, int light) {
        LevelChunk chunk = level == null ? null : level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
        if (chunk != null && chunk.getLevel() == level) {
            chunk.getAuxLightManager(pos).setLightAt(pos, light);
        }
    }

    static int at(BlockGetter level, BlockPos pos) {
        AuxiliaryLightManager lights = level.getAuxLightManager(pos);
        return lights == null ? 0 : lights.getLightAt(pos);
    }
}
