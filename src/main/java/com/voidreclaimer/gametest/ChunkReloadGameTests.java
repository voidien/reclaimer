package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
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
 * A world chunk of deep space unloaded and loaded again within one test keeps its blocks (known issue gametest-reload-world-chunk: a
 * Repair Bay's chunk came back newly made after {@link VesselReloads}). Once with world blocks alone, once with a vessel lying in the same
 * chunk, which Sable unloads with it. Each its own batch, as it lets go of every forced chunk near it.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ChunkReloadGameTests {
    private ChunkReloadGameTests() {}

    private static final BlockPos ALONE = new BlockPos(1_552_000, 120, 8);
    private static final BlockPos BESIDE = new BlockPos(1_552_000, 120, 200);
    private static final String NAME = "vr_test_chunk_reload";

    /** A stone block and a chest holding 3 diamonds, alone in their chunk, are there again after the chunk unloads and loads. */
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
        space.setChunkForced(chunk.x, chunk.z, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.shouldTickBlocksAt(chunk.toLong()), "the chunk does not tick yet"))
                .thenExecute(() -> {
                    space.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
                    space.setBlock(at.above(), Blocks.CHEST.defaultBlockState(), 3);
                    ((ChestBlockEntity) space.getBlockEntity(at.above())).setItem(0, new ItemStack(Items.DIAMOND, 3));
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
                    ItemStack kept = space.getBlockEntity(at.above()) instanceof ChestBlockEntity chest ? chest.getItem(0).copy() : ItemStack.EMPTY;
                    seen[0] = space.getBlockState(at).getBlock() + " " + kept.getCount() + " " + space.getChunkAt(at).getInhabitedTime();
                    tidy(space, at);
                    helper.assertTrue(space.getBlockState(at).isAir(), "the tidy left the stone");
                    helper.assertTrue(seen[0].startsWith("Block{minecraft:stone} 3 "), "after the reload (block, diamonds, inhabited) " + seen[0]);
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
