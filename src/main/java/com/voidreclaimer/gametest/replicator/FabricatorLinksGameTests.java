package com.voidreclaimer.gametest.replicator;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.vault.ItemVaultBlock;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorRules;
import com.voidreclaimer.fabricator.StorageCrafting;
import com.voidreclaimer.fabricator.StorageLinks;
import com.voidreclaimer.fabricator.StoredContainer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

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

    /**
     * A double chest facing west, its north half at {@code north} and the other south of it, holding {@code stack} in its first slot. The
     * halves are set as pairs are saved, so neither turns single while the other is not there yet.
     */
    private static void doubleChest(ServerLevel level, BlockPos north, ItemStack stack) {
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        BlockState half = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST);
        for (BlockPos at : List.of(north, north.south())) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), flags);
        }
        level.setBlock(north, half.setValue(ChestBlock.TYPE, ChestType.RIGHT), flags);
        level.setBlock(north.south(), half.setValue(ChestBlock.TYPE, ChestType.LEFT), flags);
        ((Container) level.getBlockEntity(north)).setItem(0, stack);
    }

    private static void clear(ServerLevel level, BlockPos... places) {
        for (BlockPos at : places) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /** Fails unless the storage at {@code pos} is {@code containers} containers holding {@code count} of {@code item}, as a job, the view and a standing order count it. */
    private static void assertStored(GameTestHelper helper, ServerLevel level, BlockPos pos, String what, int containers, Item item, int count) {
        int found = StorageLinks.around(level, pos).size();
        int paid = held(StorageLinks.stacks(level, pos), item);
        long ordered = StorageLinks.count(level, pos, stack -> stack.is(item));
        long shown = StorageLinks.view(level, pos).entries().stream().filter(entry -> entry.stack().is(item)).mapToLong(entry -> entry.count()).sum();
        helper.assertTrue(found == containers && paid == count && ordered == count && shown == count,
                what + ": want " + containers + " container(s) with " + count + ", found " + found + " with " + paid + " for a job, " + ordered
                        + " for a standing order, " + shown + " on the Storage tab");
    }

    /** One half of a double chest touches the Fabricator and the other a cable beside it: one container, its items counted once. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDoubleChestTouchingWithBothHalvesCountsOnce(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_602_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            space.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 2);
            space.setBlock(pos.south(), ModBlocks.STORAGE_LINK_CABLE.get().defaultBlockState(), 2);
            doubleChest(space, pos.east(), new ItemStack(Items.OAK_PLANKS, 40));
            assertStored(helper, space, pos, "a double chest touched at both halves", 1, Items.OAK_PLANKS, 40);
            StoredContainer chest = StorageLinks.containers(space, pos).get(0);
            helper.assertTrue(chest.at().equals(pos.east()) && Set.copyOf(chest.cells()).equals(Set.of(pos.east(), pos.east().south())),
                    "a double chest stands at its lower half and has both as its cells: at " + chest.at() + ", cells " + chest.cells());
            clear(space, pos.east(), pos.east().south(), pos.south(), pos);
            helper.succeed();
        });
    }

    /**
     * A vault two wide, two high and three long, one block touching the Fabricator and the next a cable beside it, is one container, and
     * knows every block it has: a label on any of them is a label on it.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aVaultReachedAtTwoBlocksCountsOnce(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_603_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            Set<BlockPos> blocks = new HashSet<>();
            BlockPos.betweenClosed(pos.east(), pos.offset(2, 1, 2)).forEach(at -> blocks.add(at.immutable()));
            clear(space, blocks.toArray(BlockPos[]::new));
            space.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 2);
            space.setBlock(pos.south(), ModBlocks.STORAGE_LINK_CABLE.get().defaultBlockState(), 2);
            BlockState vault = AllBlocks.ITEM_VAULT.getDefaultState().setValue(ItemVaultBlock.HORIZONTAL_AXIS, Direction.Axis.Z);
            blocks.forEach(at -> space.setBlock(at, vault, 3));
            // They join as they tick.
            helper.runAfterDelay(20, () -> {
                helper.assertTrue(blocks.stream().filter(at -> space.getBlockEntity(at) instanceof ItemVaultBlockEntity part && part.isController()).count() == 1,
                        "the vault's blocks did not join into one");
                IItemHandler handler = space.getCapability(Capabilities.ItemHandler.BLOCK, pos.east(), null);
                handler.insertItem(0, new ItemStack(Items.OAK_PLANKS, 40), false);
                assertStored(helper, space, pos, "a vault touched at two blocks", 1, Items.OAK_PLANKS, 40);
                Set<BlockPos> cells = new HashSet<>(StorageLinks.containers(space, pos).get(0).cells());
                helper.assertTrue(cells.equals(blocks), "the vault's blocks are " + blocks + ", the container's cells " + cells);
                clear(space, blocks.toArray(BlockPos[]::new));
                clear(space, pos.south(), pos);
                helper.succeed();
            });
        });
    }

    /** Makes a deck with a Fabricator and what {@code onDeck} sets a ship, and hands {@code then} the Fabricator's place aboard; the ship is removed after. */
    private static void aboardAShip(GameTestHelper helper, BlockPos pos, Runnable onDeck, BiConsumer<ServerLevel, BlockPos> then) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 0, 2))) {
                space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 2);
                space.setBlock(at.above(), Blocks.AIR.defaultBlockState(), 2);
            }
            space.setBlock(pos.above(), ModBlocks.FABRICATOR.get().defaultBlockState(), 2);
            onDeck.run();
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 100, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the deck was not made a ship");
            helper.runAfterDelay(3, () -> {
                try {
                    BlockPos fabricator = null;
                    for (BlockPos at : Ships.blocksOf(space, ship)) {
                        if (space.getBlockEntity(at) instanceof FabricatorBlockEntity) {
                            fabricator = at;
                        }
                    }
                    helper.assertTrue(fabricator != null, "the Fabricator is not aboard the ship");
                    then.accept(space, fabricator);
                } finally {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
                helper.succeed();
            });
        });
    }

    /** A double chest aboard, touching nothing, is one container though both of its blocks are storage. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDoubleChestAboardCountsOnce(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_604_000, 80, 0);
        aboardAShip(helper, pos, () -> doubleChest(TestPlayers.deepSpace(helper), pos.offset(2, 1, 1), new ItemStack(Items.OAK_PLANKS, 40)),
                (space, fabricator) -> assertStored(helper, space, fabricator, "a double chest aboard", 1, Items.OAK_PLANKS, 40));
    }

    /** A shulker box touching a Fabricator aboard is met twice, by its touching face and as storage aboard, and counts once. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShulkerBoxTouchingAFabricatorAboardCountsOnce(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_605_000, 80, 0);
        aboardAShip(helper, pos, () -> put(TestPlayers.deepSpace(helper), pos.offset(1, 1, 0), Blocks.SHULKER_BOX, new ItemStack(Items.OAK_PLANKS, 40)),
                (space, fabricator) -> assertStored(helper, space, fabricator, "a shulker box touching a Fabricator aboard", 1, Items.OAK_PLANKS, 40));
    }
}
