package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorRules.Result;
import com.voidreclaimer.fabricator.OutputTo;
import com.voidreclaimer.fabricator.PayFrom;
import com.voidreclaimer.network.FabricatorActionPayload;
import com.voidreclaimer.registry.ModBlocks;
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
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            Result[] result = new Result[1];
            int[] both = queueWith(level, pos, fabricator, player, PayFrom.BOTH, 3, 4, result);
            helper.assertTrue(result[0] == Result.QUEUED && both[0] == 1 && both[1] == 4, "both: chest " + both[0] + " (want 1), body " + both[1] + " (want 4): " + result[0]);
            int[] storage = queueWith(level, pos, fabricator, player, PayFrom.STORAGE, 3, 4, result);
            helper.assertTrue(result[0] == Result.QUEUED && storage[0] == 1 && storage[1] == 4, "storage: chest " + storage[0] + ", body " + storage[1] + ": " + result[0]);
            int[] body = queueWith(level, pos, fabricator, player, PayFrom.BODY, 3, 4, result);
            helper.assertTrue(result[0] == Result.QUEUED && body[0] == 3 && body[1] == 2, "body: chest " + body[0] + " (want 3), body " + body[1] + " (want 2): " + result[0]);
            queueWith(level, pos, fabricator, player, PayFrom.STORAGE, 0, 4, result);
            helper.assertTrue(result[0] == Result.MISSING_ITEMS, "storage alone with an empty chest and planks on the body: " + result[0]);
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
            int storageRow = Fabricator.slots(player.getInventory(), java.util.List.of(new ItemStack(Items.OAK_PLANKS, 3)), PayFrom.STORAGE).stream()
                    .mapToInt(ItemStack::getCount).sum();
            int bodyRow = Fabricator.slots(player.getInventory(), java.util.List.of(new ItemStack(Items.OAK_PLANKS, 3)), PayFrom.BODY).stream()
                    .mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(storageRow == 3 && bodyRow == 4 && stored != null, "the counted row: storage alone " + storageRow + ", body alone " + bodyRow);
            level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * A Fabricator set to put its output into storage empties its output slots into the chest touching it, and a chest with no room
     * leaves them in the slots; one set to the slots never touches the chest.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFabricatorWhoseOutputGoesToStorageFillsTheChest(GameTestHelper helper) {
        BlockPos pos = new BlockPos(285_200, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            ChestBlockEntity chest = chestWith(level, pos.east(), ItemStack.EMPTY);
            fabricator.output().insertItem(0, new ItemStack(Items.STICK, 4), false);
            fabricator.setOutputTo(OutputTo.STORAGE);
            helper.runAfterDelay(12, () -> {
                helper.assertTrue(held(chest, Items.STICK) == 4 && fabricator.itemsToTake() == 0,
                        "the sticks should have gone into the chest: chest " + held(chest, Items.STICK) + ", output " + fabricator.itemsToTake());
                for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                    chest.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
                }
                fabricator.output().insertItem(0, new ItemStack(Items.STICK, 2), false);
                helper.runAfterDelay(12, () -> {
                    helper.assertTrue(fabricator.itemsToTake() == 2 && held(chest, Items.STICK) == 0, "a full chest should leave the sticks in the output: " + fabricator.itemsToTake());
                    chest.clearContent();
                    fabricator.setOutputTo(OutputTo.SLOTS);
                    helper.runAfterDelay(12, () -> {
                        helper.assertTrue(fabricator.itemsToTake() == 2 && held(chest, Items.STICK) == 0, "a Fabricator set to the slots should keep its output");
                        level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** The two modes are saved by name with the block, an old save has neither (the defaults), and a name nothing knows reads as the default. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theModesAreSavedWithTheBlock(GameTestHelper helper) {
        BlockPos pos = new BlockPos(285_600, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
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
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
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
            helper.assertTrue(FabricatorActionPayload.pay(pos, PayFrom.byIndex(99)).apply(player) && fabricator.pay() == PayFrom.BOTH,
                    "an index out of range should read as the default");
            player.closeContainer();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }
}
