package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.asteroid.AsteroidField;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.perf.TickCostBench;
import com.voidreclaimer.mixin.LevelChunkSectionAccessor;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.Relics;
import com.voidreclaimer.space.EmptySections;
import com.voidreclaimer.space.SpawnHandler;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.zip.DeflaterOutputStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.phys.Vec3;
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
        TestAreas.inLoadedArea(helper, spot, 0, () -> {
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
        TestAreas.inLoadedArea(helper, spot, 0, () -> {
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
        TestAreas.inLoadedArea(helper, spot, 0, () -> {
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

    /**
     * A deep space chunk saved before its biomes (at {@code structure_starts}, as a chunk only looked at while its neighbours loaded
     * is saved when it unloads) writes none of its empty sections, though each still holds the plains a new section starts with; a
     * section with a block in it is still written. The save is put in the level's chunk storage, where the real load reads it, and the
     * chunk is then loaded on to full status: it is the chunk the generator makes there from nothing, block for block, with deep space's
     * biome in every section. The chunk made from nothing is built by the generator's own steps (biomes, then the blocks with the
     * asteroids), as a GameTest has only one deep space to load the same place in twice. The chunk is the one at the middle of an
     * asteroid the field puts near X 229,000, so the blocks compared are not all air; one with a wreck near it is passed over, since
     * wrecks are placed in a later step. The chunk must come from this run's save, not from the generator or a save an earlier run
     * left on the disk: the save's inhabited time, the clock's time when this run saved it, says it did.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aChunkSavedBeforeItsBiomesWritesNoEmptySectionsAndGrowsIntoTheSameChunk(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ChunkGenerator generator = space.getChunkSource().getGenerator();
        Holder<Biome> deepSpace = EmptySections.leftOutBiome(space);
        helper.assertTrue(deepSpace != null, "deep space's saves should leave empty sections out");
        ChunkPos pos = null;
        ProtoChunk fresh = null;
        for (ChunkPos candidate : asteroidMiddles(space)) {
            // Held in memory at any status (another test's generation ring, say), it would grow from there and not from the save.
            if (nearAWreck(space, candidate) || space.getChunkSource().getChunk(candidate.x, candidate.z, ChunkStatus.EMPTY, false) != null) {
                continue;
            }
            ProtoChunk made = madeFromNothing(space, generator, candidate);
            if (hasBlocks(made)) {
                pos = candidate;
                fresh = made;
                break;
            }
        }
        helper.assertTrue(pos != null, "no asteroid near X 229,000 has a chunk of rock with no wreck near it");
        // The clock, not the game time: a GameTest run ends without saving the level, so each run starts at the same game time.
        long stamp = System.currentTimeMillis();

        ProtoChunk withStone = beforeBiomes(space, generator, pos);
        withStone.getSections()[100].setBlockState(1, 2, 3, Blocks.STONE.defaultBlockState());
        int stoneWritten = written(ChunkSerializer.write(space, withStone), "block_states");
        helper.assertTrue(stoneWritten == 1, "a chunk before its biomes with one stone wrote " + stoneWritten + " sections, not 1");

        ProtoChunk early = beforeBiomes(space, generator, pos);
        early.setInhabitedTime(stamp);
        CompoundTag saved = ChunkSerializer.write(space, early);
        helper.assertTrue("minecraft:structure_starts".equals(saved.getString("Status")), "the save's status is " + saved.getString("Status"));
        int sections = written(saved, "block_states");
        int biomes = written(saved, "biomes");
        helper.assertTrue(sections == 0 && biomes == 0, "a chunk saved before its biomes wrote " + sections + " sections of blocks and "
                + biomes + " of biomes, not 0 of " + early.getSectionsCount());
        helper.assertTrue(saved.contains(EmptySections.MARK), "a deep space save should carry the mark");

        ChunkAccess back = saveAndLoad(space, early, saved);
        for (int index = 0; index < back.getSectionsCount(); index++) {
            LevelChunkSection section = back.getSections()[index];
            helper.assertTrue(section.hasOnlyAir(), "section " + index + " came back with blocks");
            var biome = section.getBiomes().get(0, 0, 0);
            helper.assertTrue(biome.equals(deepSpace), "section " + index + " came back as " + biome.getRegisteredName());
        }

        // Into the level's own storage: the load below reads a store still waiting for the disk first.
        space.getChunkSource().chunkMap.write(pos, saved);
        ChunkPos at = pos;
        ProtoChunk expected = fresh;
        BlockPos spot = new BlockPos(at.getMinBlockX(), space.getMaxBuildHeight() - 1, at.getMinBlockZ());
        helper.assertTrue(expected.getBlockState(spot).isAir(), "the spot the test clears holds a block made from nothing");
        TestAreas.inLoadedArea(helper, spot, 0, () -> {
            LevelChunk chunk = space.getChunk(at.x, at.z);
            helper.assertTrue(chunk.getInhabitedTime() >= stamp,
                    "the chunk at " + at + " was not loaded from the save (inhabited time " + chunk.getInhabitedTime() + ")");
            for (int index = 0; index < chunk.getSectionsCount(); index++) {
                LevelChunkSection grown = chunk.getSections()[index];
                LevelChunkSection made = expected.getSections()[index];
                helper.assertTrue(!grown.getBiomes().maybeHas(held -> !held.equals(deepSpace)),
                        "section " + index + " of the grown chunk holds a biome other than deep space");
                helper.assertTrue(!made.getBiomes().maybeHas(held -> !held.equals(deepSpace)),
                        "section " + index + " of the chunk made from nothing holds a biome other than deep space");
                if (grown.hasOnlyAir() && made.hasOnlyAir()) {
                    continue;
                }
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            BlockState got = grown.getBlockState(x, y, z);
                            BlockState want = made.getBlockState(x, y, z);
                            helper.assertTrue(got == want, "section " + index + " at " + x + " " + y + " " + z + " grew "
                                    + got + " where the chunk made from nothing has " + want);
                        }
                    }
                }
            }
            helper.succeed();
        });
    }

    /**
     * The rest is written as before: a full deep space chunk writes an empty section that holds a biome other than deep space's, and
     * a chunk before its biomes in a level whose saves leave nothing out (the overworld here) writes every section. And the status
     * boundary: a deep space chunk at {@code structure_references} (the last status before the biomes) writes no empty section, one at
     * {@code biomes} itself writes its empty section of plains.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFullChunkAndAnotherLevelsEarlyChunkWriteTheirSectionsAsBefore(GameTestHelper helper) {
        BlockPos spot = new BlockPos(229_800, 80, 0);
        TestAreas.inLoadedArea(helper, spot, 0, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ChunkAccess chunk = space.getChunk(spot);
            int top = chunk.getSectionsCount() - 1;
            LevelChunkSection section = chunk.getSections()[top];
            helper.assertTrue(chunk.getPersistedStatus() == ChunkStatus.FULL && section.hasOnlyAir(), "the top section should be empty air");
            var registry = space.registryAccess().registryOrThrow(Registries.BIOME);
            var held = section.getBiomes();
            ((LevelChunkSectionAccessor) section).void_reclaimer$setBiomes(new PalettedContainer<>(registry.asHolderIdMap(),
                    registry.getHolderOrThrow(Biomes.PLAINS), PalettedContainer.Strategy.SECTION_BIOMES));
            CompoundTag saved;
            try {
                saved = ChunkSerializer.write(space, chunk);
            } finally {
                ((LevelChunkSectionAccessor) section).void_reclaimer$setBiomes(held);
            }
            ListTag list = saved.getList("sections", Tag.TAG_COMPOUND);
            boolean topWritten = false;
            for (int i = 0; i < list.size(); i++) {
                CompoundTag one = list.getCompound(i);
                topWritten |= one.getByte("Y") == chunk.getSectionYFromSectionIndex(top) && one.contains("biomes", Tag.TAG_COMPOUND);
            }
            helper.assertTrue(topWritten, "a full chunk left out an empty section of plains");
            int blocks = written(saved, "block_states");
            helper.assertTrue(blocks < chunk.getSectionsCount() / 2, "a full chunk wrote " + blocks + " sections; the empty ones of deep "
                    + "space should still be left out");

            ServerLevel overworld = helper.getLevel();
            ProtoChunk early = new ProtoChunk(new ChunkPos(229_800 >> 4, 40), UpgradeData.EMPTY, overworld,
                    overworld.registryAccess().registryOrThrow(Registries.BIOME), null);
            early.setPersistedStatus(ChunkStatus.STRUCTURE_STARTS);
            int all = written(ChunkSerializer.write(overworld, early), "block_states");
            helper.assertTrue(all == early.getSectionsCount(), "an overworld chunk before its biomes wrote " + all + " sections, not all "
                    + early.getSectionsCount());

            // The boundary: structure_references is still before the biomes and writes nothing; at biomes itself an empty section
            // that holds a biome other than deep space's is written, as the biomes are set by then.
            ChunkGenerator generator = space.getChunkSource().getGenerator();
            ChunkPos near = new ChunkPos(229_800 >> 4, 41);
            ProtoChunk references = beforeBiomes(space, generator, near);
            references.setPersistedStatus(ChunkStatus.STRUCTURE_REFERENCES);
            int referencesWritten = written(ChunkSerializer.write(space, references), "block_states");
            helper.assertTrue(referencesWritten == 0, "a deep space chunk at structure_references wrote " + referencesWritten
                    + " sections, not 0");
            ProtoChunk atBiomes = beforeBiomes(space, generator, near);
            generator.createBiomes(space.getChunkSource().randomState(), Blender.empty(), space.structureManager(), atBiomes).join();
            atBiomes.setPersistedStatus(ChunkStatus.BIOMES);
            int plainsAt = atBiomes.getSectionsCount() - 1;
            ((LevelChunkSectionAccessor) atBiomes.getSections()[plainsAt]).void_reclaimer$setBiomes(new PalettedContainer<>(
                    registry.asHolderIdMap(), registry.getHolderOrThrow(Biomes.PLAINS), PalettedContainer.Strategy.SECTION_BIOMES));
            ListTag atBiomesList = ChunkSerializer.write(space, atBiomes).getList("sections", Tag.TAG_COMPOUND);
            int plainsY = atBiomes.getSectionYFromSectionIndex(plainsAt);
            int atBiomesWritten = 0;
            boolean plainsWritten = false;
            for (int i = 0; i < atBiomesList.size(); i++) {
                CompoundTag one = atBiomesList.getCompound(i);
                if (one.contains("block_states", Tag.TAG_COMPOUND)) {
                    atBiomesWritten++;
                    plainsWritten |= one.getByte("Y") == plainsY && one.contains("biomes", Tag.TAG_COMPOUND);
                }
            }
            helper.assertTrue(plainsWritten && atBiomesWritten == 1, "a deep space chunk at biomes wrote " + atBiomesWritten
                    + " sections and " + (plainsWritten ? "" : "not ") + "its empty one of plains; it should write only that one");
            helper.succeed();
        });
    }

    /**
     * What a save of a deep space chunk before its biomes costs, as the server thread pays it when such a chunk unloads: the same
     * chunk at {@code structure_starts} (written now with no sections) and at {@code biomes} with the plains a new chunk holds (every
     * empty section written, as a {@code structure_starts} chunk was before), in alternating rounds of {@value #BENCH_WRITES} writes
     * after a warm-up, with each save's size as the region file stores it (deflated). Logged as {@code BENCH proto chunk save:} lines
     * in {@code build/gametest-main.log}. Runs only when named: {@code tools/gametest.sh main aChunkSavedBeforeItsBiomesWriteBench}.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "bench_empty_sections")
    public static void aChunkSavedBeforeItsBiomesWriteBench(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ChunkGenerator generator = space.getChunkSource().getGenerator();
        ChunkPos pos = new ChunkPos(230_000 >> 4, 0);
        ProtoChunk early = beforeBiomes(space, generator, pos);
        ProtoChunk asBefore = beforeBiomes(space, generator, pos);
        asBefore.setPersistedStatus(ChunkStatus.BIOMES);
        for (int i = 0; i < BENCH_WRITES; i++) {
            ChunkSerializer.write(space, early);
            ChunkSerializer.write(space, asBefore);
        }
        double[] now = new double[ROUNDS];
        double[] before = new double[ROUNDS];
        for (int round = 0; round < ROUNDS; round++) {
            now[round] = msPerWrite(space, early);
            before[round] = msPerWrite(space, asBefore);
        }
        CompoundTag nowTag = ChunkSerializer.write(space, early);
        CompoundTag beforeTag = ChunkSerializer.write(space, asBefore);
        TickCostBench.log("proto chunk save", String.format(Locale.ROOT,
                "structure_starts now: %s ms a write, %d sections, %d B on disk, %d B raw; with every empty section written: %s ms a write, "
                        + "%d sections, %d B on disk, %d B raw (%d rounds of %d writes, alternating)",
                spread(now), written(nowTag, "block_states"), deflated(nowTag), raw(nowTag),
                spread(before), written(beforeTag, "block_states"), deflated(beforeTag), raw(beforeTag), ROUNDS, BENCH_WRITES));
        helper.succeed();
    }

    private static final int BENCH_WRITES = 500;
    private static final int ROUNDS = 8;

    private static double msPerWrite(ServerLevel space, ChunkAccess chunk) {
        long started = System.nanoTime();
        for (int i = 0; i < BENCH_WRITES; i++) {
            ChunkSerializer.write(space, chunk);
        }
        return (System.nanoTime() - started) / 1.0E6 / BENCH_WRITES;
    }

    /** The rounds' mean, least and most, in milliseconds. */
    private static String spread(double[] rounds) {
        double total = 0.0;
        double least = Double.MAX_VALUE;
        double most = 0.0;
        for (double ms : rounds) {
            total += ms;
            least = Math.min(least, ms);
            most = Math.max(most, ms);
        }
        return String.format(Locale.ROOT, "%.4f (%.4f to %.4f)", total / rounds.length, least, most);
    }

    private static int deflated(CompoundTag tag) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(new DeflaterOutputStream(bytes))) {
            NbtIo.write(tag, out);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return bytes.size();
    }

    private static int raw(CompoundTag tag) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            NbtIo.write(tag, out);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return bytes.size();
    }

    /** A deep space chunk as the generator leaves it at {@code structure_starts}: its structures started (deep space has none), no blocks. */
    private static ProtoChunk beforeBiomes(ServerLevel space, ChunkGenerator generator, ChunkPos pos) {
        ProtoChunk chunk = new ProtoChunk(pos, UpgradeData.EMPTY, space, space.registryAccess().registryOrThrow(Registries.BIOME), null);
        generator.createStructures(space.registryAccess(), space.getChunkSource().getGeneratorState(), space.structureManager(), chunk,
                space.getStructureManager());
        chunk.setPersistedStatus(ChunkStatus.STRUCTURE_STARTS);
        return chunk;
    }

    /** The chunk the generator makes at {@code pos} from nothing, never saved: its biomes, then its blocks with the asteroids. */
    private static ProtoChunk madeFromNothing(ServerLevel space, ChunkGenerator generator, ChunkPos pos) {
        ProtoChunk chunk = beforeBiomes(space, generator, pos);
        var random = space.getChunkSource().randomState();
        generator.createBiomes(random, Blender.empty(), space.structureManager(), chunk).join();
        generator.fillFromNoise(Blender.empty(), random, space.structureManager(), chunk).join();
        return chunk;
    }

    /**
     * The chunks at the middles of the asteroids the field puts with their middles between X 228,800 and 229,500 and Z 1,024 to 13,312
     * (clear of the other tests of this class, and of each other test's spot), nearest Z first.
     */
    private static List<ChunkPos> asteroidMiddles(ServerLevel space) {
        AsteroidField field = new AsteroidField(space.getSeed(), SpawnHandler.spawnPosition(), AsteroidChunkGenerator.SPAWN_CLEARANCE);
        List<ChunkPos> middles = new ArrayList<>();
        int cx = Math.floorDiv(229_000, AsteroidField.CELL);
        for (int cz = 1; cz <= 12; cz++) {
            for (int cy = -2; cy <= 1; cy++) {
                for (AsteroidBody body : field.bodiesIn(cx, cy, cz)) {
                    Vec3 middle = body.center();
                    if (middle.x >= 228_800 && middle.x <= 229_500 && middle.z >= 1_024) {
                        middles.add(new ChunkPos(BlockPos.containing(middle)));
                    }
                }
            }
        }
        middles.sort(Comparator.comparingInt(chunk -> chunk.z));
        return middles;
    }

    private static boolean hasBlocks(ChunkAccess chunk) {
        for (LevelChunkSection section : chunk.getSections()) {
            if (!section.hasOnlyAir()) {
                return true;
            }
        }
        return false;
    }

    /** Whether a wreck may be placed in this chunk ({@code Relics.place} reaches 190 blocks from a wreck's spot). */
    private static boolean nearAWreck(ServerLevel space, ChunkPos pos) {
        RelicField field = Relics.fieldOf(space);
        if (field == null) {
            return false;
        }
        RelicField.Spot spot = field.in(field.regionOf(pos.getMinBlockX()), field.regionOf(pos.getMinBlockZ()));
        return spot != null && Math.abs(spot.at().getX() - pos.getMiddleBlockX()) <= 208 && Math.abs(spot.at().getZ() - pos.getMiddleBlockZ()) <= 208;
    }

    /** How many sections of the save hold this key. */
    private static int written(CompoundTag saved, String key) {
        ListTag list = saved.getList("sections", Tag.TAG_COMPOUND);
        int count = 0;
        for (int i = 0; i < list.size(); i++) {
            if (list.getCompound(i).contains(key, Tag.TAG_COMPOUND)) {
                count++;
            }
        }
        return count;
    }

    private static ChunkAccess saveAndLoad(ServerLevel space, ChunkAccess chunk, CompoundTag saved) {
        RegionStorageInfo info = new RegionStorageInfo(space.getServer().getWorldData().getLevelName(), space.dimension(), "chunk");
        return ChunkSerializer.read(space, space.getPoiManager(), info, chunk.getPos(), saved);
    }
}
