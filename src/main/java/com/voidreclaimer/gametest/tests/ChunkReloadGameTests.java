package com.voidreclaimer.gametest.tests;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.GameTestFilter;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.VesselReloads;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A world chunk unloaded and loaded again within one test keeps its blocks, on a run that skips chunk saves too, once the test names it
 * with {@link GameTestFilter#keepSaving} as {@link VesselReloads} does (the known issue gametest-reload-world-chunk, fixed 2026-12-19: a
 * Repair Bay's chunk came back newly made, as a skip-saves run wrote no chunk). Once with world blocks alone, once with a vessel lying in
 * the same chunk, which Sable unloads with it, once in the Overworld. Each its own batch, as it lets go of every forced chunk near it.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ChunkReloadGameTests {
    private ChunkReloadGameTests() {}

    private static final BlockPos ALONE = new BlockPos(1_552_000, 120, 8);
    private static final BlockPos BESIDE = new BlockPos(1_552_000, 120, 200);
    private static final String NAME = "vr_test_chunk_reload";

    /**
     * A stone block and a chest of diamonds and emeralds, alone in their chunk, are there again after the chunk unloads and loads. The counts
     * are random: the test world is kept between runs, so a chunk an earlier run saved could pass a run that saves nothing, and the game
     * time can't tell runs apart (a run that saves nothing starts each time from the same saved time).
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "chunk_reload_alone")
    public static void aWorldChunkKeepsItsBlocksThroughAReload(GameTestHelper helper) {
        reload(helper, ALONE, false);
    }

    /** The same with a vessel lying in the chunk, which Sable unloads and loads with it. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "chunk_reload_vessel")
    public static void aWorldChunkWithAVesselKeepsItsBlocksThroughAReload(GameTestHelper helper) {
        reload(helper, BESIDE, true);
    }

    /** The same in the Overworld (the GameTest level), with no vessel: tells a harness quirk from a loss in deep space alone. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "chunk_reload_overworld")
    public static void anOverworldChunkKeepsItsBlocksThroughAReload(GameTestHelper helper) {
        reload(helper, helper.getLevel(), ALONE, false);
    }

    private static void reload(GameTestHelper helper, BlockPos at, boolean withVessel) {
        reload(helper, TestPlayers.deepSpace(helper), at, withVessel);
    }

    private static void reload(GameTestHelper helper, ServerLevel space, BlockPos at, boolean withVessel) {
        ChunkPos chunk = new ChunkPos(at);
        List<ChunkPos> released = new ArrayList<>();
        UUID[] vessel = new UUID[1];
        String[] seen = new String[1];
        int[] diamonds = new int[2];
        space.setChunkForced(chunk.x, chunk.z, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.shouldTickBlocksAt(chunk.toLong()), "the chunk does not tick yet"))
                .thenExecute(() -> {
                    space.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
                    space.setBlock(at.above(), Blocks.CHEST.defaultBlockState(), 3);
                    diamonds[0] = java.util.concurrent.ThreadLocalRandom.current().nextInt(1, 65);
                    diamonds[1] = java.util.concurrent.ThreadLocalRandom.current().nextInt(1, 65);
                    ChestBlockEntity chest = (ChestBlockEntity) space.getBlockEntity(at.above());
                    chest.setItem(0, new ItemStack(Items.DIAMOND, diamonds[0]));
                    chest.setItem(1, new ItemStack(Items.EMERALD, diamonds[1]));
                    if (withVessel) {
                        BlockPos iron = at.offset(4, 0, 0);
                        space.setBlock(iron, Blocks.IRON_BLOCK.defaultBlockState(), 3);
                        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(iron, space, 10, null);
                        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, iron, gathered.blocks(), gathered.boundingBox());
                        helper.assertTrue(ship != null, "the vessel was not made");
                        ship.setName(NAME);
                        vessel[0] = ship.getUniqueId();
                    }
                    for (long forced : space.getForcedChunks().toLongArray()) {
                        ChunkPos one = new ChunkPos(forced);
                        if (one.getChessboardDistance(chunk) <= RestartTests.RELEASE_RADIUS) {
                            released.add(one);
                            GameTestFilter.keepSaving(forced);
                            space.setChunkForced(one.x, one.z, false);
                        }
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(RestartTests.unloaded(space, chunk)
                        && (vessel[0] == null || VesselReloads.loaded(space, vessel[0]) == null),
                        "chunk " + chunk + " has not unloaded: " + RestartTests.heldBy(space, chunk)))
                .thenExecute(() -> released.forEach(one -> space.setChunkForced(one.x, one.z, true)))
                .thenWaitUntil(() -> helper.assertTrue(space.isLoaded(at) && (vessel[0] == null || VesselReloads.loaded(space, vessel[0]) != null),
                        "the chunk or the vessel has not loaded again"))
                .thenExecute(() -> {
                    ChestBlockEntity back = space.getBlockEntity(at.above()) instanceof ChestBlockEntity chest ? chest : null;
                    seen[0] = space.getBlockState(at).getBlock() + " " + (back == null ? "no chest" : back.getItem(0).getCount() + "/" + back.getItem(1).getCount())
                            + " " + space.getChunkAt(at).getInhabitedTime();
                    tidy(space, at);
                    helper.assertTrue(space.getBlockState(at).isAir(), "the tidy left the stone");
                    helper.assertTrue(seen[0].startsWith("Block{minecraft:stone} " + diamonds[0] + "/" + diamonds[1] + " "),
                            "after the reload (block, diamonds/emeralds, inhabited) " + seen[0] + ", not stone and this run's " + diamonds[0] + "/" + diamonds[1]);
                })
                .thenSucceed();
    }

    private static void tidy(ServerLevel space, BlockPos at) {
        space.setBlock(at.above(), Blocks.AIR.defaultBlockState(), 3);
        space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        for (var ship : List.copyOf(SubLevelContainer.getContainer(space).getAllSubLevels())) {
            if (ship instanceof ServerSubLevel one && !one.isRemoved() && NAME.equals(one.getName())) {
                SubLevelContainer.getContainer(space).removeSubLevel(one, SubLevelRemovalReason.REMOVED);
            }
        }
        ChunkPos chunk = new ChunkPos(at);
        space.setChunkForced(chunk.x, chunk.z, false);
    }

    @AfterBatch(batch = "chunk_reload_alone")
    public static void afterAlone(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            tidy(space, ALONE);
        }
    }

    @AfterBatch(batch = "chunk_reload_overworld")
    public static void afterOverworld(ServerLevel level) {
        tidy(level, ALONE);
    }

    @AfterBatch(batch = "chunk_reload_vessel")
    public static void afterVessel(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            tidy(space, BESIDE);
        }
    }
}
