package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorRules.Result;
import com.voidreclaimer.fabricator.OutputTo;
import com.voidreclaimer.fabricator.PayFrom;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.FabricatorActionPayload;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Where a Fabricator pays from and where it puts what it makes (the owner's answers of 2026-11-14): both per Fabricator, saved with the
 * block, set from the screen's action, a computer or the block's own state.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class FabricatorModesGameTests {
    private static final ResourceLocation STICK = ResourceLocation.withDefaultNamespace("stick");

    private static ChestBlockEntity chestWith(ServerLevel level, BlockPos at, ItemStack stack) {
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, Blocks.CHEST.defaultBlockState(), 3);
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(at);
        chest.clearContent();
        chest.setItem(0, stack);
        return chest;
    }

    private static int held(Container container, Item item) {
        int count = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            count += container.getItem(slot).is(item) ? container.getItem(slot).getCount() : 0;
        }
        return count;
    }

    /** What is left, as (chest, body) planks, after one stick job queued with the chest at 3 planks and the body at 4. */
    private static int[] queueWith(ServerLevel level, BlockPos pos, FabricatorBlockEntity fabricator, ServerPlayer player, PayFrom pay, int inChest, int inBody,
                                   Result[] result) {
        fabricator.setPay(pay);
        player.getInventory().clearContent();
        if (inBody > 0) {
            player.getInventory().add(new ItemStack(Items.OAK_PLANKS, inBody));
        }
        ChestBlockEntity chest = chestWith(level, pos.east(), inChest == 0 ? ItemStack.EMPTY : new ItemStack(Items.OAK_PLANKS, inChest));
        while (!fabricator.jobs().isEmpty()) {
            Fabricator.cancel(player, fabricator, 0);
        }
        Result got = Fabricator.queue(player, fabricator, STICK);
        result[0] = got;
        int[] left = {held(chest, Items.OAK_PLANKS), player.getInventory().countItem(Items.OAK_PLANKS)};
        while (!fabricator.jobs().isEmpty()) {
            Fabricator.cancel(player, fabricator, 0);
        }
        return left;
    }

    /**
     * A Fabricator set to pay from the storage first (the default) takes the chest's planks and leaves the body's; set to the storage
     * alone it never touches the body, and set to the body alone never touches the chest; each refuses a job its own side cannot pay.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFabricatorPaysFromWhereItIsSetTo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(285_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            Result[] result = new Result[1];
            int[] both = queueWith(level, pos, fabricator, player, PayFrom.BOTH, 3, 4, result);
            helper.assertTrue(result[0] == Result.QUEUED && both[0] == 1 && both[1] == 4, "both: chest " + both[0] + " (want 1), body " + both[1] + " (want 4): " + result[0]);
            int[] short1 = queueWith(level, pos, fabricator, player, PayFrom.BOTH, 1, 4, result);
            helper.assertTrue(result[0] == Result.QUEUED && short1[0] == 0 && short1[1] == 3,
                    "both, the chest short by one: chest " + short1[0] + " (want 0), body " + short1[1] + " (want 3): " + result[0]);
            int[] storage = queueWith(level, pos, fabricator, player, PayFrom.STORAGE, 3, 4, result);
            helper.assertTrue(result[0] == Result.QUEUED && storage[0] == 1 && storage[1] == 4, "storage: chest " + storage[0] + ", body " + storage[1] + ": " + result[0]);
            int[] body = queueWith(level, pos, fabricator, player, PayFrom.BODY, 3, 4, result);
            helper.assertTrue(result[0] == Result.QUEUED && body[0] == 3 && body[1] == 2, "body: chest " + body[0] + " (want 3), body " + body[1] + " (want 2): " + result[0]);
            queueWith(level, pos, fabricator, player, PayFrom.STORAGE, 0, 4, result);
            helper.assertTrue(result[0] == Result.MISSING_ITEMS, "storage alone with an empty chest and planks on the body: " + result[0]);
            queueWith(level, pos, fabricator, player, PayFrom.STORAGE, 1, 4, result);
            helper.assertTrue(result[0] == Result.MISSING_ITEMS, "storage alone with a chest short by one and planks on the body: " + result[0]);
            queueWith(level, pos, fabricator, player, PayFrom.BODY, 3, 0, result);
            helper.assertTrue(result[0] == Result.MISSING_ITEMS, "body alone with planks only in the chest: " + result[0]);
            // A computer has no body: its jobs are paid from the storage alone, and a Fabricator set to the body alone leaves it none.
            chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 3));
            fabricator.setPay(PayFrom.BODY);
            Result computerBody = com.voidreclaimer.fabricator.StorageCrafting.craft(level, fabricator, STICK, false);
            fabricator.setPay(PayFrom.STORAGE);
            Result computerStorage = com.voidreclaimer.fabricator.StorageCrafting.craft(level, fabricator, STICK, false);
            helper.assertTrue(computerBody == Result.MISSING_ITEMS && computerStorage == Result.QUEUED,
                    "a computer's job: body alone " + computerBody + " (want missing_items), storage alone " + computerStorage + " (want queued)");
            // The screen's count follows the mode too: what a client counts for a Fabricator set to the storage alone leaves the body's out.
            var stored = com.voidreclaimer.fabricator.StorageLinks.stacks(level, pos);
            player.getInventory().clearContent();
            player.getInventory().add(new ItemStack(Items.OAK_PLANKS, 4));
            int storageRow = Fabricator.slots(player.getInventory(), stored, PayFrom.STORAGE).stream().mapToInt(ItemStack::getCount).sum();
            int bodyRow = Fabricator.slots(player.getInventory(), stored, PayFrom.BODY).stream().mapToInt(ItemStack::getCount).sum();
            int bothRow = Fabricator.slots(player.getInventory(), stored, PayFrom.BOTH).stream().mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(storageRow == 3 && bodyRow == 4 && bothRow == 7, "the counted row: storage alone " + storageRow + " (want 3), body alone " + bodyRow + " (want 4), both " + bothRow + " (want 7)");
            level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * A Fabricator set to put its output into storage empties its output slots into the chest touching it and never feeds a furnace
     * touching it (a machine, not storage, though sticks would burn there); a chest with no room leaves them in the slots and takes
     * them once it has room; one set to the slots never touches the chest.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFabricatorWhoseOutputGoesToStorageFillsTheChest(GameTestHelper helper) {
        BlockPos pos = new BlockPos(285_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            ChestBlockEntity chest = chestWith(level, pos.east(), ItemStack.EMPTY);
            level.setBlock(pos.west(), Blocks.FURNACE.defaultBlockState(), 3);
            Container furnace = (Container) level.getBlockEntity(pos.west());
            fabricator.output().insertItem(0, new ItemStack(Items.STICK, 4), false);
            fabricator.setOutputTo(OutputTo.STORAGE);
            helper.runAfterDelay(12, () -> {
                helper.assertTrue(held(chest, Items.STICK) == 4 && fabricator.itemsToTake() == 0,
                        "the sticks should have gone into the chest: chest " + held(chest, Items.STICK) + ", output " + fabricator.itemsToTake());
                helper.assertTrue(held(furnace, Items.STICK) == 0, "a furnace touching the Fabricator was fed: " + held(furnace, Items.STICK));
                for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                    chest.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
                }
                fabricator.output().insertItem(0, new ItemStack(Items.STICK, 2), false);
                helper.runAfterDelay(12, () -> {
                    helper.assertTrue(fabricator.itemsToTake() == 2 && held(chest, Items.STICK) == 0, "a full chest should leave the sticks in the output: " + fabricator.itemsToTake());
                    chest.clearContent();
                    // After a push that moved nothing the next tries wait, a second at most: the sticks go in once the chest has room.
                    helper.runAfterDelay(30, () -> {
                        helper.assertTrue(fabricator.itemsToTake() == 0 && held(chest, Items.STICK) == 2,
                                "the sticks should go into the chest once it has room: chest " + held(chest, Items.STICK) + ", output " + fabricator.itemsToTake());
                        fabricator.setOutputTo(OutputTo.SLOTS);
                        fabricator.output().insertItem(0, new ItemStack(Items.STICK, 3), false);
                        helper.runAfterDelay(12, () -> {
                            helper.assertTrue(fabricator.itemsToTake() == 3 && held(chest, Items.STICK) == 2, "a Fabricator set to the slots should keep its output");
                            level.setBlock(pos.west(), Blocks.AIR.defaultBlockState(), 3);
                            level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /**
     * On a ship the output goes into a chest aboard that touches nothing, and a furnace that touches the Fabricator is not fed.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFabricatorOnAShipPushesItsOutputIntoStorageAboard(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(285_500, 80, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 0, 2))) {
                space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            }
            space.setBlock(pos.above(), ModBlocks.FABRICATOR.get().defaultBlockState(), 2);
            chestWith(space, pos.offset(2, 1, 2), ItemStack.EMPTY);
            space.setBlock(pos.offset(1, 1, 0), Blocks.FURNACE.defaultBlockState(), 2);
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 100, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the deck was not made a ship");
            helper.runAfterDelay(3, () -> {
                FabricatorBlockEntity fabricator = null;
                ChestBlockEntity chest = null;
                Container furnace = null;
                for (BlockPos at : Ships.blocksOf(space, ship)) {
                    var entity = space.getBlockEntity(at);
                    if (entity instanceof FabricatorBlockEntity found) {
                        fabricator = found;
                    } else if (entity instanceof ChestBlockEntity found) {
                        chest = found;
                    } else if (entity instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity found) {
                        furnace = found;
                    }
                }
                helper.assertTrue(fabricator != null && chest != null && furnace != null, "the Fabricator, the chest or the furnace is not aboard the ship");
                fabricator.setOutputTo(OutputTo.STORAGE);
                fabricator.output().insertItem(0, new ItemStack(Items.STICK, 4), false);
                ChestBlockEntity farChest = chest;
                Container touchingFurnace = furnace;
                FabricatorBlockEntity onShip = fabricator;
                // The Fabricator pushes only once its new ship's plot ticks (PlotTicks); then it has 15 ticks.
                PlotTicks.whenAboardTicks(helper, () -> ship, 15, () -> {
                    int inChest = held(farChest, Items.STICK), inFurnace = held(touchingFurnace, Items.STICK), left = onShip.itemsToTake();
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                    helper.assertTrue(inChest == 4 && left == 0 && inFurnace == 0,
                            "the sticks should be in the far chest and not the furnace: chest " + inChest + ", furnace " + inFurnace + ", output " + left);
                    helper.succeed();
                });
            });
        });
    }

    /** A job a computer queues, paid from a chest and put into the same chest, goes the whole way: planks out, sticks in. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFinishedJobReachesTheStorage(GameTestHelper helper) {
        BlockPos pos = new BlockPos(285_700, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            ChestBlockEntity chest = chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 3));
            fabricator.setPay(PayFrom.STORAGE);
            fabricator.setOutputTo(OutputTo.STORAGE);
            Result queued = com.voidreclaimer.fabricator.StorageCrafting.craft(level, fabricator, STICK, true);
            helper.assertTrue(queued == Result.QUEUED && held(chest, Items.OAK_PLANKS) == 1, "the job was not paid from the chest: " + queued);
            helper.runAfterDelay(90, () -> {
                helper.assertTrue(held(chest, Items.STICK) == 4 && fabricator.itemsToTake() == 0 && fabricator.jobs().isEmpty(),
                        "the finished job's sticks should be in the chest: sticks " + held(chest, Items.STICK) + ", output " + fabricator.itemsToTake()
                                + ", jobs " + fabricator.jobs().size());
                level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            });
        });
    }

    /** A barrel north of {@code pos}, looked at before the chest east of it. */
    private static Container barrelNorth(ServerLevel level, BlockPos pos) {
        level.setBlock(pos.north(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos.north(), Blocks.BARREL.defaultBlockState(), 3);
        return (Container) level.getBlockEntity(pos.north());
    }

    private static void fillFrom(Container container, int slot) {
        for (; slot < container.getContainerSize(); slot++) {
            container.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
    }

    private static void takeAway(ServerLevel level, BlockPos pos) {
        for (BlockPos at : new BlockPos[] {pos.north(), pos.east(), pos}) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    /** What a Fabricator makes goes to the chest that holds some already, not to a nearer empty barrel; what no container holds goes to the nearest. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theOutputGoesToTheChestThatHoldsIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_608_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            Container barrel = barrelNorth(level, pos);
            ChestBlockEntity chest = chestWith(level, pos.east(), new ItemStack(Items.STICK, 1));
            fabricator.output().insertItem(0, new ItemStack(Items.STICK, 4), false);
            fabricator.output().insertItem(1, new ItemStack(Items.LADDER, 3), false);
            fabricator.setOutputTo(OutputTo.STORAGE);
            helper.runAfterDelay(12, () -> {
                helper.assertTrue(held(chest, Items.STICK) == 5 && held(barrel, Items.STICK) == 0,
                        "the sticks should go to the chest that holds one: chest " + held(chest, Items.STICK) + " (want 5), nearer barrel " + held(barrel, Items.STICK));
                helper.assertTrue(held(barrel, Items.LADDER) == 3 && fabricator.itemsToTake() == 0,
                        "ladders no container holds should go to the nearest: barrel " + held(barrel, Items.LADDER) + " (want 3), output " + fabricator.itemsToTake());
                takeAway(level, pos);
                helper.succeed();
            });
        });
    }

    /** Output the storage has room for only in part goes in as far as it fits, over two containers, and the rest stays in the slots. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void outputThatFindsNoRoomStaysInTheSlots(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_609_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            Container barrel = barrelNorth(level, pos);
            barrel.setItem(0, new ItemStack(Items.STICK, 59));
            fillFrom(barrel, 1);
            ChestBlockEntity chest = chestWith(level, pos.east(), new ItemStack(Items.STICK, 54));
            fillFrom(chest, 1);
            fabricator.output().insertItem(0, new ItemStack(Items.STICK, 40), false);
            fabricator.setOutputTo(OutputTo.STORAGE);
            helper.runAfterDelay(12, () -> {
                helper.assertTrue(held(barrel, Items.STICK) == 64 && held(chest, Items.STICK) == 64 && fabricator.itemsToTake() == 25,
                        "40 sticks with room for 15: barrel " + held(barrel, Items.STICK) + " and chest " + held(chest, Items.STICK) + " (want 64 each), output "
                                + fabricator.itemsToTake() + " (want 25)");
                takeAway(level, pos);
                helper.succeed();
            });
        });
    }

    /**
     * A cancelled job's planks go back to the chest that still holds some, not to a nearer empty barrel; when the job took the last of them,
     * so that no container holds any, they still go back into the storage and not to whoever cancels.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCancelledJobsItemsGoBackThoughTheirChestIsNowEmpty(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_618_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            fabricator.setPay(PayFrom.STORAGE);
            // A job with no body to pay its energy takes Forge Energy.
            fabricator.energy().receiveEnergy(500, false);
            Container barrel = barrelNorth(level, pos);
            for (int planks : new int[] {3, 2}) {
                ChestBlockEntity chest = chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, planks));
                Result queued = com.voidreclaimer.fabricator.StorageCrafting.craft(level, fabricator, STICK, true);
                int paid = planks - held(chest, Items.OAK_PLANKS);
                boolean cancelled = fabricator.cancelIntoOutput(0);
                int inChest = held(chest, Items.OAK_PLANKS), inBarrel = held(barrel, Items.OAK_PLANKS);
                helper.assertTrue(queued == Result.QUEUED && paid == 2 && cancelled, "the job of " + planks + " planks: " + queued + ", paid " + paid + ", cancelled " + cancelled);
                helper.assertTrue(inChest + inBarrel == planks && fabricator.itemsToTake() == 0 && (planks == 2 || inBarrel == 0),
                        "a cancel with " + planks + " planks before it: chest " + inChest + ", nearer barrel " + inBarrel + ", output " + fabricator.itemsToTake());
            }
            takeAway(level, pos);
            helper.succeed();
        });
    }

    /** The two modes are saved by name with the block, an old save has neither (the defaults), and a name nothing knows reads as the default. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theModesAreSavedWithTheBlock(GameTestHelper helper) {
        BlockPos pos = new BlockPos(285_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            fabricator.setPay(PayFrom.BODY);
            fabricator.setOutputTo(OutputTo.STORAGE);
            net.minecraft.nbt.CompoundTag saved = fabricator.saveWithoutMetadata(level.registryAccess());
            helper.assertTrue("body".equals(saved.getString("pay")) && "storage".equals(saved.getString("output_to")), "saved as " + saved.getString("pay") + ", " + saved.getString("output_to"));
            fabricator.setPay(PayFrom.BOTH);
            fabricator.setOutputTo(OutputTo.SLOTS);
            fabricator.loadWithComponents(saved, level.registryAccess());
            helper.assertTrue(fabricator.pay() == PayFrom.BODY && fabricator.outputTo() == OutputTo.STORAGE, "the modes were not read back");
            saved.remove("pay");
            saved.remove("output_to");
            fabricator.loadWithComponents(saved, level.registryAccess());
            helper.assertTrue(fabricator.pay() == PayFrom.BOTH && fabricator.outputTo() == OutputTo.SLOTS, "an old save should read as the defaults");
            saved.putString("pay", "from-a-later-version");
            fabricator.loadWithComponents(saved, level.registryAccess());
            helper.assertTrue(fabricator.pay() == PayFrom.BOTH, "a name nothing knows should read as the default");
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /** The screen's action sets the modes for a player whose menu is that Fabricator's, and for no one else. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theScreenActionSetsTheModesOnlyForTheOpenMenu(GameTestHelper helper) {
        BlockPos pos = new BlockPos(285_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            var pay = FabricatorActionPayload.pay(pos, PayFrom.STORAGE);
            var output = FabricatorActionPayload.output(pos, OutputTo.STORAGE);
            helper.assertTrue(!pay.apply(player) && !output.apply(player) && fabricator.pay() == PayFrom.BOTH && fabricator.outputTo() == OutputTo.SLOTS,
                    "a mode was set with no screen open");
            player.openMenu(fabricator);
            helper.assertTrue(pay.apply(player) && fabricator.pay() == PayFrom.STORAGE, "the pay mode was not set from the open screen");
            helper.assertTrue(output.apply(player) && fabricator.outputTo() == OutputTo.STORAGE, "the output mode was not set from the open screen");
            helper.assertTrue(!pay.apply(player), "setting the mode it already has should change nothing");
            for (int bad : new int[] {99, -1}) {
                helper.assertTrue(!new FabricatorActionPayload(pos, FabricatorActionPayload.Action.PAY, java.util.Optional.empty(), bad).apply(player)
                                && !new FabricatorActionPayload(pos, FabricatorActionPayload.Action.OUTPUT, java.util.Optional.empty(), bad).apply(player)
                                && fabricator.pay() == PayFrom.STORAGE && fabricator.outputTo() == OutputTo.STORAGE,
                        "a mode index of " + bad + " should be refused and change nothing: " + fabricator.pay() + ", " + fabricator.outputTo());
            }
            player.closeContainer();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }
}
