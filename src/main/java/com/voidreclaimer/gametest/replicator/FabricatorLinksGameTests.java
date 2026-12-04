package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorRules;
import com.voidreclaimer.fabricator.StorageCrafting;
import com.voidreclaimer.fabricator.StorageLinks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Which storage a Fabricator counts (the owner's answers of 2026-11-14): the storage blocks touching it, and on a ship or station every
 * storage block aboard, never a machine's slots, and never a block in {@code #void_reclaimer:not_linked}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class FabricatorLinksGameTests {
    private static Container put(ServerLevel level, BlockPos at, net.minecraft.world.level.block.Block block, ItemStack stack) {
        level.setBlock(at, block.defaultBlockState(), 2);
        Container container = (Container) level.getBlockEntity(at);
        container.setItem(0, stack);
        return container;
    }

    private static int held(List<ItemStack> stacks, Item item) {
        return stacks.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /**
     * On a ship, a Fabricator counts a chest and a barrel aboard though neither touches it, and not a furnace's fuel or a chest a pack
     * put in {@code #void_reclaimer:not_linked} (the test pack names the trapped chest). A computer's job is paid from the far chest.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShipsFabricatorCountsEveryStorageBlockAboard(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(284_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 0, 2))) {
                space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            }
            space.setBlock(pos.above(), ModBlocks.FABRICATOR.get().defaultBlockState(), 2);
            put(space, pos.offset(2, 1, 2), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS, 3));
            put(space, pos.offset(-2, 1, -2), Blocks.BARREL, new ItemStack(Items.STICK, 2));
            put(space, pos.offset(2, 1, -2), Blocks.FURNACE, new ItemStack(Items.COAL, 5));
            put(space, pos.offset(-2, 1, 2), Blocks.TRAPPED_CHEST, new ItemStack(Items.IRON_INGOT, 4));
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 100, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the deck was not made a ship");
            helper.runAfterDelay(3, () -> {
                FabricatorBlockEntity fabricator = null;
                for (BlockPos at : Ships.blocksOf(space, ship)) {
                    if (space.getBlockEntity(at) instanceof FabricatorBlockEntity found) {
                        fabricator = found;
                    }
                }
                helper.assertTrue(fabricator != null, "the Fabricator is not aboard the ship");
                List<ItemStack> stored = StorageLinks.stacks(space, fabricator.getBlockPos());
                helper.assertTrue(held(stored, Items.OAK_PLANKS) == 3 && held(stored, Items.STICK) == 2,
                        "the chest and the barrel aboard should count, though neither touches the Fabricator: " + stored);
                helper.assertTrue(held(stored, Items.COAL) == 0 && held(stored, Items.IRON_INGOT) == 0,
                        "a furnace's fuel and a chest the test pack leaves out should not count: " + stored);
                FabricatorRules.Result result = StorageCrafting.craft(space, fabricator, ResourceLocation.withDefaultNamespace("stick"), true);
                int left = held(StorageLinks.stacks(space, fabricator.getBlockPos()), Items.OAK_PLANKS);
                helper.assertTrue(result == FabricatorRules.Result.QUEUED && left == 1 && fabricator.jobs().size() == 1,
                        "a computer's job should be paid from the far chest: " + result + ", planks left " + left);
                SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                helper.succeed();
            });
        });
    }

    /**
     * Off a ship the rule is touching: a chest touching it counts, a furnace touching it and a chest two blocks away do not, and neither does
     * a touching chest the test pack puts in {@code #void_reclaimer:not_linked}.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFabricatorInTheWorldCountsOnlyTheStorageTouchingIt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(284_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            space.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 2);
            put(space, pos.east(), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS, 3));
            put(space, pos.north(), Blocks.FURNACE, new ItemStack(Items.COAL, 5));
            put(space, pos.south(), Blocks.TRAPPED_CHEST, new ItemStack(Items.IRON_INGOT, 4));
            put(space, pos.west(2), Blocks.CHEST, new ItemStack(Items.STICK, 2));
            List<ItemStack> stored = StorageLinks.stacks(space, pos);
            helper.assertTrue(held(stored, Items.OAK_PLANKS) == 3, "the touching chest should count: " + stored);
            helper.assertTrue(held(stored, Items.COAL) == 0 && held(stored, Items.IRON_INGOT) == 0 && held(stored, Items.STICK) == 0,
                    "a touching furnace, a left-out chest and a chest two blocks away should not count: " + stored);
            for (BlockPos at : List.of(pos, pos.east(), pos.north(), pos.south(), pos.west(2))) {
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
            helper.succeed();
        });
    }
}
