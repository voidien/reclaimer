package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.Config;
import com.voidreclaimer.gametest.ChestRead;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.AnchorRules;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationChunks;
import com.voidreclaimer.station.StationCoreBlockEntity;
import com.voidreclaimer.station.StationCoreMenu;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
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

/** The Station Core's chest (the owner's answer of 2026-11-12): 16 slots to start (27 before, 256 in all), growing with the station to 512. */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class CoreChestGameTests {
    private CoreChestGameTests() {}

    private static int slotOf(StationCoreMenu menu, ItemStack kind) {
        for (int slot = StationCoreMenu.PAGE_SLOTS; slot < menu.slots.size(); slot++) {
            if (menu.getSlot(slot).getItem().is(kind.getItem())) {
                return slot;
            }
        }
        return -1;
    }

    /**
     * A Core in the world has its first 16 slots: a hopper's side of it (the item capability) fills those and no more, CC reads
     * them, and a right-click opens the paged screen. Something left in a closed slot (the station was bigger once) gets its own
     * page and can be taken out but not put back. A save from when the chest had 27 slots loads with every item where it was, the
     * last of the 512 slots comes back from a save too (as do saves of 27 and of 256 slots), and a broken Core drops all it holds, closed slots as well.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theCoresChestOpensOnlyItsSlotsAndTurnsItsPages(GameTestHelper helper) {
        BlockPos pos = new BlockPos(60_700, 80, 4_000);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            AABB around = new AABB(pos).inflate(6);
            level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
            level.setBlock(pos, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            StationCoreBlockEntity core = (StationCoreBlockEntity) level.getBlockEntity(pos);
            int start = Config.CORE_CHEST_SLOTS.get();
            var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            try {
                IItemHandler side = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
                helper.assertTrue(side != null && side.getSlots() == StationCoreBlockEntity.SLOTS && core.chestSlots() == start && start < StationCoreMenu.PAGE_SLOTS,
                        "a fresh Core's chest: " + core.chestSlots() + " slots, side " + side);
                ItemStack over = ItemHandlerHelper.insertItemStacked(side, new ItemStack(Items.COBBLESTONE, 64 * (start + 1)), false);
                var lua = new com.voidreclaimer.compat.cc.StationPeripheral();
                helper.assertTrue(over.getCount() == 64 && lua.getChestSize(core) == start && ChestRead.filled(core.chest()).size() == start && lua.getFilledSlots(core) == start
                        && core.chestFilled() == start, "the open slots did not fill and no more: " + over + " left over, CC lists " + ChestRead.filled(core.chest()));

                level.getBlockState(pos).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
                helper.assertTrue(player.containerMenu instanceof StationCoreMenu opened && opened.stillValid(player), "a right-click did not open the chest: " + player.containerMenu);
                StationCoreMenu menu = (StationCoreMenu) player.containerMenu;
                var written = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
                core.writeClientSideData(menu, written);
                helper.assertTrue(written.readBlockPos().equals(pos), "the client's menu is not told where the Core is");
                helper.assertTrue(menu.openSlots() == start && menu.pages() == 1 && menu.page() == 0 && menu.getSlot(0).isActive(),
                        "the screen's numbers: " + menu.openSlots() + " slots, " + menu.pages() + " pages");

                player.getInventory().add(new ItemStack(Items.DIAMOND, 5));
                menu.quickMoveStack(player, slotOf(menu, new ItemStack(Items.DIAMOND)));
                helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 5, "a shift-click went into a full chest, or a closed slot: " + ChestRead.filled(core.chest()));
                side.extractItem(0, 64, false);
                menu.quickMoveStack(player, slotOf(menu, new ItemStack(Items.DIAMOND)));
                helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 0 && core.getItem(0).is(Items.DIAMOND) && core.getItem(0).getCount() == 5,
                        "a shift-click did not go into the free slot: " + ChestRead.filled(core.chest()));

                // What a bigger station left behind, in a slot now closed: the chest's very last.
                int far = StationCoreBlockEntity.SLOTS - 1;
                int lastPage = far / StationCoreMenu.PAGE_SLOTS;
                int shown = far % StationCoreMenu.PAGE_SLOTS;
                core.setItem(far, new ItemStack(Items.EMERALD, 2));
                helper.assertTrue(menu.pages() == lastPage + 1 && !menu.clickMenuButton(player, 7), "no page for a closed slot that holds something: " + menu.pages() + " pages");
                for (int turn = 0; turn < lastPage + 2; turn++) {
                    menu.clickMenuButton(player, StationCoreMenu.NEXT);
                }
                helper.assertTrue(menu.page() == lastPage, "the page went past the last, or not to it: " + menu.page());
                var left = menu.getSlot(shown);
                helper.assertTrue(left.getItem().is(Items.EMERALD) && left.isActive() && !left.mayPlace(new ItemStack(Items.EMERALD)) && !menu.getSlot(shown - 1).isActive()
                        && !menu.getSlot(shown + 1).isActive() && side.insertItem(far, new ItemStack(Items.EMERALD), true).getCount() == 1
                        && !core.canPlaceItem(far, new ItemStack(Items.EMERALD)), "a closed slot shows wrongly or takes items: " + left.getItem());

                // The save: a plain container's holds 256 slots (it writes the slot as a byte), so the rest go in a list of their own.
                core.setItem(255, new ItemStack(Items.REDSTONE, 9));
                core.setItem(256, new ItemStack(Items.LAPIS_LAZULI, 11));
                CompoundTag saved = core.saveWithFullMetadata(level.registryAccess());
                BlockEntity loaded = BlockEntity.loadStatic(pos, core.getBlockState(), saved, level.registryAccess());
                helper.assertTrue(loaded instanceof StationCoreBlockEntity again && again.getContainerSize() == StationCoreBlockEntity.SLOTS && again.getItem(0).getCount() == 5
                        && again.getItem(1).is(Items.COBBLESTONE) && again.getItem(far).is(Items.EMERALD) && again.getItem(far).getCount() == 2
                        && again.getItem(255).is(Items.REDSTONE) && again.getItem(255).getCount() == 9 && again.getItem(256).is(Items.LAPIS_LAZULI)
                        && again.getItem(256).getCount() == 11 && again.filledSlots() == core.filledSlots(),
                        "the chest did not come back from its save: " + saved);
                helper.assertTrue(saved.getList("Items", net.minecraft.nbt.Tag.TAG_COMPOUND).size() == start + 1 && saved.getList("more_items", net.minecraft.nbt.Tag.TAG_COMPOUND).size() == 2,
                        "the slots are not split between the plain save and the list past it: " + saved);
                // The item's container component holds 256 stacks and refuses more: it carries the plain slots and does not throw.
                var carried = core.collectComponents().get(net.minecraft.core.component.DataComponents.CONTAINER);
                helper.assertTrue(carried != null && carried.nonEmptyStream().count() == start + 1, "the item's container component: " + carried);
                // A creative pick-block copy, placed: the item's block entity data is loaded, then its components, as BlockItem does.
                ItemStack copy = new ItemStack(ModBlocks.STATION_CORE.get());
                core.saveToItem(copy, level.registryAccess());
                BlockPos beside = pos.east(2);
                level.setBlock(beside, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
                StationCoreBlockEntity placed = (StationCoreBlockEntity) level.getBlockEntity(beside);
                net.minecraft.world.item.BlockItem.updateCustomBlockEntityTag(level, null, beside, copy);
                placed.applyComponentsFromItemStack(copy);
                boolean whole = placed.getItem(0).getCount() == 5 && placed.getItem(255).is(Items.REDSTONE) && placed.getItem(256).is(Items.LAPIS_LAZULI)
                        && placed.getItem(256).getCount() == 11 && placed.getItem(far).is(Items.EMERALD) && placed.filledSlots() == core.filledSlots();
                String copied = placed.filledSlots() + " of " + core.filledSlots() + " slots";
                placed.clearContent();
                level.setBlock(beside, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(whole, "a Core placed from a copy of this one did not hold what it holds: " + copied);
                core.setItem(255, ItemStack.EMPTY);
                core.setItem(256, ItemStack.EMPTY);
                helper.assertTrue(!core.getUpdateTag(level.registryAccess()).contains("Items"), "the client is sent the chest");

                // A save from before the chest grew: 27 slots, written as a plain container writes them.
                NonNullList<ItemStack> old = NonNullList.withSize(27, ItemStack.EMPTY);
                old.set(0, new ItemStack(Items.IRON_INGOT, 3));
                old.set(26, new ItemStack(Items.GOLD_INGOT, 7));
                CompoundTag before = core.saveWithFullMetadata(level.registryAccess());
                before.remove("Items");
                before.remove("more_items");
                ContainerHelper.saveAllItems(before, old, level.registryAccess());
                BlockEntity grown = BlockEntity.loadStatic(pos, core.getBlockState(), before, level.registryAccess());
                helper.assertTrue(grown instanceof StationCoreBlockEntity kept && kept.getContainerSize() == StationCoreBlockEntity.SLOTS && kept.getItem(0).getCount() == 3
                        && kept.getItem(26).is(Items.GOLD_INGOT) && kept.getItem(26).getCount() == 7 && kept.chestFilled() == 27, "a 27-slot save did not load as it was: " + before);
                // And one from when it had 256: its last slot was written as a negative byte.
                NonNullList<ItemStack> wide = NonNullList.withSize(256, ItemStack.EMPTY);
                wide.set(255, new ItemStack(Items.COPPER_INGOT, 6));
                before.remove("Items");
                ContainerHelper.saveAllItems(before, wide, level.registryAccess());
                BlockEntity wider = BlockEntity.loadStatic(pos, core.getBlockState(), before, level.registryAccess());
                helper.assertTrue(wider instanceof StationCoreBlockEntity kept && kept.getItem(255).is(Items.COPPER_INGOT) && kept.getItem(255).getCount() == 6
                        && kept.chestFilled() == 256, "a 256-slot save did not load as it was: " + before);

                // The same slot of the first page holds something too: emptying the last page must not reach it.
                core.setItem(shown, new ItemStack(Items.GOLD_INGOT, 4));
                menu.quickMoveStack(player, shown);
                helper.assertTrue(core.getItem(shown).is(Items.GOLD_INGOT) && core.getItem(shown).getCount() == 4, "emptying the last page wiped the first page's slot: " + ChestRead.filled(core.chest()));
                menu.broadcastChanges();
                helper.assertTrue(player.getInventory().countItem(Items.EMERALD) == 2 && core.getItem(far).isEmpty() && menu.pages() == 1 && menu.page() == 0,
                        "the closed slot did not empty, or its page stayed: " + ChestRead.filled(core.chest()) + ", " + menu.pages() + " pages, on " + menu.page());
                helper.assertTrue(menu.getSlot(0).getItem().is(Items.DIAMOND), "back on the first page the slots show " + menu.getSlot(0).getItem());
                player.closeContainer();

                core.setItem(far, new ItemStack(Items.EMERALD, 1));
                level.destroyBlock(pos, false);
                List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, around);
                int diamonds = dropped.stream().filter(item -> item.getItem().is(Items.DIAMOND)).mapToInt(item -> item.getItem().getCount()).sum();
                int cobble = dropped.stream().filter(item -> item.getItem().is(Items.COBBLESTONE)).mapToInt(item -> item.getItem().getCount()).sum();
                int emeralds = dropped.stream().filter(item -> item.getItem().is(Items.EMERALD)).mapToInt(item -> item.getItem().getCount()).sum();
                dropped.forEach(ItemEntity::discard);
                // Slot 0 went to the diamonds; the gold took a cobblestone slot only if it landed among the open ones.
                helper.assertTrue(diamonds == 5 && cobble == 64 * (start - (shown > 0 && shown < start ? 2 : 1)) && emeralds == 1,
                        "a broken Core dropped " + diamonds + " diamonds, " + cobble + " cobblestone and " + emeralds + " emeralds");
            } finally {
                TestPlayers.remove(player);
                level.removeBlock(pos, false);
                level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
            }
            helper.succeed();
        });
    }

    /** Built into a station, the chest has one more slot for each few blocks of it, and the first of them takes items. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theCoresChestGrowsWithItsStation(GameTestHelper helper) {
        BlockPos pos = new BlockPos(100_000, 200, 9_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            AeronauticsGameTests.command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
            // Seven by seven under the Core: 50 blocks with it.
            AeronauticsGameTests.command(server, space, pos, "fill " + (x - 3) + " " + (y - 1) + " " + (z - 3) + " " + (x + 3) + " " + (y - 1) + " " + (z + 3) + " minecraft:stone");
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Chest Yard");
            int start = Config.CORE_CHEST_SLOTS.get();
            helper.assertTrue(core.chestSlots() == start, "a Core in the world has " + core.chestSlots() + " slots");
            // A heart is listed once it has loaded, which for a block just set is the next tick.
            helper.runAfterDelay(2, () -> {
                // A core looks which chunks to keep once in a hundred ticks, each on a tick of its own, so it is made to look here and below: the line always tells of the one chunk.
                StationChunks.tickCore(space, pos, core.id());
                // `debug stations` reads it as it sits in the world, and from where the asker stands.
                List<String> plain = com.voidreclaimer.debug.StationsReadout.lines(space, Vec3.atCenterOf(pos).add(3, 4, 0));
                String limit = Integer.toString(core.maxBlocks());
                helper.assertTrue(plain.get(0).contains("nearest first") && plain.stream().anyMatch(line -> line.startsWith("  Chest Yard: void_reclaimer:station_core, not assembled (up to "
                        + limit + " blocks), Replicator x") && line.endsWith(", chest " + start + " of 512 slots open, keeps 1 chunk loaded, 5 blocks away (in reach)")), "debug stations, in the world: " + plain);
                StationAssembly.Result result = StationAssembly.assemble(core);
                helper.assertTrue(result == StationAssembly.Result.ASSEMBLED, "assembly: " + result);
                helper.runAfterDelay(10, () -> {
                    StationCoreBlockEntity moved = StationGameTests.coreOf(space, "Chest Yard");
                    helper.assertTrue(moved != null && moved.ship() != null, "no assembled core named Chest Yard");
                    int counted = 50;
                    int slots = moved.chestSlots();
                    int expected = AnchorRules.chestSlots(counted, start, Config.CORE_CHEST_MAX_SLOTS.get(), Config.CORE_CHEST_BLOCKS_PER_SLOT.get());
                    boolean takes = moved.chest().insertItem(start, new ItemStack(Items.DIAMOND), true).isEmpty();
                    boolean refuses = moved.chest().insertItem(slots, new ItemStack(Items.DIAMOND), true).getCount() == 1;
                    StationChunks.tickCore(space, moved.getBlockPos(), moved.id());
                    List<String> built = com.voidreclaimer.debug.StationsReadout.lines(space, moved.worldSpot().add(0, 5_000, 0));
                    AeronauticsGameTests.command(server, space, pos, "sable remove @e[name=Chest Yard,limit=1]");
                    helper.assertTrue(built.stream().anyMatch(line -> line.startsWith("  Chest Yard: void_reclaimer:station_core, " + counted + " of " + limit + " blocks, Replicator x")
                            && line.contains(", chest " + slots + " of 512 slots open, keeps 1 chunk loaded, 5000") && line.endsWith(" blocks away")), "debug stations, assembled: " + built);
                    helper.assertTrue(counted >= Config.CORE_CHEST_BLOCKS_PER_SLOT.get() && slots == expected && slots > start && takes && refuses,
                            "a station of " + counted + " blocks has a chest of " + slots + " slots, not " + expected + " (the first new slot takes: " + takes + ", the one past refuses: " + refuses + ")");
                    helper.succeed();
                });
            });
        });
    }
}
