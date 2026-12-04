package com.voidreclaimer.gametest.held;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.ChestRead;
import com.voidreclaimer.gametest.MenuFuzz;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.AnchorRules;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAnchorMenu;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** The Station Anchor's chest (Station Anchor A2, the owner's answer of 2026-11-06): small at first, growing with the station. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AnchorChestGameTests {
    private AnchorChestGameTests() {}

    private static int slotOf(StationAnchorMenu menu, ItemStack kind) {
        for (int slot = StationAnchorMenu.PAGE_SLOTS; slot < menu.slots.size(); slot++) {
            if (menu.getSlot(slot).getItem().is(kind.getItem())) {
                return slot;
            }
        }
        return -1;
    }

    /**
     * An Anchor in the world has its first few slots: a hopper's side of it (the item capability) fills those and no more, CC reads
     * them, and a right-click opens the screen, where a shift-click goes in only while there is room. Something left in a closed slot
     * (the station was bigger once) gets its own page and can be taken out but not put back. The chest comes back from a save and
     * drops what it holds when the Anchor is broken.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theAnchorsChestOpensOnlyItsSlotsAndTurnsItsPages(GameTestHelper helper) {
        BlockPos pos = new BlockPos(68_000, 80, 1_500);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            AABB around = new AABB(pos).inflate(6);
            level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
            level.setBlock(pos, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
            StationAnchorBlockEntity anchor = (StationAnchorBlockEntity) level.getBlockEntity(pos);
            int start = Config.ANCHOR_CHEST_SLOTS.get();
            var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            try {
                IItemHandler side = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
                helper.assertTrue(side != null && anchor.chestSlots() == start && start < StationAnchorMenu.PAGE_SLOTS, "a fresh Anchor's chest: " + anchor.chestSlots() + " slots, side " + side);
                ItemStack over = ItemHandlerHelper.insertItemStacked(side, new ItemStack(Items.COBBLESTONE, 64 * (start + 1)), false);
                var lua = new com.voidreclaimer.compat.cc.StationAnchorPeripheral();
                helper.assertTrue(over.getCount() == 64 && lua.getChestSize(anchor) == start && ChestRead.filled(anchor.chest()).size() == start && anchor.chestFilled() == start,
                        "the open slots did not fill and no more: " + over + " left over, CC lists " + ChestRead.filled(anchor.chest()));

                level.getBlockState(pos).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
                helper.assertTrue(player.containerMenu instanceof StationAnchorMenu opened && opened.stillValid(player), "a right-click did not open the chest: " + player.containerMenu);
                StationAnchorMenu menu = (StationAnchorMenu) player.containerMenu;
                var written = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
                anchor.writeClientSideData(menu, written);
                helper.assertTrue(written.readBlockPos().equals(pos), "the client's menu is not told where the Anchor is");
                helper.assertTrue(menu.openSlots() == start && menu.pages() == 1 && menu.page() == 0 && menu.getSlot(0).isActive() && !menu.getSlot(start).isActive(),
                        "the screen's numbers: " + menu.openSlots() + " slots, " + menu.pages() + " pages");

                player.getInventory().add(new ItemStack(Items.DIAMOND, 5));
                menu.quickMoveStack(player, slotOf(menu, new ItemStack(Items.DIAMOND)));
                helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 5, "a shift-click went into a full chest, or a closed slot: " + ChestRead.filled(anchor.chest()));
                side.extractItem(0, 64, false);
                menu.quickMoveStack(player, slotOf(menu, new ItemStack(Items.DIAMOND)));
                helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 0 && anchor.chest().getStackInSlot(0).is(Items.DIAMOND) && anchor.chest().getStackInSlot(0).getCount() == 5,
                        "a shift-click did not go into the free slot: " + ChestRead.filled(anchor.chest()));

                // What a bigger station left behind, in a slot now closed.
                int far = StationAnchorMenu.chestSlot(1, 13);
                anchor.chest().setStackInSlot(far, new ItemStack(Items.EMERALD, 2));
                helper.assertTrue(menu.pages() == 2 && !menu.clickMenuButton(player, 7) && menu.clickMenuButton(player, StationAnchorMenu.NEXT) && menu.page() == 1,
                        "no second page for a closed slot that holds something: " + menu.pages() + " pages, on " + menu.page());
                var left = menu.getSlot(13);
                helper.assertTrue(left.getItem().is(Items.EMERALD) && left.isActive() && !left.mayPlace(new ItemStack(Items.EMERALD)) && !menu.getSlot(12).isActive()
                        && side.insertItem(far, new ItemStack(Items.EMERALD), true).getCount() == 1, "a closed slot shows wrongly or takes items: " + left.getItem());
                menu.clickMenuButton(player, StationAnchorMenu.NEXT);
                helper.assertTrue(menu.page() == 1, "the page went past the last");
                // The same slot of the first page holds something too: emptying the last page must not reach it (the review's find).
                anchor.chest().setStackInSlot(13, new ItemStack(Items.GOLD_INGOT, 4));
                menu.quickMoveStack(player, 13);
                helper.assertTrue(anchor.chest().getStackInSlot(13).is(Items.GOLD_INGOT) && anchor.chest().getStackInSlot(13).getCount() == 4,
                        "emptying the last page wiped the first page's slot 13: " + ChestRead.filled(anchor.chest()));
                menu.broadcastChanges();
                helper.assertTrue(player.getInventory().countItem(Items.EMERALD) == 2 && anchor.chest().getStackInSlot(far).isEmpty() && menu.pages() == 1 && menu.page() == 0,
                        "the closed slot did not empty, or its page stayed: " + ChestRead.filled(anchor.chest()) + ", " + menu.pages() + " pages, on " + menu.page());
                helper.assertTrue(menu.getSlot(0).getItem().is(Items.DIAMOND), "back on the first page the slots show " + menu.getSlot(0).getItem());
                player.closeContainer();

                CompoundTag saved = anchor.saveWithFullMetadata(level.registryAccess());
                BlockEntity loaded = BlockEntity.loadStatic(pos, anchor.getBlockState(), saved, level.registryAccess());
                helper.assertTrue(loaded instanceof StationAnchorBlockEntity again && again.chest().getSlots() == StationAnchorBlockEntity.CHEST_LIMIT
                        && again.chest().getStackInSlot(0).getCount() == 5 && again.chest().getStackInSlot(1).is(Items.COBBLESTONE), "the chest did not come back from its save: " + saved);
                helper.assertTrue(!anchor.getUpdateTag(level.registryAccess()).contains("chest"), "the client is sent the chest");

                level.destroyBlock(pos, false);
                List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, around);
                int diamonds = dropped.stream().filter(item -> item.getItem().is(Items.DIAMOND)).mapToInt(item -> item.getItem().getCount()).sum();
                int cobble = dropped.stream().filter(item -> item.getItem().is(Items.COBBLESTONE)).mapToInt(item -> item.getItem().getCount()).sum();
                dropped.forEach(ItemEntity::discard);
                helper.assertTrue(diamonds == 5 && cobble == 64 * (start - 1), "a broken Anchor dropped " + diamonds + " diamonds and " + cobble + " cobblestone");
            } finally {
                TestPlayers.remove(player);
                level.removeBlock(pos, false);
                level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
            }
            helper.succeed();
        });
    }

    /**
     * A shift-click from the inventory into an Anchor's chest of two pages, with the page shown full, goes to the chest's other open
     * slots, onto a stack of the same item before an empty slot, as a pipe's would (L97, 2026-11-30), and the screen stays on its page;
     * with every open slot full it takes nothing, a closed slot refusing it. Its own batch: it opens 30 slots through the config.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "anchor_chest_wide")
    public static void aShiftClickFillsTheAnchorsOtherPagesOnceThePageShownIsFull(GameTestHelper helper) {
        BlockPos pos = new BlockPos(68_000, 80, 1_560);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            int start = Config.ANCHOR_CHEST_SLOTS.get();
            Config.ANCHOR_CHEST_SLOTS.set(30);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            AABB around = new AABB(pos).inflate(6);
            level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
            var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            try {
                level.setBlock(pos, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
                StationAnchorBlockEntity anchor = (StationAnchorBlockEntity) level.getBlockEntity(pos);
                int open = anchor.chestSlots();
                helper.assertTrue(open > StationAnchorMenu.PAGE_SLOTS && open < 2 * StationAnchorMenu.PAGE_SLOTS, "the chest is not two pages: " + open + " slots open");
                for (int slot = 0; slot < StationAnchorMenu.PAGE_SLOTS; slot++) {
                    anchor.chest().setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, 64));
                }
                // On the second page, after an empty slot: diamonds with room for two more.
                int first = StationAnchorMenu.chestSlot(1, 0);
                int partial = StationAnchorMenu.chestSlot(1, 1);
                anchor.chest().setStackInSlot(partial, new ItemStack(Items.DIAMOND, 62));
                level.getBlockState(pos).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
                helper.assertTrue(player.containerMenu instanceof StationAnchorMenu, "a right-click did not open the chest: " + player.containerMenu);
                StationAnchorMenu menu = (StationAnchorMenu) player.containerMenu;
                helper.assertTrue(menu.pages() == 2 && menu.page() == 0, "the screen's pages: " + menu.pages() + ", on " + menu.page());

                player.getInventory().add(new ItemStack(Items.DIAMOND, 5));
                menu.quickMoveStack(player, slotOf(menu, new ItemStack(Items.DIAMOND)));
                helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 0 && anchor.chest().getStackInSlot(partial).getCount() == 64
                        && anchor.chest().getStackInSlot(first).is(Items.DIAMOND) && anchor.chest().getStackInSlot(first).getCount() == 3 && menu.page() == 0,
                        "a shift-click with the page shown full: " + ChestRead.filled(anchor.chest()) + ", " + player.getInventory().countItem(Items.DIAMOND)
                                + " diamonds kept, on page " + menu.page());

                for (int slot = StationAnchorMenu.PAGE_SLOTS; slot < open; slot++) {
                    if (anchor.chest().getStackInSlot(slot).isEmpty()) {
                        anchor.chest().setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, 64));
                    }
                }
                player.getInventory().add(new ItemStack(Items.EMERALD, 4));
                menu.quickMoveStack(player, slotOf(menu, new ItemStack(Items.EMERALD)));
                helper.assertTrue(player.getInventory().countItem(Items.EMERALD) == 4 && anchor.chest().getStackInSlot(open).isEmpty(),
                        "a shift-click into a chest whose open slots are full: " + ChestRead.filled(anchor.chest()) + ", "
                                + player.getInventory().countItem(Items.EMERALD) + " emeralds kept");
                player.closeContainer();
            } finally {
                Config.ANCHOR_CHEST_SLOTS.set(start);
                TestPlayers.remove(player);
                level.removeBlock(pos, false);
                level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
            }
            helper.succeed();
        });
    }

    /**
     * Three seeds of 400 random clicks each on an open Anchor's chest (the menu fuzzer, {@link MenuFuzz}; p1116-debug-batch): a few
     * stacks in its open slots, gold left behind in a slot now closed on a second page, a player with iron, diamonds and an emerald in the
     * off hand; pick-ups, half pick-ups, shift-clicks, number keys, throws, double-clicks, drags and its page buttons. After every click the
     * items in the chest, the inventory, the cursor and the world add up as before.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void randomClicksOnTheAnchorsChestMakeAndLoseNoItems(GameTestHelper helper) {
        BlockPos pos = new BlockPos(68_000, 80, 2_100);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            AABB around = new AABB(pos).inflate(24);
            level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
            level.setBlock(pos, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
            StationAnchorBlockEntity anchor = (StationAnchorBlockEntity) level.getBlockEntity(pos);
            var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            String failed = null;
            try {
                anchor.chest().setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 64));
                anchor.chest().setStackInSlot(1, new ItemStack(Items.COBBLESTONE, 17));
                anchor.chest().setStackInSlot(2, new ItemStack(Items.DIAMOND, 5));
                anchor.chest().setStackInSlot(StationAnchorMenu.chestSlot(1, 13), new ItemStack(Items.GOLD_INGOT, 9));
                player.getInventory().add(new ItemStack(Items.IRON_INGOT, 40));
                player.getInventory().add(new ItemStack(Items.DIAMOND, 3));
                player.getInventory().offhand.set(0, new ItemStack(Items.EMERALD, 2));
                for (long seed = 1116L; seed < 1119L && failed == null; seed++) {
                    level.getBlockState(pos).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
                    helper.assertTrue(player.containerMenu instanceof StationAnchorMenu, "a right-click did not open the chest: " + player.containerMenu);
                    StationAnchorMenu menu = (StationAnchorMenu) player.containerMenu;
                    failed = MenuFuzz.fuzz(player, menu, anchor.chest(), 400, seed, 2);
                    player.closeContainer();
                }
            } finally {
                TestPlayers.remove(player);
                level.removeBlock(pos, false);
                level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
            }
            helper.assertTrue(failed == null, "the Anchor's chest made or lost items: " + failed);
            helper.succeed();
        });
    }

    /** Built into a station, the chest has one more slot for each few blocks of it. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "anchor_chest_grows")
    public static void theAnchorsChestGrowsWithItsStation(GameTestHelper helper) {
        AnchorHoldGameTests.withAnchoredDeck(helper, new BlockPos(5_800, 230, 0), (deck, anchor) -> {
            ServerLevel space = helper.getLevel().getServer().getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE);
            int start = Config.ANCHOR_CHEST_SLOTS.get();
            int slots = anchor.chestSlots();
            // The deck is five by five, and the Anchor stands on it.
            int counted = 26;
            int expected = AnchorRules.chestSlots(counted, start, Config.ANCHOR_CHEST_MAX_SLOTS.get(), Config.ANCHOR_CHEST_BLOCKS_PER_SLOT.get());
            boolean takes = anchor.chest().insertItem(start, new ItemStack(Items.DIAMOND), true).isEmpty();
            boolean refuses = anchor.chest().insertItem(slots, new ItemStack(Items.DIAMOND), true).getCount() == 1;
            deck.remove(space);
            helper.assertTrue(counted >= Config.ANCHOR_CHEST_BLOCKS_PER_SLOT.get() && slots == expected && slots > start && takes && refuses,
                    "a station of " + counted + " blocks has a chest of " + slots + " slots, not " + expected + " (the first new slot takes: " + takes + ", the one past refuses: " + refuses + ")");
            helper.succeed();
        });
    }
}
