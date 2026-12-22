package com.voidreclaimer.gametest.replicator;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.filter.AttributeFilterWhitelistMode;
import com.simibubi.create.content.logistics.item.filter.attribute.ItemAttribute;
import com.simibubi.create.content.logistics.item.filter.attribute.attributes.InTagAttribute;
import com.simibubi.create.content.logistics.vault.ItemVaultBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.StorageSortedEvent;
import com.voidreclaimer.api.storage.StorageLabel;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.fabricator.OutputTo;
import com.voidreclaimer.fabricator.StorageLabelBlock;
import com.voidreclaimer.fabricator.StorageLabelBlockEntity;
import com.voidreclaimer.fabricator.StorageLinks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.api.KeptItemsGameTests;
import com.voidreclaimer.network.FabricatorStorageActionPayload;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Where labels send what is put into a Fabricator's storage (the owner's answers of 2026-12-21): a label that matches, a container that holds
 * the item, an overflow label, an empty container with no label, else nowhere. A Fabricator looks at its sides in the order down, up, north,
 * south, west, east, so a container on an earlier side is the nearer one here. The plate itself: {@link StorageLabelGameTests}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StorageLabelSortingGameTests {
    private static final String OFF = "storage_sort_off";

    private StorageLabelSortingGameTests() {}

    private static FabricatorBlockEntity fabricator(ServerLevel level, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 3, 3))) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        }
        level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
        return (FabricatorBlockEntity) level.getBlockEntity(pos);
    }

    private static Container put(ServerLevel level, BlockPos at, Block block, ItemStack... stacks) {
        level.setBlock(at, block.defaultBlockState(), 3);
        Container container = (Container) level.getBlockEntity(at);
        for (int slot = 0; slot < stacks.length; slot++) {
            container.setItem(slot, stacks[slot]);
        }
        return container;
    }

    /** A barrel with room for one stack, its other slots full of stone; {@code first} is in the free slot. */
    private static Container oneSlot(ServerLevel level, BlockPos at, ItemStack first) {
        Container barrel = put(level, at, Blocks.BARREL, first);
        for (int slot = 1; slot < barrel.getContainerSize(); slot++) {
            barrel.setItem(slot, new ItemStack(Items.STONE, 64));
        }
        return barrel;
    }

    /** A label at {@code at} facing {@code facing}, so on the block behind it, showing {@code filter}. */
    private static StorageLabelBlockEntity label(ServerLevel level, BlockPos at, Direction facing, ItemStack filter, boolean overflow) {
        if (level.getBlockEntity(at) instanceof StorageLabelBlockEntity old) {
            old.clearContent();
        }
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, ModBlocks.STORAGE_LABEL.get().defaultBlockState().setValue(StorageLabelBlock.FACING, facing).setValue(StorageLabelBlock.OVERFLOW, overflow), 3);
        StorageLabelBlockEntity label = (StorageLabelBlockEntity) level.getBlockEntity(at);
        BlockEntityBehaviour.get(label, FilteringBehaviour.TYPE).setFilter(filter);
        return label;
    }

    private static int held(Container container, ItemStack like) {
        return IntStream.range(0, container.getContainerSize()).mapToObj(container::getItem).filter(stack -> ItemStack.isSameItemSameComponents(stack, like)).mapToInt(ItemStack::getCount).sum();
    }

    private static int held(Container container, Item item) {
        return container.countItem(item);
    }

    private static int left(ServerLevel level, BlockPos pos, Item item, int count) {
        return StorageLinks.put(level, pos, new ItemStack(item, count)).getCount();
    }

    private static int leftBack(ServerLevel level, BlockPos pos, ItemStack stack) {
        int[] left = {0};
        StorageLinks.putBack(level, pos, List.of(stack), rest -> left[0] += rest.getCount());
        return left[0];
    }

    private static void clear(ServerLevel level, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 3, 3))) {
            if (level.getBlockEntity(at) instanceof net.minecraft.world.Clearable holder) {
                holder.clearContent();
            }
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        }
        TestEventListeners.WATCH_SORTED.remove(pos);
        TestEventListeners.SORTED.removeIf(event -> event.getSource().equals(pos));
    }

    private static List<String> told(BlockPos pos) {
        List<String> told = TestEventListeners.SORTED.stream().filter(event -> event.getSource().equals(pos))
                .map(event -> event.getRule() + " " + event.getStack().getCount() + " " + event.getContainer().subtract(pos).toShortString()).toList();
        TestEventListeners.SORTED.removeIf(event -> event.getSource().equals(pos));
        return told;
    }

    private static ItemStack addressed(String address) {
        ItemStack box = PackageItem.containing(List.of(new ItemStack(Items.STICK)));
        PackageItem.addAddress(box, address);
        return box;
    }

    /**
     * A chest whose label shows a plain item, a List, an Attribute or a Package Filter is given what that matches, and what it does not match
     * goes to the empty barrel, and once that holds something, nowhere. What does not match comes first: two packages can be one item, whatever
     * their address, so the chest would be one that holds it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLabelledChestTakesOnlyWhatMatches(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_675_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            fabricator(level, pos);
            ItemStack list = new ItemStack(AllItems.FILTER.get());
            list.set(AllDataComponents.FILTER_ITEMS, ItemContainerContents.fromItems(List.of(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.STICK))));
            ItemStack attribute = new ItemStack(AllItems.ATTRIBUTE_FILTER.get());
            attribute.set(AllDataComponents.ATTRIBUTE_FILTER_WHITELIST_MODE, AttributeFilterWhitelistMode.WHITELIST_DISJ);
            attribute.set(AllDataComponents.ATTRIBUTE_FILTER_MATCHED_ATTRIBUTES, List.of(new ItemAttribute.ItemAttributeEntry(new InTagAttribute(ItemTags.PLANKS), false)));
            ItemStack parcel = new ItemStack(AllItems.PACKAGE_FILTER.get());
            parcel.set(AllDataComponents.PACKAGE_ADDRESS, "Home");
            record Kind(String name, ItemStack filter, ItemStack match, ItemStack miss) {}
            ItemStack named = new ItemStack(Items.IRON_INGOT, 5);
            named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Keepsake"));
            for (Kind kind : List.of(new Kind("a plain item", new ItemStack(Items.IRON_INGOT), named, new ItemStack(Items.GOLD_INGOT, 5)),
                    new Kind("a List Filter", list, new ItemStack(Items.STICK, 5), new ItemStack(Items.GOLD_INGOT, 5)),
                    new Kind("an Attribute Filter", attribute, new ItemStack(Items.OAK_PLANKS, 5), new ItemStack(Items.STICK, 5)),
                    new Kind("a Package Filter", parcel, addressed("Home"), addressed("Away")))) {
                Container barrel = put(level, pos.north(), Blocks.BARREL);
                Container chest = put(level, pos.east(), Blocks.CHEST);
                barrel.clearContent();
                chest.clearContent();
                label(level, pos.east().above(), Direction.UP, kind.filter(), false);
                int match = kind.match().getCount(), miss = kind.miss().getCount();
                helper.assertTrue(StorageLinks.put(level, pos, kind.miss()).isEmpty() && held(barrel, kind.miss()) == miss,
                        kind.name() + ": what does not match should be in the empty barrel: chest " + held(chest, kind.miss()) + ", barrel " + held(barrel, kind.miss()));
                helper.assertTrue(StorageLinks.put(level, pos, kind.match()).isEmpty() && held(chest, kind.match()) == match,
                        kind.name() + ": what matches should be in the chest: chest " + held(chest, kind.match()) + ", barrel " + held(barrel, kind.match()));
                helper.assertTrue(left(level, pos, Items.DIAMOND, 3) == 3, kind.name() + ": a third item went in: chest " + held(chest, Items.DIAMOND) + ", barrel " + held(barrel, Items.DIAMOND));
            }
            clear(level, pos);
            helper.succeed();
        });
    }

    /**
     * Full, each place hands the rest on: the nearest label that matches, the next one, the container that holds the item, the overflow, and
     * the empty barrel with no label, though that is the nearest of all. A listener is told each step, after what is left was handed back;
     * given back, an item with no place goes to whatever has room.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFullMatchFallsToTheNextMatchThenAHolderThenOverflow(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_676_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            fabricator(level, pos);
            Container empty = put(level, pos.below(), Blocks.BARREL);
            oneSlot(level, pos.above(), ItemStack.EMPTY);
            label(level, pos.above(2), Direction.UP, ItemStack.EMPTY, true);
            oneSlot(level, pos.north(), new ItemStack(Items.IRON_INGOT, 1));
            oneSlot(level, pos.south(), ItemStack.EMPTY);
            label(level, pos.south().above(), Direction.UP, new ItemStack(Items.IRON_INGOT), false);
            oneSlot(level, pos.west(), ItemStack.EMPTY);
            label(level, pos.west().west(), Direction.WEST, new ItemStack(Items.IRON_INGOT), false);
            TestEventListeners.WATCH_SORTED.add(pos);
            int[] early = {-1};
            StorageLinks.put(level, pos, new ItemStack(Items.IRON_INGOT, 60), rest -> early[0] = told(pos).size());
            helper.assertTrue(early[0] == 0, "a listener was told before the rest was handed back: " + early[0] + " events");
            for (int more : new int[] {64, 64, 64, 10}) {
                helper.assertTrue(left(level, pos, Items.IRON_INGOT, more) == 0, "iron was left over");
            }
            List<String> told = told(pos);
            helper.assertTrue(told.equals(List.of("LABEL 60 0, 0, 1", "LABEL 4 0, 0, 1", "LABEL 60 -1, 0, 0", "LABEL 4 -1, 0, 0", "HOLDS 60 0, 0, -1", "HOLDS 3 0, 0, -1",
                    "OVERFLOW 61 0, 1, 0", "HOLDS 3 0, 1, 0", "EMPTY 7 0, -1, 0")), "iron went " + told);
            helper.assertTrue(held(empty, Items.IRON_INGOT) == 7, "the barrel holds " + held(empty, Items.IRON_INGOT) + " iron, want 7");
            helper.assertTrue(left(level, pos, Items.DIAMOND, 5) == 5 && told(pos).isEmpty(), "a diamond had a place");
            helper.assertTrue(leftBack(level, pos, new ItemStack(Items.DIAMOND, 5)) == 0 && held(empty, Items.DIAMOND) == 5, "diamonds given back were refused");
            told = told(pos);
            helper.assertTrue(told.equals(List.of("ANY 5 0, -1, 0")), "diamonds given back went " + told);
            clear(level, pos);
            helper.succeed();
        });
    }

    /**
     * With a label up and no place for an item, it stays in the cursor, in the inventory and in the Fabricator's output, and nothing drops. A
     * plate marked as an overflow while it shows an item takes that item alone; blank, it takes the rest.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void withLabelsButNoPlaceTheItemStaysWithThePlayerAndInTheOutput(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_677_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, TestPlayers.deepSpace(helper), pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricator(level, pos);
            Container barrel = put(level, pos.north(), Blocks.BARREL, new ItemStack(Items.STICK));
            Container chest = put(level, pos.east(), Blocks.CHEST);
            label(level, pos.east().above(), Direction.UP, new ItemStack(Items.IRON_INGOT), false);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            player.getInventory().clearContent();
            player.getInventory().setItem(9, new ItemStack(Items.GOLD_INGOT, 10));
            player.openMenu(fabricator);
            FabricatorMenu menu = (FabricatorMenu) player.containerMenu;
            FabricatorStorageActionPayload.open(pos).apply(player);
            menu.setCarried(new ItemStack(Items.GOLD_INGOT, 7));
            boolean put = FabricatorStorageActionPayload.put(pos).apply(player);
            int carried = menu.getCarried().getCount();
            ItemStack shifted = menu.quickMoveStack(player, FabricatorBlockEntity.OUTPUT_SLOTS);
            int pockets = player.getInventory().countItem(Items.GOLD_INGOT);
            menu.setCarried(ItemStack.EMPTY);
            player.closeContainer();
            TestPlayers.remove(player);
            helper.assertTrue(!put && carried == 7, "gold with no place left the cursor: " + carried + " of 7 there");
            helper.assertTrue(shifted.isEmpty() && pockets == 10, "gold with no place left the inventory: " + pockets + " of 10 there");
            fabricator.output().insertItem(0, new ItemStack(Items.GOLD_INGOT, 4), false);
            fabricator.setOutputTo(OutputTo.STORAGE);
            helper.runAfterDelay(12, () -> {
                int dropped = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(6)).size();
                helper.assertTrue(fabricator.itemsToTake() == 4 && held(chest, Items.GOLD_INGOT) + held(barrel, Items.GOLD_INGOT) == 0 && dropped == 0,
                        "gold with no place should stay in the output: " + fabricator.itemsToTake() + " of 4 there, " + dropped + " stacks dropped");
                label(level, pos.north().above(), Direction.UP, new ItemStack(Items.DIAMOND), true);
                helper.assertTrue(left(level, pos, Items.DIAMOND, 2) == 0 && held(barrel, Items.DIAMOND) == 2 && left(level, pos, Items.GOLD_INGOT, 2) == 2,
                        "an overflow showing a diamond should take diamonds alone: barrel " + held(barrel, Items.DIAMOND) + " diamonds, " + held(barrel, Items.GOLD_INGOT) + " gold");
                label(level, pos.north().above(), Direction.UP, ItemStack.EMPTY, true);
                helper.runAfterDelay(40, () -> {
                    helper.assertTrue(fabricator.itemsToTake() == 0 && held(barrel, Items.GOLD_INGOT) == 4, "a blank overflow should take the gold: barrel "
                            + held(barrel, Items.GOLD_INGOT) + " (want 4), output " + fabricator.itemsToTake());
                    clear(level, pos);
                    helper.succeed();
                });
            });
        });
    }

    /** With no label a new item goes in wherever there is room, and a blank plate changes nothing; the first label that says something does, until it goes. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void withNoLabelAnywhereOrABlankOneANewItemStillGoesIn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_678_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            fabricator(level, pos);
            Container barrel = put(level, pos.north(), Blocks.BARREL, new ItemStack(Items.STICK));
            helper.assertTrue(left(level, pos, Items.GOLD_INGOT, 3) == 0 && held(barrel, Items.GOLD_INGOT) == 3, "with no label gold was refused");
            StorageLabelBlockEntity label = label(level, pos.north().above(), Direction.UP, ItemStack.EMPTY, false);
            helper.assertTrue(left(level, pos, Items.DIAMOND, 3) == 0 && held(barrel, Items.DIAMOND) == 3, "with a blank label a diamond was refused");
            label.setPlain(new ItemStack(Items.IRON_INGOT));
            helper.assertTrue(left(level, pos, Items.EMERALD, 3) == 3 && left(level, pos, Items.IRON_INGOT, 3) == 0 && left(level, pos, Items.GOLD_INGOT, 3) == 0,
                    "with an iron label the barrel should take iron and the gold it holds, and no emerald: " + held(barrel, Items.EMERALD) + " emeralds in it");
            label.setPlain(ItemStack.EMPTY);
            helper.assertTrue(left(level, pos, Items.EMERALD, 3) == 0, "with the label blank again an emerald was refused");
            // Turned away from the barrel, a label speaks for whatever is behind it, here nothing.
            label(level, pos.north().above(), Direction.DOWN, new ItemStack(Items.IRON_INGOT), false);
            helper.assertTrue(left(level, pos, Items.REDSTONE, 3) == 0, "a label with its back to nothing steered the barrel");
            clear(level, pos);
            helper.succeed();
        });
    }

    /** A label on either half of a double chest, or on the far end of a vault, is a label on the whole. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLabelOnAnyBlockOfAContainerCounts(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_679_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            fabricator(level, pos);
            Container barrel = put(level, pos.north(), Blocks.BARREL);
            BlockState half = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST);
            level.setBlock(pos.east(), half.setValue(ChestBlock.TYPE, ChestType.LEFT), 2);
            level.setBlock(pos.east().south(), half.setValue(ChestBlock.TYPE, ChestType.RIGHT), 2);
            Container near = (Container) level.getBlockEntity(pos.east()), far = (Container) level.getBlockEntity(pos.east().south());
            for (BlockPos on : List.of(pos.east(), pos.east().south())) {
                label(level, on.above(), Direction.UP, new ItemStack(Items.IRON_INGOT), false);
                int left = left(level, pos, Items.IRON_INGOT, 5);
                helper.assertTrue(left == 0 && held(near, Items.IRON_INGOT) + held(far, Items.IRON_INGOT) == 5, "labelled on its block at " + on.subtract(pos).toShortString()
                        + " the double chest holds " + (held(near, Items.IRON_INGOT) + held(far, Items.IRON_INGOT)) + " of 5 iron, the barrel " + held(barrel, Items.IRON_INGOT));
                near.clearContent();
                far.clearContent();
                level.setBlock(on.above(), Blocks.AIR.defaultBlockState(), 3);
            }
            BlockState vault = AllBlocks.ITEM_VAULT.getDefaultState().setValue(ItemVaultBlock.HORIZONTAL_AXIS, Direction.Axis.X);
            for (int x = 1; x <= 3; x++) {
                level.setBlock(pos.west(x), vault, 3);
            }
            label(level, pos.west(4), Direction.WEST, new ItemStack(Items.IRON_INGOT), false);
            // The vault's blocks join as they tick.
            helper.runAfterDelay(20, () -> {
                int cells = StorageLinks.containers(level, pos).stream().mapToInt(container -> container.cells().size()).max().orElse(0);
                int left = left(level, pos, Items.IRON_INGOT, 5);
                IItemHandler inVault = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.west(), null);
                int held = IntStream.range(0, inVault.getSlots()).map(slot -> inVault.getStackInSlot(slot).getCount()).sum();
                helper.assertTrue(cells == 3 && left == 0 && held == 5, "labelled on its far end the vault of " + cells + " blocks holds " + held + " of 5 iron, the barrel " + held(barrel, Items.IRON_INGOT));
                clear(level, pos);
                level.setBlock(pos.west(4), Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            });
        });
    }

    /** Two things made at once, and one empty barrel for what no label takes: the first fills it, and the second waits in the output. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anEmptyContainerTakesOneNewItemAndNotTwo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_680_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricator(level, pos);
            Container barrel = put(level, pos.north(), Blocks.BARREL);
            Container chest = put(level, pos.east(), Blocks.CHEST);
            label(level, pos.east().above(), Direction.UP, new ItemStack(Items.IRON_INGOT), false);
            TestEventListeners.WATCH_SORTED.add(pos);
            fabricator.output().insertItem(0, new ItemStack(Items.GOLD_INGOT, 4), false);
            fabricator.output().insertItem(1, new ItemStack(Items.DIAMOND, 3), false);
            fabricator.output().insertItem(2, new ItemStack(Items.IRON_INGOT, 2), false);
            fabricator.output().insertItem(3, new ItemStack(Items.GOLD_INGOT, 64), false);
            fabricator.setOutputTo(OutputTo.STORAGE);
            helper.runAfterDelay(12, () -> {
                helper.assertTrue(held(barrel, Items.GOLD_INGOT) == 68 && held(barrel, Items.DIAMOND) == 0 && held(chest, Items.IRON_INGOT) == 2 && fabricator.itemsToTake() == 3,
                        "68 gold, 3 diamonds and 2 iron: barrel " + held(barrel, Items.GOLD_INGOT) + " gold and " + held(barrel, Items.DIAMOND) + " diamonds, chest "
                                + held(chest, Items.IRON_INGOT) + " iron, output " + fabricator.itemsToTake() + " (want the 3 diamonds)");
                List<String> told = told(pos);
                helper.assertTrue(told.equals(List.of("EMPTY 4 0, 0, -1", "LABEL 2 1, 0, 0", "HOLDS 64 0, 0, -1")), "a listener was told of the output: " + told);
                clear(level, pos);
                helper.succeed();
            });
        });
    }

    /**
     * A label whose filter can't be read (a gone mod's item, a filter or a plain item with a gone mod's data) takes nothing, marked as an
     * overflow or not, and is no blank one either: its empty chest is not taken for an unlabelled one, nor the storage for one without
     * labels. A filter set by hand works again.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLabelThatCantReadItsFilterTakesNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_693_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            fabricator(level, pos);
            Container barrel = put(level, pos.north(), Blocks.BARREL, new ItemStack(Items.STICK));
            Container chest = put(level, pos.east(), Blocks.CHEST);
            for (CompoundTag gone : List.of(KeptItemsGameTests.gone("gone_mod:part"), KeptItemsGameTests.goneComponent("create:filter"), KeptItemsGameTests.goneComponent("minecraft:iron_ingot"))) {
                for (boolean overflow : new boolean[] {true, false}) {
                    StorageLabelBlockEntity label = label(level, pos.east().above(), Direction.UP, ItemStack.EMPTY, overflow);
                    CompoundTag saved = label.saveWithoutMetadata(level.registryAccess());
                    saved.put("Filter", gone.copy());
                    label.loadWithComponents(saved, level.registryAccess());
                    int gold = left(level, pos, Items.GOLD_INGOT, 3), sticks = left(level, pos, Items.STICK, 3);
                    helper.assertTrue(label.filterUnread() && label.filter().isEmpty() && gold == 3 && sticks == 0 && chest.isEmpty() && held(barrel, Items.GOLD_INGOT) == 0,
                            "overflow " + overflow + ", its filter " + gone + ": unread " + label.filterUnread() + ", left " + gold + " of 3 gold and " + sticks + " of 3 sticks, chest "
                                    + held(chest, Items.GOLD_INGOT) + " gold, barrel " + held(barrel, Items.GOLD_INGOT));
                    label.setPlain(new ItemStack(Items.GOLD_INGOT));
                    helper.assertTrue(!label.filterUnread() && left(level, pos, Items.GOLD_INGOT, 3) == 0 && held(chest, Items.GOLD_INGOT) == 3, "set to gold it takes "
                            + held(chest, Items.GOLD_INGOT) + " of 3 gold");
                    chest.clearContent();
                }
            }
            clear(level, pos);
            helper.succeed();
        });
    }

    /** An addon's label: a block entity that implements the interface, here on a bell under its container. */
    private static final class BellLabel extends BellBlockEntity implements StorageLabel {
        private Item item = Items.IRON_INGOT;
        private boolean overflow;
        private boolean blank;
        /** What it throws in, by its method's name. */
        private String broken = "";

        private BellLabel(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        public Direction labelledSide() {
            fail("labelledSide");
            return Direction.UP;
        }

        private void fail(String method) {
            if (broken.equals(method)) {
                throw new IllegalStateException("a broken label");
            }
        }

        @Override
        public boolean isBlank() {
            fail("isBlank");
            return blank;
        }

        @Override
        public boolean matches(ItemStack stack) {
            fail("matches");
            boolean matches = stack.is(item);
            stack.setCount(1); // it is given a copy
            return matches;
        }

        @Override
        public boolean overflow() {
            fail("overflow");
            return overflow;
        }
    }

    /** Another mod's block entity is a label as our plate is, as soon as it implements {@link StorageLabel}: read each time, blank and overflow too. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAddonsBlockIsALabel(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_681_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            fabricator(level, pos);
            put(level, pos.north(), Blocks.BARREL, new ItemStack(Items.STICK));
            put(level, pos.east(), Blocks.CHEST);
            BlockPos at = pos.east().below();
            level.setBlock(at, Blocks.BELL.defaultBlockState(), 2);
            BellLabel bell = new BellLabel(at, level.getBlockState(at));
            level.setBlockEntity(bell);
            TestEventListeners.WATCH_SORTED.add(pos);
            int iron = left(level, pos, Items.IRON_INGOT, 3), gold = left(level, pos, Items.GOLD_INGOT, 3);
            bell.item = Items.GOLD_INGOT;
            bell.overflow = true;
            int over = left(level, pos, Items.GOLD_INGOT, 2);
            bell.blank = true;
            int blank = left(level, pos, Items.DIAMOND, 1);
            List<String> told = told(pos);
            bell.blank = false;
            for (boolean overflow : new boolean[] {false, true}) {
                bell.overflow = overflow;
                ItemStack offered = new ItemStack(Items.EMERALD, 3);
                StorageLinks.put(level, pos, offered);
                helper.assertTrue(offered.getCount() == 3, "a label, overflow " + overflow + ", changed the stack that was put away: " + offered);
            }
            clear(level, pos);
            helper.assertTrue(iron == 0 && gold == 3 && over == 0 && blank == 0 && told.equals(List.of("LABEL 3 1, 0, 0", "OVERFLOW 2 1, 0, 0", "ANY 1 0, 0, -1")),
                    "a bell for iron left " + iron + " iron and " + gold + " gold (want 0 and 3), as an overflow for gold " + over + ", blank " + blank + " diamonds; told " + told);
            helper.succeed();
        });
    }

    /**
     * An addon's label that throws matches nothing and stops no put: every item is in one place after, whichever method failed, and one it
     * holds already still goes in.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAddonsLabelThatThrowsMatchesNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_701_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            fabricator(level, pos);
            Container barrel = put(level, pos.north(), Blocks.BARREL, new ItemStack(Items.STICK));
            Container chest = put(level, pos.east(), Blocks.CHEST, new ItemStack(Items.STONE));
            label(level, pos.north().above(), Direction.UP, new ItemStack(Items.DIAMOND), false);
            BlockPos at = pos.east().below();
            level.setBlock(at, Blocks.BELL.defaultBlockState(), 2);
            BellLabel bell = new BellLabel(at, level.getBlockState(at));
            level.setBlockEntity(bell);
            for (String method : List.of("labelledSide", "matches", "overflow")) {
                bell.broken = method;
                int iron = left(level, pos, Items.IRON_INGOT, 3), diamonds = left(level, pos, Items.DIAMOND, 3), stones = left(level, pos, Items.STONE, 3);
                helper.assertTrue(iron == 3 && held(chest, Items.IRON_INGOT) + held(barrel, Items.IRON_INGOT) == 0 && diamonds == 0 && held(barrel, Items.DIAMOND) == 3 && stones == 0
                        && held(chest, Items.STONE) == 4, "with " + method + " throwing: left " + iron + " of 3 iron, " + diamonds + " diamonds and " + stones + " stones, the chest holds "
                        + held(chest, Items.IRON_INGOT) + " iron and " + held(chest, Items.STONE) + " stones (want 0 and 4)");
                barrel.clearContent();
                barrel.setItem(0, new ItemStack(Items.STICK));
                chest.clearContent();
                chest.setItem(0, new ItemStack(Items.STONE));
            }
            bell.broken = "isBlank"; // what it is for can still be asked
            int iron = left(level, pos, Items.IRON_INGOT, 3);
            helper.assertTrue(iron == 0 && held(chest, Items.IRON_INGOT) == 3, "with isBlank throwing: left " + iron + " of 3 iron, the chest holds " + held(chest, Items.IRON_INGOT));
            clear(level, pos);
            helper.succeed();
        });
    }

    /** What is left of a put, and of an undo, is where it belongs before a listener hears of what went in. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aListenerIsToldOnceTheRestIsPlaced(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_702_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            fabricator(level, pos);
            oneSlot(level, pos.north(), new ItemStack(Items.IRON_INGOT, 60));
            TestEventListeners.WATCH_SORTED.add(pos);
            List<String> order = new java.util.ArrayList<>();
            StorageLinks.put(level, pos, new ItemStack(Items.IRON_INGOT, 5), rest -> order.add("rest " + rest.getCount() + ", told " + told(pos).size()));
            order.add("told " + told(pos).size());
            oneSlot(level, pos.north(), new ItemStack(Items.IRON_INGOT, 60));
            StorageLinks.putBack(level, pos, List.of(new ItemStack(Items.IRON_INGOT, 6), new ItemStack(Items.IRON_INGOT, 7)),
                    rest -> order.add("rest " + rest.getCount() + ", told " + told(pos).size()));
            order.add("told " + told(pos).size());
            clear(level, pos);
            helper.assertTrue(order.equals(List.of("rest 1, told 0", "told 1", "rest 2, told 0", "rest 7, told 0", "told 1")), "the order was " + order);
            helper.succeed();
        });
    }

    /** With {@code fabricator.sortStorage} off labels are not read and nothing is sorted: the nearest container with room takes it. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = OFF)
    public static void withSortingOffTheNearestContainerWithRoomTakesIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_682_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            fabricator(level, pos);
            Container barrel = put(level, pos.north(), Blocks.BARREL, new ItemStack(Items.STICK));
            put(level, pos.south(), Blocks.BARREL, new ItemStack(Items.IRON_INGOT));
            put(level, pos.east(), Blocks.CHEST);
            label(level, pos.east().above(), Direction.UP, new ItemStack(Items.IRON_INGOT), false);
            Config.FABRICATOR_SORT_STORAGE.set(false);
            List<Integer> left = Stream.of(Items.IRON_INGOT, Items.GOLD_INGOT).map(item -> left(level, pos, item, 3)).toList();
            Config.FABRICATOR_SORT_STORAGE.set(true);
            helper.assertTrue(left.equals(List.of(0, 0)) && held(barrel, Items.IRON_INGOT) == 3 && held(barrel, Items.GOLD_INGOT) == 3,
                    "with sorting off 3 iron and 3 gold should be in the nearest barrel: " + held(barrel, Items.IRON_INGOT) + " and " + held(barrel, Items.GOLD_INGOT) + ", left " + left);
            clear(level, pos);
            helper.succeed();
        });
    }

    @AfterBatch(batch = OFF)
    public static void sortAgain(ServerLevel level) {
        Config.FABRICATOR_SORT_STORAGE.set(Config.FABRICATOR_SORT_STORAGE.getDefault());
    }
}
