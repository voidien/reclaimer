package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.EmptySections;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biomes;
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

    /**
     * Cave air is air to {@code hasOnlyAir}, but a left-out section comes back as plain air, so a section holding any is written: a
     * cave air block far from anything else is still cave air after a save and a load.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSectionOfCaveAirIsWrittenAndComesBackAsCaveAir(GameTestHelper helper) {
        BlockPos spot = new BlockPos(221_400, 160, 0);
        NaniteGameTests.inLoadedArea(helper, spot, 0, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ChunkAccess chunk = space.getChunk(spot);
            // On the section itself: the level ignores an air block set into a section of nothing but air.
            chunk.getSection(chunk.getSectionIndex(spot.getY())).setBlockState(spot.getX() & 15, spot.getY() & 15, spot.getZ() & 15,
                    Blocks.CAVE_AIR.defaultBlockState());
            helper.assertTrue(chunk.getSection(chunk.getSectionIndex(spot.getY())).hasOnlyAir(), "cave air should count as air");
            ChunkAccess loaded = saveAndLoad(space, chunk, ChunkSerializer.write(space, chunk));
            // From the section itself: a chunk reads plain air from a section of nothing but air, whatever it holds.
            var back = loaded.getSection(loaded.getSectionIndex(spot.getY())).getBlockState(spot.getX() & 15, spot.getY() & 15, spot.getZ() & 15);
            helper.assertTrue(back.is(Blocks.CAVE_AIR), "the cave air came back as " + back.getBlock().getDescriptionId());
            helper.succeed();
        });
    }

    /**
     * Only a save with the mark gets biomes back: one without it (an older save, or a section another mod dropped) loads as vanilla
     * loads it, with plains in the sections it wrote no biomes for.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSaveWithoutTheMarkLoadsAsVanillaLoadsIt(GameTestHelper helper) {
        BlockPos spot = new BlockPos(221_800, 80, 0);
        NaniteGameTests.inLoadedArea(helper, spot, 0, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ChunkAccess chunk = space.getChunk(spot);
            CompoundTag saved = ChunkSerializer.write(space, chunk);
            helper.assertTrue(saved.contains(EmptySections.MARK), "a deep space save should carry the mark");
            saved.remove(EmptySections.MARK);
            ChunkAccess loaded = saveAndLoad(space, chunk, saved);
            var top = loaded.getSections()[loaded.getSectionsCount() - 1].getBiomes().get(0, 0, 0);
            helper.assertTrue(top.is(Biomes.PLAINS),
                    "an unmarked save gave its top section " + top.getRegisteredName() + ", not vanilla's plains");
            helper.succeed();
        });
    }

    private static ChunkAccess saveAndLoad(ServerLevel space, ChunkAccess chunk, CompoundTag saved) {
        RegionStorageInfo info = new RegionStorageInfo(space.getServer().getWorldData().getLevelName(), space.dimension(), "chunk");
        return ChunkSerializer.read(space, space.getPoiManager(), info, chunk.getPos(), saved);
    }
}
