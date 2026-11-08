package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Deep space chunk saves leave out empty sections, and a load gives back the chunk that was saved ({@code space/EmptySections}). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EmptySectionGameTests {
    private EmptySectionGameTests() {}

    /**
     * Only the sections with blocks are written, and the chunk read back has the same blocks and biomes in every section: a left-out
     * section that came back as plains would be a different chunk. Any asteroid in the chunk only adds sections to the count.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDeepSpaceSaveLeavesOutEmptySectionsAndLoadsTheSameChunk(GameTestHelper helper) {
        BlockPos spot = new BlockPos(221_000, 80, 0);
        NaniteGameTests.inLoadedArea(helper, spot, 0, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlockAndUpdate(spot, Blocks.STONE.defaultBlockState());
            ChunkAccess chunk = space.getChunk(spot);
            LevelChunkSection[] sections = chunk.getSections();
            int withBlocks = 0;
            for (LevelChunkSection section : sections) {
                if (!section.hasOnlyAir()) {
                    withBlocks++;
                }
            }
            CompoundTag saved = ChunkSerializer.write(space, chunk);
            ListTag written = saved.getList("sections", Tag.TAG_COMPOUND);
            int writtenBlocks = 0;
            for (int i = 0; i < written.size(); i++) {
                if (written.getCompound(i).contains("block_states", Tag.TAG_COMPOUND)) {
                    writtenBlocks++;
                }
            }
            helper.assertTrue(withBlocks >= 1 && writtenBlocks == withBlocks,
                    "the save wrote " + writtenBlocks + " sections of blocks for " + withBlocks + " with blocks");

            RegionStorageInfo info = new RegionStorageInfo(space.getServer().getWorldData().getLevelName(), space.dimension(), "chunk");
            ChunkAccess loaded = ChunkSerializer.read(space, space.getPoiManager(), info, chunk.getPos(), saved);
            helper.assertTrue(loaded.getBlockState(spot).is(Blocks.STONE), "the loaded chunk lost the stone");
            LevelChunkSection[] back = loaded.getSections();
            for (int index = 0; index < sections.length; index++) {
                helper.assertTrue(back[index].hasOnlyAir() == sections[index].hasOnlyAir(), "section " + index + " changed its blocks");
                for (int q = 0; q < 4; q++) {
                    helper.assertTrue(back[index].getBiomes().get(q, q, q).equals(sections[index].getBiomes().get(q, q, q)),
                            "section " + index + " came back as " + back[index].getBiomes().get(q, q, q).getRegisteredName());
                }
            }
            helper.succeed();
        });
    }
}
