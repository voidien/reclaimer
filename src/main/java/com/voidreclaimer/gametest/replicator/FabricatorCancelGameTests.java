package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorRules.Result;
import com.voidreclaimer.fabricator.PayFrom;
import com.voidreclaimer.fabricator.StorageCrafting;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A cancelled Fabricator job gives each item back to where it came from (the owner's answers of 2026-11-14): what the storage paid goes
 * back into the storage, what the body paid to the body, and what the storage has no room for to whoever cancels. A computer's cancel
 * puts the storage's part back into the storage and the rest into the output. The job saves which items the storage paid
 * ({@code from_storage}), and one saved without it gives everything to whoever cancels, as before.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class FabricatorCancelGameTests {
    /** Two planks make four sticks. */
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

    private static void fillWithCobblestone(Container container) {
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            container.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
    }

    private static FabricatorBlockEntity fabricatorAt(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
        return (FabricatorBlockEntity) level.getBlockEntity(pos);
    }

    private static void tidy(ServerLevel level, BlockPos pos, ServerPlayer player) {
        level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(6)).forEach(net.minecraft.world.entity.Entity::discard);
        if (player != null) {
            TestPlayers.remove(player);
        }
    }

    /**
     * A job paid by a chest (one plank) and the body (one plank, of four) gives the chest's plank back to the chest and the body's to the
     * body, not both to the body.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCancelGivesEachItemBackToWhereItCameFrom(GameTestHelper helper) {
        BlockPos pos = new BlockPos(600_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            player.getInventory().clearContent();
            player.getInventory().add(new ItemStack(Items.OAK_PLANKS, 4));
            ChestBlockEntity chest = chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 1));
            Result queued = Fabricator.queue(player, fabricator, STICK);
            helper.assertTrue(queued == Result.QUEUED && held(chest, Items.OAK_PLANKS) == 0 && player.getInventory().countItem(Items.OAK_PLANKS) == 3,
                    "the job should take the chest's plank first and one of the body's: " + queued + ", chest " + held(chest, Items.OAK_PLANKS)
                            + ", body " + player.getInventory().countItem(Items.OAK_PLANKS));
            helper.assertTrue(Fabricator.cancel(player, fabricator, 0) && held(chest, Items.OAK_PLANKS) == 1 && player.getInventory().countItem(Items.OAK_PLANKS) == 4,
                    "a cancel should give the chest its plank and the body its own: chest " + held(chest, Items.OAK_PLANKS) + " (want 1), body "
                            + player.getInventory().countItem(Items.OAK_PLANKS) + " (want 4)");
            tidy(level, pos, player);
            helper.succeed();
        });
    }

    /** A storage with no room for what it paid gives the rest to the body, so nothing is lost. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCancelGivesTheBodyWhatTheStorageHasNoRoomFor(GameTestHelper helper) {
        BlockPos pos = new BlockPos(287_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            player.getInventory().clearContent();
            ChestBlockEntity chest = chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 3));
            helper.assertTrue(Fabricator.queue(player, fabricator, STICK) == Result.QUEUED && held(chest, Items.OAK_PLANKS) == 1, "the job was not paid from the chest");
            fillWithCobblestone(chest);
            helper.assertTrue(Fabricator.cancel(player, fabricator, 0) && player.getInventory().countItem(Items.OAK_PLANKS) == 2 && held(chest, Items.OAK_PLANKS) == 0,
                    "a chest with no room should leave the planks to the body: body " + player.getInventory().countItem(Items.OAK_PLANKS)
                            + " (want 2), chest " + held(chest, Items.OAK_PLANKS));
            tidy(level, pos, player);
            helper.succeed();
        });
    }

    /**
     * A Fabricator set to pay from the storage alone, whose body is full, gives a cancelled job's planks back to the chest: nothing
     * goes to the body, and nothing drops at its feet in the void.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCancelOfAStorageJobNeverTouchesAFullBody(GameTestHelper helper) {
        BlockPos pos = new BlockPos(287_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            fabricator.setPay(PayFrom.STORAGE);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            player.getInventory().clearContent();
            for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
                player.getInventory().items.set(slot, new ItemStack(Items.COBBLESTONE, 64));
            }
            ChestBlockEntity chest = chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 3));
            helper.assertTrue(Fabricator.queue(player, fabricator, STICK) == Result.QUEUED && held(chest, Items.OAK_PLANKS) == 1, "the job was not paid from the chest");
            helper.assertTrue(Fabricator.cancel(player, fabricator, 0) && held(chest, Items.OAK_PLANKS) == 3 && player.getInventory().countItem(Items.OAK_PLANKS) == 0,
                    "the planks should be back in the chest: chest " + held(chest, Items.OAK_PLANKS) + " (want 3), body " + player.getInventory().countItem(Items.OAK_PLANKS));
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(6)).isEmpty(), "something dropped at the body's feet");
            tidy(level, pos, player);
            helper.succeed();
        });
    }

    /**
     * A computer's job is paid from the chest, and its cancel puts the planks back into the chest, not the output; with the chest full they go into
     * the output; and with both full the cancel is refused and the job stays.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aComputersCancelPutsTheStoragePartBackIntoTheStorage(GameTestHelper helper) {
        BlockPos pos = new BlockPos(287_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            ChestBlockEntity chest = chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 3));
            helper.assertTrue(StorageCrafting.craft(level, fabricator, STICK, true) == Result.QUEUED && held(chest, Items.OAK_PLANKS) == 1, "the job was not paid from the chest");
            helper.assertTrue(fabricator.cancelIntoOutput(0) && held(chest, Items.OAK_PLANKS) == 3 && fabricator.itemsToTake() == 0,
                    "a computer's cancel should put the planks back into the chest: chest " + held(chest, Items.OAK_PLANKS) + " (want 3), output " + fabricator.itemsToTake());
            helper.assertTrue(StorageCrafting.craft(level, fabricator, STICK, true) == Result.QUEUED && held(chest, Items.OAK_PLANKS) == 1, "the second job was not queued");
            // The output must hold all of what the job took, whether or not the chest has room: what the chest then cannot take must go there.
            for (int slot = 0; slot < FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
                fabricator.output().setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, 64));
            }
            helper.assertTrue(!fabricator.cancelIntoOutput(0) && fabricator.jobs().size() == 1 && held(chest, Items.OAK_PLANKS) == 1,
                    "a cancel with a full output should be refused even though the chest has room: chest " + held(chest, Items.OAK_PLANKS));
            for (int slot = 0; slot < FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
                fabricator.output().setStackInSlot(slot, ItemStack.EMPTY);
            }
            fillWithCobblestone(chest);
            helper.assertTrue(fabricator.cancelIntoOutput(0) && fabricator.itemsToTake() == 2 && held(chest, Items.OAK_PLANKS) == 0,
                    "with the chest full the planks should go into the output: output " + fabricator.itemsToTake() + " (want 2)");
            chest.clearContent();
            chest.setItem(0, new ItemStack(Items.OAK_PLANKS, 3));
            helper.assertTrue(StorageCrafting.craft(level, fabricator, STICK, true) == Result.QUEUED, "the third job was not queued");
            fillWithCobblestone(chest);
            for (int slot = 0; slot < FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
                fabricator.output().setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, 64));
            }
            helper.assertTrue(!fabricator.cancelIntoOutput(0) && fabricator.jobs().size() == 1, "a cancel with no room anywhere went through");
            for (int slot = 0; slot < FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
                fabricator.output().setStackInSlot(slot, ItemStack.EMPTY);
            }
            tidy(level, pos, null);
            helper.succeed();
        });
    }

    private static CompoundTag goneItem(String id) {
        CompoundTag item = new CompoundTag();
        item.putString("id", id);
        item.putInt("count", 1);
        return item;
    }

    /**
     * An item from a mod that has gone, in what the job took and in the note of what the storage paid: the job still loads, the item is
     * kept whole as saved in what it took (extensibility rule 9) and written back, and only the note of who paid it is left out.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aGoneItemInTheNoteOfWhoPaidCostsOnlyTheNote(GameTestHelper helper) {
        BlockPos pos = new BlockPos(600_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            var registries = level.registryAccess();
            ListTag paid = new ListTag();
            paid.add(new ItemStack(Items.OAK_PLANKS, 1).save(registries));
            paid.add(goneItem("gone_mod:plank"));
            ListTag note = new ListTag();
            note.add(new ItemStack(Items.OAK_PLANKS, 1).save(registries));
            note.add(goneItem("gone_mod:plank"));
            ListTag results = new ListTag();
            results.add(new ItemStack(Items.STICK, 4).save(registries));
            CompoundTag job = new CompoundTag();
            job.putString("recipe", "minecraft:stick");
            job.put("results", results);
            job.put("paid", paid);
            job.put("from_storage", note);
            job.putInt("progress", 0);
            job.putInt("total", 40);
            ListTag jobs = new ListTag();
            jobs.add(job);
            CompoundTag tag = new CompoundTag();
            tag.put("jobs", jobs);
            fabricator.loadCustomOnly(tag, registries);
            helper.assertTrue(fabricator.jobs().size() == 1 && fabricator.jobs().get(0).paid().size() == 1 && fabricator.jobs().get(0).unreadPaid().size() == 1
                            && fabricator.jobs().get(0).fromStorage().size() == 1,
                    "the job should read with one plank taken, one item kept unread and one plank in the note: " + fabricator.jobs());
            CompoundTag again = fabricator.saveCustomOnly(registries).getList("jobs", Tag.TAG_COMPOUND).getCompound(0);
            helper.assertTrue(again.getList("paid", Tag.TAG_COMPOUND).size() == 2 && again.getList("from_storage", Tag.TAG_COMPOUND).size() == 1,
                    "the gone item should be written back in what the job took, and left out of the note: " + again);
            tidy(level, pos, null);
            helper.succeed();
        });
    }

    /**
     * The job saves which items the storage paid ({@code from_storage}) and reads it back; a job saved without it (before this) gives
     * everything to whoever cancels, as it always did.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theJobSavesWhichItemsTheStoragePaid(GameTestHelper helper) {
        BlockPos pos = new BlockPos(287_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            player.getInventory().clearContent();
            ChestBlockEntity chest = chestWith(level, pos.east(), new ItemStack(Items.OAK_PLANKS, 3));
            helper.assertTrue(Fabricator.queue(player, fabricator, STICK) == Result.QUEUED && held(chest, Items.OAK_PLANKS) == 1, "the job was not paid from the chest");
            CompoundTag saved = fabricator.saveWithoutMetadata(level.registryAccess());
            CompoundTag job = saved.getList("jobs", Tag.TAG_COMPOUND).getCompound(0);
            helper.assertTrue(job.contains("from_storage") && job.getList("from_storage", Tag.TAG_COMPOUND).getCompound(0).getInt("count") == 2,
                    "the saved job should say the storage paid two planks: " + job);
            fabricator.loadWithComponents(saved, level.registryAccess());
            int stored = fabricator.jobs().get(0).fromStorage().stream().mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(fabricator.jobs().size() == 1 && stored == 2, "the storage's part was not read back: " + fabricator.jobs().get(0).fromStorage());
            // A job saved before the field: all of it is the body's.
            job.remove("from_storage");
            fabricator.loadWithComponents(saved, level.registryAccess());
            helper.assertTrue(fabricator.jobs().size() == 1 && fabricator.jobs().get(0).fromStorage().isEmpty(), "an old save should read as paid by the body");
            helper.assertTrue(Fabricator.cancel(player, fabricator, 0) && player.getInventory().countItem(Items.OAK_PLANKS) == 2 && held(chest, Items.OAK_PLANKS) == 1,
                    "an old job gives everything to whoever cancels: body " + player.getInventory().countItem(Items.OAK_PLANKS) + " (want 2), chest "
                            + held(chest, Items.OAK_PLANKS) + " (want 1)");
            tidy(level, pos, player);
            helper.succeed();
        });
    }
}
