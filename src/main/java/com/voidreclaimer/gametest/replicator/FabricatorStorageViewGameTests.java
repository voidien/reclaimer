package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.fabricator.StorageLinks;
import com.voidreclaimer.fabricator.StorageView;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.FabricatorStorageActionPayload;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Fabricator screen's Storage tab, on the server (the owner's answers of 2026-11-14): every item the storage holds with its count,
 * taking and putting, and the shift-click that puts an inventory stack in. Only for the player whose menu it is, in reach, and with the tab open.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class FabricatorStorageViewGameTests {
    private static Container put(ServerLevel level, BlockPos at, net.minecraft.world.level.block.Block block, ItemStack... stacks) {
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, block.defaultBlockState(), 3);
        Container container = (Container) level.getBlockEntity(at);
        container.clearContent();
        for (int slot = 0; slot < stacks.length; slot++) {
            container.setItem(slot, stacks[slot]);
        }
        return container;
    }

    private static int held(Container container, Item item) {
        int count = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            count += container.getItem(slot).is(item) ? container.getItem(slot).getCount() : 0;
        }
        return count;
    }

    private static void tidy(ServerLevel level, BlockPos pos, ServerPlayer player) {
        for (BlockPos at : new BlockPos[] {pos.east(), pos.west(), pos.north(), pos}) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        }
        level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(6)).forEach(net.minecraft.world.entity.Entity::discard);
        if (player != null) {
            TestPlayers.remove(player);
        }
    }

    /**
     * The view merges what the containers touching the Fabricator hold, by item and data, nothing left out that a job would never take
     * (a named item is its own entry), and counts a furnace's slots out as it counts them out of a job.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theStorageViewMergesEverythingTheContainersHold(GameTestHelper helper) {
        BlockPos pos = new BlockPos(320_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            ItemStack named = new ItemStack(Items.OAK_PLANKS, 5);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Keepsake"));
            put(level, pos.east(), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS, 64), new ItemStack(Items.OAK_PLANKS, 20), named);
            put(level, pos.west(), Blocks.BARREL, new ItemStack(Items.OAK_PLANKS, 10), new ItemStack(Items.STICK, 3));
            put(level, pos.north(), Blocks.FURNACE, new ItemStack(Items.COAL, 7));
            StorageView.View view = StorageLinks.view(level, pos);
            helper.assertTrue(view.kinds() == 3 && view.entries().size() == 3, "three kinds were expected (planks, the named planks, sticks): " + view.entries());
            StorageView.Entry first = view.entries().get(0);
            helper.assertTrue(first.stack().is(Items.OAK_PLANKS) && first.count() == 94 && !first.stack().has(DataComponents.CUSTOM_NAME),
                    "the planks of both containers should come first as one entry of 94: " + first);
            helper.assertTrue(view.entries().stream().anyMatch(entry -> entry.stack().has(DataComponents.CUSTOM_NAME) && entry.count() == 5),
                    "the named planks should be their own entry: " + view.entries());
            helper.assertTrue(view.entries().stream().noneMatch(entry -> entry.stack().is(Items.COAL)), "a furnace's fuel is not storage: " + view.entries());
            tidy(level, pos, null);
            helper.succeed();
        });
    }

    /**
     * Taking returns at most a stack, from the first containers that hold the kind, and nothing of a kind there is none of; putting goes
     * in as far as there is room.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void takingAndPuttingMoveWholeStacksBetweenTheStorageAndTheHands(GameTestHelper helper) {
        BlockPos pos = new BlockPos(320_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            Container chest = put(level, pos.east(), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS, 40));
            Container barrel = put(level, pos.west(), Blocks.BARREL, new ItemStack(Items.OAK_PLANKS, 40));
            ItemStack like = new ItemStack(Items.OAK_PLANKS);
            ItemStack taken = StorageLinks.take(level, pos, like, 100);
            helper.assertTrue(taken.getCount() == 64 && held(chest, Items.OAK_PLANKS) + held(barrel, Items.OAK_PLANKS) == 16,
                    "a take of 100 should be one stack of 64: took " + taken.getCount() + ", left " + (held(chest, Items.OAK_PLANKS) + held(barrel, Items.OAK_PLANKS)));
            helper.assertTrue(StorageLinks.take(level, pos, new ItemStack(Items.DIAMOND), 5).isEmpty(), "a take of what the storage has none of should give nothing");
            ItemStack named = new ItemStack(Items.OAK_PLANKS);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Keepsake"));
            helper.assertTrue(StorageLinks.take(level, pos, named, 5).isEmpty(), "a take of a named kind should not give the plain ones");
            ItemStack rest = StorageLinks.put(level, pos, new ItemStack(Items.COBBLESTONE, 64));
            helper.assertTrue(rest.isEmpty() && held(chest, Items.COBBLESTONE) + held(barrel, Items.COBBLESTONE) == 64, "a stack put in should go in: left " + rest);
            for (Container container : new Container[] {chest, barrel}) {
                for (int slot = 0; slot < container.getContainerSize(); slot++) {
                    container.setItem(slot, new ItemStack(Items.STONE, 64));
                }
            }
            ItemStack full = StorageLinks.put(level, pos, new ItemStack(Items.COBBLESTONE, 30));
            helper.assertTrue(full.getCount() == 30, "a full storage should give the stack back: " + full);
            tidy(level, pos, null);
            helper.succeed();
        });
    }

    /**
     * A put goes to the container that already holds the item, though its own is named, before a nearer one that does not; what that one has
     * no room for goes to the nearer, and so does an item no container holds.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPutGoesToTheChestThatHoldsItBeforeANearerOne(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_606_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            ItemStack named = new ItemStack(Items.COBBLESTONE, 5);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Keepsake"));
            // North is looked at before east.
            Container near = put(level, pos.north(), Blocks.BARREL, new ItemStack(Items.STICK, 1));
            Container holder = put(level, pos.east(), Blocks.CHEST, named);
            helper.assertTrue(StorageLinks.put(level, pos, new ItemStack(Items.COBBLESTONE, 10)).isEmpty() && held(holder, Items.COBBLESTONE) == 15 && held(near, Items.COBBLESTONE) == 0,
                    "cobblestone should go to the chest that holds some: chest " + held(holder, Items.COBBLESTONE) + " (want 15), nearer barrel " + held(near, Items.COBBLESTONE));
            for (int slot = 2; slot < holder.getContainerSize(); slot++) {
                holder.setItem(slot, new ItemStack(Items.STONE, 64));
            }
            helper.assertTrue(StorageLinks.put(level, pos, new ItemStack(Items.COBBLESTONE, 64)).isEmpty() && held(holder, Items.COBBLESTONE) == 69 && held(near, Items.COBBLESTONE) == 10,
                    "what the chest has no room for should go to the barrel: chest " + held(holder, Items.COBBLESTONE) + " (want 69), barrel " + held(near, Items.COBBLESTONE) + " (want 10)");
            holder.setItem(5, ItemStack.EMPTY);
            helper.assertTrue(StorageLinks.put(level, pos, new ItemStack(Items.DIAMOND, 3)).isEmpty() && held(near, Items.DIAMOND) == 3,
                    "an item no container holds should go to the nearest with room: barrel " + held(near, Items.DIAMOND) + ", chest " + held(holder, Items.DIAMOND));
            tidy(level, pos, null);
            helper.succeed();
        });
    }

    /** A quick take the pockets have room for only in part puts the rest back into the storage: nothing at the feet, and not one item more or less. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aQuickTakeWithFullPocketsPutsTheRestBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_607_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, TestPlayers.deepSpace(helper), pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            Container chest = put(level, pos.east(), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS, 64));
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
                player.getInventory().items.set(slot, new ItemStack(Items.STONE, 64));
            }
            // The first slot: a body keeps its later ones shut (InventoryLock).
            player.getInventory().items.set(0, new ItemStack(Items.OAK_PLANKS, 54));
            player.openMenu((FabricatorBlockEntity) level.getBlockEntity(pos));
            FabricatorStorageActionPayload.open(pos).apply(player);
            boolean took = FabricatorStorageActionPayload.take(pos, new ItemStack(Items.OAK_PLANKS), 64, true).apply(player);
            int pockets = player.getInventory().countItem(Items.OAK_PLANKS);
            int dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(6)).size();
            helper.assertTrue(took && pockets == 64 && held(chest, Items.OAK_PLANKS) == 54 && dropped == 0,
                    "a quick take of 64 with room for 10: pockets " + pockets + " (want 64), chest " + held(chest, Items.OAK_PLANKS) + " (want 54), dropped stacks " + dropped);
            player.closeContainer();
            tidy(level, pos, player);
            helper.succeed();
        });
    }

    /**
     * The tab's actions act only for the open menu and, to take or put, with the tab open: the view is sent at once when it opens and
     * again only when it changes, a take lands in the cursor (onto the same item, never another), a quick take in the inventory, a put
     * from the cursor into the storage, and a number is held to a stack.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theTabsActionsActOnlyForTheOpenMenuAndTheOpenTab(GameTestHelper helper) {
        BlockPos pos = new BlockPos(320_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            ItemStack keepsake = new ItemStack(Items.APPLE, 2);
            keepsake.set(DataComponents.CUSTOM_NAME, Component.literal("Keepsake"));
            Container chest = put(level, pos.east(), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS, 64), new ItemStack(Items.OAK_PLANKS, 30), new ItemStack(Items.STICK, 9),
                    new ItemStack(Items.APPLE, 3), keepsake.copy());
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            player.getInventory().clearContent();
            ItemStack planks = new ItemStack(Items.OAK_PLANKS);
            helper.assertTrue(!FabricatorStorageActionPayload.open(pos).apply(player) && !FabricatorStorageActionPayload.take(pos, planks, 5, false).apply(player),
                    "an action was taken with no screen open");
            player.openMenu(fabricator);
            FabricatorMenu menu = (FabricatorMenu) player.containerMenu;
            helper.assertTrue(!FabricatorStorageActionPayload.take(pos, planks, 5, false).apply(player) && menu.getCarried().isEmpty() && held(chest, Items.OAK_PLANKS) == 94,
                    "a take with the tab closed went through");
            helper.assertTrue(menu.viewUpdate() == null, "a view was ready with the tab closed");
            helper.assertTrue(FabricatorStorageActionPayload.open(pos).apply(player) && menu.viewing(), "the tab was not opened");
            StorageView.View first = menu.viewUpdate();
            helper.assertTrue(first != null && first.kinds() == 4 && first.entries().get(0).count() == 94, "the view sent on opening: " + first);
            helper.assertTrue(menu.viewUpdate() == null, "the same view was sent twice");
            // A take lands in the cursor: five, then more onto them, and never onto another item.
            helper.assertTrue(FabricatorStorageActionPayload.take(pos, planks, 5, false).apply(player) && menu.getCarried().is(Items.OAK_PLANKS) && menu.getCarried().getCount() == 5
                    && held(chest, Items.OAK_PLANKS) == 89, "a take of five: carried " + menu.getCarried());
            // Another item is refused while the stack in the cursor still has room: with a full one the room alone would refuse it.
            helper.assertTrue(!FabricatorStorageActionPayload.take(pos, new ItemStack(Items.STICK), 1, false).apply(player) && menu.getCarried().is(Items.OAK_PLANKS)
                    && menu.getCarried().getCount() == 5 && held(chest, Items.STICK) == 9, "a take onto another item went through: carried " + menu.getCarried());
            helper.assertTrue(FabricatorStorageActionPayload.take(pos, planks, 1000, false).apply(player) && menu.getCarried().getCount() == 64 && held(chest, Items.OAK_PLANKS) == 30,
                    "a take of too many should fill the cursor to a stack, no more: carried " + menu.getCarried().getCount() + ", chest " + held(chest, Items.OAK_PLANKS));
            helper.assertTrue(!FabricatorStorageActionPayload.take(pos, planks, 1, false).apply(player), "a take onto a full stack went through");
            // A put from the cursor goes back in.
            helper.assertTrue(FabricatorStorageActionPayload.put(pos).apply(player) && menu.getCarried().isEmpty() && held(chest, Items.OAK_PLANKS) == 94,
                    "a put should empty the cursor into the chest: carried " + menu.getCarried() + ", chest " + held(chest, Items.OAK_PLANKS));
            helper.assertTrue(!FabricatorStorageActionPayload.put(pos).apply(player), "a put of an empty cursor went through");
            // The same item with other data is another kind too: a plain apple in the cursor takes no named one onto it.
            helper.assertTrue(FabricatorStorageActionPayload.take(pos, new ItemStack(Items.APPLE), 1, false).apply(player) && menu.getCarried().is(Items.APPLE)
                    && !menu.getCarried().has(DataComponents.CUSTOM_NAME), "a take of a plain apple: carried " + menu.getCarried());
            helper.assertTrue(!FabricatorStorageActionPayload.take(pos, keepsake, 1, false).apply(player) && menu.getCarried().getCount() == 1
                    && !menu.getCarried().has(DataComponents.CUSTOM_NAME), "a named apple was taken onto a plain one: carried " + menu.getCarried());
            helper.assertTrue(FabricatorStorageActionPayload.put(pos).apply(player) && menu.getCarried().isEmpty(), "the apple should have gone back in: carried " + menu.getCarried());
            // A quick take goes into the inventory.
            helper.assertTrue(FabricatorStorageActionPayload.take(pos, new ItemStack(Items.STICK), 4, true).apply(player) && player.getInventory().countItem(Items.STICK) == 4
                    && held(chest, Items.STICK) == 5, "a quick take of four sticks: inventory " + player.getInventory().countItem(Items.STICK) + ", chest " + held(chest, Items.STICK));
            // The action sent the change with its own broadcast, so nothing is left to be sent however many looks follow.
            for (int look = 0; look < FabricatorMenu.STORAGE_TICKS; look++) {
                helper.assertTrue(menu.viewUpdate() == null, "the change an action made was left to be sent later, at look " + look);
            }
            // Something else changing the storage (a belt, an arm) is sent within a second of looks, and only once.
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                if (chest.getItem(slot).is(Items.STICK)) {
                    chest.setItem(slot, new ItemStack(Items.STICK, 2));
                }
            }
            StorageView.View later = null;
            for (int look = 0; look < FabricatorMenu.STORAGE_TICKS && later == null; look++) {
                later = menu.viewUpdate();
            }
            helper.assertTrue(later != null && later.entries().stream().anyMatch(entry -> entry.stack().is(Items.STICK) && entry.count() == 2),
                    "a storage changed from outside should be sent again within a second: " + later);
            helper.assertTrue(menu.viewUpdate() == null, "the changed view was sent twice");
            helper.assertTrue(FabricatorStorageActionPayload.close(pos).apply(player) && !menu.viewing(), "the tab was not closed");
            helper.assertTrue(!FabricatorStorageActionPayload.take(pos, planks, 1, false).apply(player), "a take after the tab closed went through");
            player.closeContainer();
            tidy(level, pos, player);
            helper.succeed();
        });
    }

    /** With the tab open a shift-click on an inventory slot puts the stack into the storage; with it closed nothing moves. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aShiftClickPutsIntoTheStorageOnlyWhileTheTabIsOpen(GameTestHelper helper) {
        BlockPos pos = new BlockPos(320_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            Container chest = put(level, pos.east(), Blocks.CHEST);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            player.getInventory().clearContent();
            player.getInventory().setItem(9, new ItemStack(Items.OAK_PLANKS, 10));
            player.openMenu(fabricator);
            FabricatorMenu menu = (FabricatorMenu) player.containerMenu;
            int slot = FabricatorBlockEntity.OUTPUT_SLOTS;
            helper.assertTrue(menu.quickMoveStack(player, slot).isEmpty() && held(chest, Items.OAK_PLANKS) == 0 && player.getInventory().countItem(Items.OAK_PLANKS) == 10,
                    "a shift-click with the tab closed moved something");
            menu.setViewing(true);
            helper.assertTrue(!menu.quickMoveStack(player, slot).isEmpty() && held(chest, Items.OAK_PLANKS) == 10 && player.getInventory().countItem(Items.OAK_PLANKS) == 0,
                    "a shift-click with the tab open should put the stack into the chest: chest " + held(chest, Items.OAK_PLANKS));
            for (int i = 0; i < chest.getContainerSize(); i++) {
                chest.setItem(i, new ItemStack(Items.STONE, 64));
            }
            player.getInventory().setItem(9, new ItemStack(Items.OAK_PLANKS, 10));
            helper.assertTrue(menu.quickMoveStack(player, slot).isEmpty() && player.getInventory().countItem(Items.OAK_PLANKS) == 10,
                    "a shift-click into a full storage should leave the stack where it is");
            player.closeContainer();
            tidy(level, pos, player);
            helper.succeed();
        });
    }
}
