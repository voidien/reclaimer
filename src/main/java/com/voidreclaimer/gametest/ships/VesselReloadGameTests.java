package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.VesselReloads;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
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

/** {@link VesselReloads}: a vessel unloaded and loaded again within one test keeps what Sable saves of it (n1129h-test-real-reload). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VesselReloadGameTests {
    private VesselReloadGameTests() {}

    private static final BlockPos AT = new BlockPos(621_000, 80, 0);
    private static final String NAME = "vr_test_" + AT.getX();

    /**
     * A vessel of an iron block with a chest on it, the chest holding 17 diamonds in slot 3 and 5 ender pearls in slot 20, is unloaded with
     * its chunk and loaded again: it comes back as a new object with the same id and name, and its chest holds the same stacks. A batch of
     * its own, as the reload lets go of the forced chunks round it.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "vessel_reload")
    public static void aVesselUnloadedAndLoadedAgainKeepsItsChestAndIsANewObject(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ChunkPos chunk = new ChunkPos(AT);
        ServerSubLevel[] built = new ServerSubLevel[1];
        space.setChunkForced(chunk.x, chunk.z, true);
        var steps = helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.shouldTickBlocksAt(chunk.toLong()), "the chunk does not tick yet"))
                .thenExecute(() -> {
                    space.setBlock(AT.above(), Blocks.AIR.defaultBlockState(), 3);
                    space.setBlock(AT, Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    space.setBlock(AT.above(), Blocks.CHEST.defaultBlockState(), 3);
                    ChestBlockEntity chest = (ChestBlockEntity) space.getBlockEntity(AT.above());
                    chest.setItem(3, new ItemStack(Items.DIAMOND, 17));
                    chest.setItem(20, new ItemStack(Items.ENDER_PEARL, 5));
                    var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(AT, space, 10, null);
                    built[0] = SubLevelAssemblyHelper.assembleBlocks(space, AT, gathered.blocks(), gathered.boundingBox());
                    helper.assertTrue(built[0] != null, "the vessel was not made");
                    built[0].setName(NAME);
                    helper.assertTrue(chestOf(space, built[0]) != null, "the vessel has no chest aboard before the reload");
                });
        VesselReloads.Reload reload = VesselReloads.reload(helper, steps, space, () -> built[0]);
        steps.thenExecute(() -> {
                    ServerSubLevel back = reload.after();
                    // Read everything first, then remove the vessel, then check: a failed check must not leave it behind.
                    UUID before = reload.before().getUniqueId();
                    boolean same = back == reload.before();
                    UUID id = back.getUniqueId();
                    String name = back.getName();
                    ChestBlockEntity chest = chestOf(space, back);
                    ItemStack diamonds = chest == null ? ItemStack.EMPTY : chest.getItem(3).copy();
                    ItemStack pearls = chest == null ? ItemStack.EMPTY : chest.getItem(20).copy();
                    try {
                        helper.assertFalse(same, "the vessel after the reload is the same object: it was never unloaded");
                        helper.assertTrue(id.equals(before), "the vessel came back as " + id + ", not " + before);
                        helper.assertTrue(NAME.equals(name), "the vessel came back named " + name);
                        helper.assertTrue(chest != null, "the vessel came back with no chest aboard");
                        helper.assertTrue(diamonds.is(Items.DIAMOND) && diamonds.getCount() == 17, "slot 3 came back as " + diamonds);
                        helper.assertTrue(pearls.is(Items.ENDER_PEARL) && pearls.getCount() == 5, "slot 20 came back as " + pearls);
                    } finally {
                        tidy(space);
                    }
                })
                .thenSucceed();
    }

    /** The chest aboard {@code ship}, or null. */
    private static ChestBlockEntity chestOf(ServerLevel space, ServerSubLevel ship) {
        for (BlockPos p : Ships.blocksOf(space, ship)) {
            if (space.getBlockEntity(p) instanceof ChestBlockEntity chest) {
                return chest;
            }
        }
        return null;
    }

    /** Removes the test's vessel if it is loaded and lets go of its chunk; also after a failure. */
    private static void tidy(ServerLevel space) {
        for (var ship : java.util.List.copyOf(SubLevelContainer.getContainer(space).getAllSubLevels())) {
            if (ship instanceof ServerSubLevel one && !one.isRemoved() && NAME.equals(one.getName())) {
                SubLevelContainer.getContainer(space).removeSubLevel(one, SubLevelRemovalReason.REMOVED);
            }
        }
        ChunkPos chunk = new ChunkPos(AT);
        space.setChunkForced(chunk.x, chunk.z, false);
    }

    @AfterBatch(batch = "vessel_reload")
    public static void afterVesselReload(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            tidy(space);
        }
    }
}
