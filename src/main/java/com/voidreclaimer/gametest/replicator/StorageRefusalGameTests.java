package com.voidreclaimer.gametest.replicator;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.FabricatorPeripheral;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorInfo;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.fabricator.OutputTo;
import com.voidreclaimer.fabricator.StorageLabelBlock;
import com.voidreclaimer.fabricator.StorageLabelBlockEntity;
import com.voidreclaimer.fabricator.StorageRefusal;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.api.KeptItemsGameTests;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.network.FabricatorPutRefusedPayload;
import com.voidreclaimer.network.FabricatorStorageActionPayload;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What a player is told when a Fabricator's storage does not take an item (storage-label-feedback, 2026-12-22): on the Storage tab, on the
 * Fabricator's goggles and screen, and on a Storage Label's own goggles. Where the items go: {@link StorageLabelSortingGameTests}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StorageRefusalGameTests {
    private StorageRefusalGameTests() {}

    private static void clear(ServerLevel level, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 3, 3))) {
            if (level.getBlockEntity(at) instanceof Clearable holder) {
                holder.clearContent();
            }
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    private static FabricatorBlockEntity fabricator(ServerLevel level, BlockPos pos) {
        clear(level, pos);
        level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
        return (FabricatorBlockEntity) level.getBlockEntity(pos);
    }

    /** A new container at {@code at} with {@code first} in its first slot and, when {@code full}, stone in all the others. */
    private static Container container(ServerLevel level, BlockPos at, Block block, ItemStack first, boolean full) {
        if (level.getBlockEntity(at) instanceof Clearable old) {
            old.clearContent();
        }
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, block.defaultBlockState(), 3);
        Container container = (Container) level.getBlockEntity(at);
        container.setItem(0, first);
        for (int slot = 1; full && slot < container.getContainerSize(); slot++) {
            container.setItem(slot, new ItemStack(Items.STONE, 64));
        }
        return container;
    }

    /** A label on top of the block at {@code on}, showing {@code filter}. */
    private static StorageLabelBlockEntity label(ServerLevel level, BlockPos on, ItemStack filter, boolean overflow) {
        BlockPos at = on.above();
        if (level.getBlockEntity(at) instanceof Clearable old) {
            old.clearContent();
        }
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, ModBlocks.STORAGE_LABEL.get().defaultBlockState().setValue(StorageLabelBlock.FACING, Direction.UP).setValue(StorageLabelBlock.OVERFLOW, overflow), 3);
        StorageLabelBlockEntity label = (StorageLabelBlockEntity) level.getBlockEntity(at);
        BlockEntityBehaviour.get(label, FilteringBehaviour.TYPE).setFilter(filter);
        return label;
    }

    /** A line's key without our prefixes, with its arguments: "storage_label.on(Chest)". */
    private static String said(Component line) {
        if (!(line.getContents() instanceof TranslatableContents words)) {
            return line.getString();
        }
        String args = String.join(", ", Arrays.stream(words.getArgs()).map(arg -> arg instanceof Component text ? text.getString() : String.valueOf(arg)).toList());
        return words.getKey().replace("goggles.void_reclaimer.", "").replace("message.void_reclaimer.fabricator.storage.", "") + (args.isEmpty() ? "" : "(" + args + ")");
    }

    private static List<String> goggles(MachineGoggles.Readout readout) {
        List<Component> lines = new ArrayList<>();
        readout.addMachineLines(lines);
        return lines.stream().map(StorageRefusalGameTests::said).toList();
    }

    /**
     * A put the storage does not take, from the cursor and by shift-click, tells the screen the item and why, in each of the three ways it can
     * go; and what the screen's tip says to do then lets the item in, which takes the line away.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRefusedPutTellsTheMenuWhy(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_708_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricator(level, pos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            player.getInventory().clearContent();
            player.openMenu(fabricator);
            FabricatorMenu menu = (FabricatorMenu) player.containerMenu;
            FabricatorStorageActionPayload.open(pos).apply(player);
            TestPlayers.Recorder sent = TestPlayers.record(player, FabricatorPutRefusedPayload.TYPE);
            List<String> told = new ArrayList<>();
            java.util.function.BiConsumer<Item, Integer> put = (item, count) -> {
                menu.setCarried(new ItemStack(item, count));
                FabricatorStorageActionPayload.put(pos).apply(player);
                told.add(told(sent, menu.getCarried().getCount()));
            };
            java.util.function.BiConsumer<Item, Integer> shift = (item, count) -> {
                player.getInventory().setItem(9, new ItemStack(item, count));
                menu.quickMoveStack(player, FabricatorBlockEntity.OUTPUT_SLOTS);
                menu.broadcastChanges();
                told.add(told(sent, player.getInventory().getItem(9).getCount()));
            };
            BlockPos north = pos.north(), east = pos.east(), south = pos.south();
            put.accept(Items.GOLD_INGOT, 5); // nothing touches it
            container(level, north, Blocks.BARREL, ItemStack.EMPTY, false);
            put.accept(Items.GOLD_INGOT, 5); // a chest against it
            put.accept(Items.GOLD_INGOT, 5); // nothing new to say
            container(level, north, Blocks.BARREL, new ItemStack(Items.GOLD_INGOT, 60), true);
            shift.accept(Items.GOLD_INGOT, 10); // no label: four go in, six have no room
            container(level, east, Blocks.CHEST, ItemStack.EMPTY, false);
            shift.accept(Items.GOLD_INGOT, 10); // an empty one
            container(level, north, Blocks.BARREL, new ItemStack(Items.STICK), false);
            label(level, north, new ItemStack(Items.IRON_INGOT), false);
            container(level, east, Blocks.CHEST, new ItemStack(Items.STICK), false);
            shift.accept(Items.DIAMOND, 7); // a label for iron and one that holds sticks
            label(level, east, new ItemStack(Items.DIAMOND), false);
            shift.accept(Items.DIAMOND, 7); // a label for it
            put.accept(Items.EMERALD, 3);
            container(level, south, Blocks.BARREL, ItemStack.EMPTY, false);
            put.accept(Items.EMERALD, 3); // an empty one with no label
            container(level, north, Blocks.BARREL, new ItemStack(Items.IRON_INGOT, 64), true);
            put.accept(Items.IRON_INGOT, 2); // its container is full, and the emeralds' has room but is not for it
            ((Container) level.getBlockEntity(north)).setItem(5, ItemStack.EMPTY);
            put.accept(Items.IRON_INGOT, 2); // room made in it
            for (BlockPos at : List.of(north.above(), east.above(), north, east, south)) {
                if (level.getBlockEntity(at) instanceof Clearable old) {
                    old.clearContent();
                }
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            }
            container(level, north, Blocks.SHULKER_BOX, ItemStack.EMPTY, false);
            put.accept(Items.RED_SHULKER_BOX, 1); // room, and no place for it
            boolean stray = new FabricatorPutRefusedPayload(pos.above(), StorageRefusal.FULL, new ItemStack(Items.DIRT)).apply(player);
            boolean own = new FabricatorPutRefusedPayload(pos, StorageRefusal.FULL, new ItemStack(Items.GOLD_INGOT, 9)).apply(player);
            String shown = said(menu.refused().line()) + " " + menu.refused().stack().getCount();
            for (int tick = 0; tick < FabricatorMenu.REFUSED_TICKS - 1; tick++) {
                menu.tickRefused();
            }
            boolean still = menu.refused().says();
            menu.tickRefused();
            boolean gone = !menu.refused().says();
            menu.setCarried(ItemStack.EMPTY);
            player.closeContainer();
            TestPlayers.remove(player);
            clear(level, pos);
            List<String> want = List.of("no_storage(Gold Ingot), 5 left", "none, 0 left", "-, 0 left", "full(Gold Ingot), 6 left", "none, 0 left", "no_place(Diamond), 7 left", "none, 0 left",
                    "no_place(Emerald), 3 left", "none, 0 left", "full(Iron Ingot), 2 left", "none, 0 left", "no_place(Red Shulker Box), 1 left");
            helper.assertTrue(told.equals(want), "the player was told " + told + ", want " + want);
            helper.assertTrue(!stray && own && shown.equals("full(Gold Ingot) 1"), "the menu took a stray one: " + stray + ", its own: " + own + ", and says " + shown);
            helper.assertTrue(still && gone, "the line should last " + FabricatorMenu.REFUSED_TICKS + " ticks: there before the last " + still + ", gone after it " + gone);
            helper.succeed();
        });
    }

    /** What went out to the player since the last look, "-" for nothing, and how many items were left. */
    private static String told(TestPlayers.Recorder sent, int left) {
        List<FabricatorPutRefusedPayload> all = sent.all(FabricatorPutRefusedPayload.class);
        String what = all.isEmpty() ? "-" : all.getLast().why() == StorageRefusal.NONE ? "none" : said(new StorageRefusal.Left(all.getLast().why(), all.getLast().stack()).line());
        sent.clear();
        return what + ", " + left + " left";
    }

    /**
     * A Fabricator whose output goes into the storage says which product waits there and why, on the goggles, to the client, to a computer and
     * in the debug readout: no storage, no container for it (with another product that does go in), or no room. It stops saying so once the
     * slot is empty, and when the output is set to its slots.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theFabricatorSaysWhyItsOutputWaits(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_709_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricator(level, pos);
            fabricator.setOutputTo(OutputTo.STORAGE);
            fabricator.output().insertItem(2, new ItemStack(Items.GOLD_INGOT, 4), false);
            helper.runAfterDelay(8, () -> {
                says(helper, fabricator, "no_storage", "Gold Ingot", "moved nothing: no storage linked");
                // The label's own barrel is full, so the iron goes on to the one that holds iron: that says nothing about the gold.
                container(level, pos.north(), Blocks.BARREL, new ItemStack(Items.STICK), true);
                label(level, pos.north(), new ItemStack(Items.IRON_INGOT), false);
                container(level, pos.east(), Blocks.BARREL, new ItemStack(Items.IRON_INGOT), false);
                fabricator.output().insertItem(0, new ItemStack(Items.IRON_INGOT, 3), false);
                for (int tick = 1; tick < 8; tick++) {
                    helper.runAfterDelay(tick, () -> helper.assertTrue(fabricator.keptOut().why() != StorageRefusal.FULL, "the iron's full barrel was said of the gold"));
                }
                helper.runAfterDelay(8, () -> {
                    says(helper, fabricator, "no_place", "Gold Ingot", "left Gold Ingot: no container takes it");
                    fabricator.output().setStackInSlot(2, ItemStack.EMPTY);
                    helper.assertTrue(!fabricator.keptOut().says(), "with the gold taken out by hand it still says " + goggles(fabricator));
                    container(level, pos.east(), Blocks.BARREL, new ItemStack(Items.IRON_INGOT, 64), true);
                    fabricator.output().insertItem(1, new ItemStack(Items.IRON_INGOT, 2), false);
                    helper.runAfterDelay(8, () -> {
                        says(helper, fabricator, "full", "Iron Ingot", "moved nothing, left Iron Ingot: the containers for it are full");
                        fabricator.setOutputTo(OutputTo.SLOTS);
                        helper.assertTrue(!fabricator.keptOut().says(), "with its output set to its slots it says " + goggles(fabricator));
                        fabricator.setOutputTo(OutputTo.STORAGE);
                        container(level, pos.south(), Blocks.BARREL, ItemStack.EMPTY, false);
                        helper.runAfterDelay(8, () -> {
                            helper.assertTrue(fabricator.itemsToTake() == 0 && !fabricator.keptOut().says(), "with an empty barrel " + fabricator.itemsToTake() + " items wait, and it says " + goggles(fabricator));
                            clear(level, pos);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    private static void says(GameTestHelper helper, FabricatorBlockEntity fabricator, String why, String item, String readout) {
        ServerLevel level = (ServerLevel) fabricator.getLevel();
        String line = why + "(" + item + ")";
        FabricatorBlockEntity client = new FabricatorBlockEntity(fabricator.getBlockPos(), fabricator.getBlockState());
        client.handleUpdateTag(fabricator.getUpdateTag(level.registryAccess()), level.registryAccess());
        List<String> server = goggles(fabricator), shown = goggles(client);
        Object[] lua = new FabricatorPeripheral().isWaitingForRoom(fabricator).getResult();
        String debug = FabricatorInfo.lines(level, fabricator).stream().filter(info -> info.startsWith("Last push")).findFirst().orElse("");
        helper.assertTrue(server.contains(line) && shown.contains(line), "want " + line + " on the goggles: the server's say " + server + ", the client's " + shown);
        helper.assertTrue(lua.length == 3 && Boolean.FALSE.equals(lua[0]) && why.equals(lua[1]) && lua[2].equals("minecraft:" + item.toLowerCase(java.util.Locale.ROOT).replace(' ', '_')),
                "want " + why + ", a computer is told " + Arrays.toString(lua));
        helper.assertTrue(debug.contains(readout), "want '" + readout + "', the readout says " + debug);
        helper.assertTrue(!fabricator.saveWithoutMetadata(level.registryAccess()).contains("kept_why"), "the reason was saved with the block");
    }

    /** A label's goggles say what it is on, or that nothing there is storage; what it is for; the overflow; and that its filter can't be read, on the client too. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLabelsGogglesSayWhatItIsOnAndFor(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_710_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos);
            level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
            check(helper, label(level, pos, ItemStack.EMPTY, false), List.of("storage_label.on(Chest)", "storage_label.blank"));
            check(helper, label(level, pos, new ItemStack(Items.IRON_INGOT), false), List.of("storage_label.on(Chest)", "storage_label.for(Iron Ingot)"));
            check(helper, label(level, pos, ItemStack.EMPTY, true), List.of("storage_label.on(Chest)", "storage_label.overflow_all"));
            check(helper, label(level, pos, new ItemStack(Items.IRON_INGOT), true), List.of("storage_label.on(Chest)", "storage_label.for(Iron Ingot)", "storage_label.overflow_for"));
            level.setBlock(pos, AllBlocks.ITEM_VAULT.getDefaultState(), 3);
            ItemStack list = new ItemStack(AllItems.FILTER.get());
            list.set(AllDataComponents.FILTER_ITEMS, ItemContainerContents.fromItems(List.of(new ItemStack(Items.GOLD_INGOT))));
            StorageLabelBlockEntity label = label(level, pos, list, false);
            List<String> said = goggles(label);
            helper.assertTrue(said.size() > 2 && said.get(0).equals("storage_label.on(Item Vault)") && said.get(1).equals("storage_label.for(List Filter)")
                    && said.stream().skip(2).anyMatch(line -> line.contains("Gold Ingot")), "a List Filter with gold on a vault says " + said);
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
            for (boolean overflow : new boolean[] {false, true}) {
                label = label(level, pos, ItemStack.EMPTY, overflow);
                var saved = label.saveWithoutMetadata(level.registryAccess());
                saved.put("Filter", KeptItemsGameTests.goneComponent("minecraft:iron_ingot"));
                label.loadWithComponents(saved, level.registryAccess());
                check(helper, label, overflow ? List.of("storage_label.no_storage", "storage_label.unread", "storage_label.overflow") : List.of("storage_label.no_storage", "storage_label.unread"));
                StorageLabelBlockEntity client = new StorageLabelBlockEntity(label.getBlockPos(), label.getBlockState());
                client.handleUpdateTag(label.getUpdateTag(level.registryAccess()), level.registryAccess());
                helper.assertTrue(goggles(client).contains("storage_label.unread"), "a client's says " + goggles(client));
                label.setPlain(new ItemStack(Items.STICK));
                label.setPlain(ItemStack.EMPTY);
                client.handleUpdateTag(label.getUpdateTag(level.registryAccess()), level.registryAccess());
                helper.assertTrue(!goggles(client).contains("storage_label.unread"), "cleared, a client's still says " + goggles(client));
            }
            clear(level, pos);
            helper.succeed();
        });
    }

    private static void check(GameTestHelper helper, StorageLabelBlockEntity label, List<String> want) {
        helper.assertTrue(goggles(label).equals(want), "the label says " + goggles(label) + ", want " + want);
    }
}
