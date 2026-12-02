package com.voidreclaimer.space.hold;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * The chunks a box of blocks lies in, each looked up once, for {@link Holds#parts} (n1201e-perf-held-client-tick): a parked big body's
 * sweep read some 2,000 blocks, each through {@code Level.getBlockState}, which looks its chunk up again for every block (on the client
 * through Sable's lookup of its plots), and most of a sweep's time went there. A block here is read as {@code Level.getBlockState} reads
 * one within the build height: from the chunk {@code Level.getChunk} gives (which loads it where that would), by
 * {@code LevelChunk.getBlockState}, which reads every block of a section that holds only air as air; so such a section is passed over
 * whole. A debug world's blocks are not its sections' (vanilla's {@code LevelChunk.getBlockState}): there no section is said to be air.
 * Good for the moment it is made, on the level's own thread; the box's y is within the build height.
 */
final class BlockSections {
    private final int cx0;
    private final int sy0;
    private final int cz0;
    private final int sections;
    private final int columns;
    private final LevelChunk[] chunks;
    private final boolean[] air;

    private BlockSections(int cx0, int sy0, int cz0, int sections, int columns, LevelChunk[] chunks, boolean[] air) {
        this.cx0 = cx0;
        this.sy0 = sy0;
        this.cz0 = cz0;
        this.sections = sections;
        this.columns = columns;
        this.chunks = chunks;
        this.air = air;
    }

    /** The chunks of the blocks from {@code (x0, y0, z0)} to {@code (x1, y1, z1)}, each corner within; not empty, its y in the build height. */
    static BlockSections of(Level level, int x0, int y0, int z0, int x1, int y1, int z1) {
        int cx0 = SectionPos.blockToSectionCoord(x0), cx1 = SectionPos.blockToSectionCoord(x1);
        int sy0 = SectionPos.blockToSectionCoord(y0), sy1 = SectionPos.blockToSectionCoord(y1);
        int cz0 = SectionPos.blockToSectionCoord(z0), cz1 = SectionPos.blockToSectionCoord(z1);
        int sections = sy1 - sy0 + 1;
        int columns = cz1 - cz0 + 1;
        LevelChunk[] chunks = new LevelChunk[(cx1 - cx0 + 1) * columns];
        boolean[] air = new boolean[chunks.length * sections];
        boolean debug = level.isDebug();
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                LevelChunk chunk = level.getChunk(cx, cz);
                chunks[(cx - cx0) * columns + (cz - cz0)] = chunk;
                for (int sy = sy0; sy <= sy1; sy++) {
                    air[((cx - cx0) * sections + (sy - sy0)) * columns + (cz - cz0)] =
                            !debug && chunk.getSection(chunk.getSectionIndexFromSectionY(sy)).hasOnlyAir();
                }
            }
        }
        return new BlockSections(cx0, sy0, cz0, sections, columns, chunks, air);
    }

    /** Whether the block at {@code (x, y, z)}, within the box, lies in a section that holds only air: it reads as air. */
    boolean air(int x, int y, int z) {
        int cx = SectionPos.blockToSectionCoord(x) - cx0;
        int sy = SectionPos.blockToSectionCoord(y) - sy0;
        int cz = SectionPos.blockToSectionCoord(z) - cz0;
        return air[(cx * sections + sy) * columns + cz];
    }

    /** The block at {@code pos}, within the box, as {@code Level.getBlockState} reads it. */
    BlockState state(BlockPos pos) {
        int cx = SectionPos.blockToSectionCoord(pos.getX()) - cx0;
        int cz = SectionPos.blockToSectionCoord(pos.getZ()) - cz0;
        return chunks[cx * columns + cz].getBlockState(pos);
    }
}
