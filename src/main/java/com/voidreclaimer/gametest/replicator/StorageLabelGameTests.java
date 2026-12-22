package com.voidreclaimer.gametest.replicator;

import com.simibubi.create.AllItems;
import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.StorageLabelBlock;
import com.voidreclaimer.fabricator.StorageLabelBlockEntity;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.api.KeptItemsGameTests;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Storage Label as a block: what a hand, a wrench, a save and a break do to its filter and its overflow mark. What it sorts: {@link StorageLabelSortingGameTests}.
 * Aboard a ship: {@code StorageLabelShipGameTests}; a computer: {@code CCStorageLabelGameTests}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StorageLabelGameTests {
    private StorageLabelGameTests() {}

    /** A real List Filter with a name, so a copy that loses its components shows. */
    private static ItemStack listFilter() {
        ItemStack list = new ItemStack(AllItems.FILTER.get());
        list.set(DataComponents.CUSTOM_NAME, Component.literal("Ores"));
        return list;
    }

    /** Whether it is {@link #listFilter}: by its item and name, since Create takes the (empty) enchantments and attributes off any stack in a slot. */
    private static boolean isListFilter(ItemStack stack) {
        return stack.is(AllItems.FILTER.get()) && stack.getCount() == 1 && Component.literal("Ores").equals(stack.get(DataComponents.CUSTOM_NAME));
    }

    private static StorageLabelBlockEntity set(ServerLevel level, BlockPos pos, Direction facing) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, ModBlocks.STORAGE_LABEL.get().defaultBlockState().setValue(StorageLabelBlock.FACING, facing), 3);
        return (StorageLabelBlockEntity) level.getBlockEntity(pos);
    }

    private static StorageLabelBlockEntity load(ServerLevel level, BlockPos pos, BlockState state, CompoundTag saved) {
        return (StorageLabelBlockEntity) BlockEntity.loadStatic(pos, state, saved, level.registryAccess());
    }

    private static int lying(ServerLevel level, BlockPos pos, net.minecraft.world.item.Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(6), e -> e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    private static void sweep(ServerLevel level, BlockPos pos) {
        level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(6)).forEach(Entity::discard);
    }

    /**
     * Saved and loaded, a label holds the filter it had, components and all, and the overflow mark. A filter of a gone mod, or one with a
     * gone mod's component, is kept as saved and written back unchanged, the label blank meanwhile and the client told nothing of it; it is the
     * filter again once it can be read. Broken, the label's own item carries what can't be read, and gives it back when it is set down.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLabelKeepsItsFilterAndOverflowThroughAReload(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_611_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var registries = level.registryAccess();
            sweep(level, pos);
            StorageLabelBlockEntity label = set(level, pos, Direction.EAST);
            helper.assertTrue(label.filter().isEmpty() && !label.overflow(), "a new label is not blank: " + label.filter() + ", overflow " + label.overflow());
            com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour.get(label,
                    com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour.TYPE).setFilter(listFilter());
            StorageLabelBlock.setOverflow(level, pos, level.getBlockState(pos), true);
            helper.assertTrue(level.getBlockEntity(pos) == label && isListFilter(label.filter()), "the overflow mark touched the filter: " + label.filter());
            StorageLabelBlockEntity back = load(level, pos, level.getBlockState(pos), label.saveWithFullMetadata(registries));
            helper.assertTrue(isListFilter(back.filter()) && back.overflow(), "loaded, it shows " + back.filter() + ", overflow " + back.overflow());

            for (CompoundTag gone : List.of(KeptItemsGameTests.gone("gone_mod:part"), KeptItemsGameTests.goneComponent("create:filter"))) {
                CompoundTag saved = label.saveWithFullMetadata(registries);
                saved.put("Filter", gone.copy());
                StorageLabelBlockEntity kept = load(level, pos, level.getBlockState(pos), saved);
                helper.assertTrue(kept.filter().isEmpty(), "a filter that can't be read whole shows as " + kept.filter() + ": " + gone);
                CompoundTag again = kept.saveWithFullMetadata(registries);
                kept = load(level, pos, level.getBlockState(pos), again);
                helper.assertTrue(kept.saveWithFullMetadata(registries).getList("kept_filter", 10).equals(again.getList("kept_filter", 10))
                        && again.getList("kept_filter", 10).size() == 1 && again.getList("kept_filter", 10).getCompound(0).equals(gone),
                        "not kept as saved over two saves: " + again);
                helper.assertTrue(!kept.getUpdateTag(registries).contains("kept_filter"), "the client is told what the label keeps: " + kept.getUpdateTag(registries));
            }
            // Readable again (its mod is back): it is the filter, and nothing stays kept. A plain one beside another filter was a ghost, and goes.
            CompoundTag returned = set(level, pos, Direction.EAST).saveWithFullMetadata(registries);
            net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
            list.add(listFilter().save(registries));
            list.add(new ItemStack(Items.DIAMOND).save(registries));
            returned.put("kept_filter", list);
            StorageLabelBlockEntity read = load(level, pos, level.getBlockState(pos), returned);
            helper.assertTrue(isListFilter(read.filter()) && !read.saveWithFullMetadata(registries).contains("kept_filter"),
                    "a kept filter that can be read again: shows " + read.filter() + ", saved " + read.saveWithFullMetadata(registries));

            // The first label's List Filter dropped when it was replaced above, as it should.
            sweep(level, pos);
            StorageLabelBlockEntity placed = set(level, pos, Direction.EAST);
            placed.keptLists().get(0).keep().accept(List.of(KeptItemsGameTests.gone("gone_mod:part")));
            level.destroyBlock(pos, true);
            var items = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(6));
            helper.assertTrue(items.size() == 1 && items.get(0).getItem().is(ModItems.STORAGE_LABEL.get()) && items.get(0).getItem().has(ModDataComponents.KEPT_UNREAD.get()),
                    "broken with a filter it can't read, the label drops " + items.stream().map(ItemEntity::getItem).toList());
            StorageLabelBlockEntity down = set(level, pos, Direction.EAST);
            down.applyComponentsFromItemStack(items.get(0).getItem());
            helper.assertTrue(down.keptLists().get(0).kept().get().equals(List.of(KeptItemsGameTests.gone("gone_mod:part"))), "set down again it keeps " + down.keptLists().get(0).kept().get());
            down.clearContent();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            sweep(level, pos);
            helper.succeed();
        });
    }

    /**
     * By hand, through the game's own clicks: placed on a chest's side the label faces away from it and speaks for it. A plain item clicked
     * anywhere on its face is shown and stays in the hand; a List Filter is taken from the hand; a wrench on the very same spot flips the
     * overflow mark, there and back, and leaves the filter; an empty hand takes the List Filter back out. With its chest gone the
     * label stays, and broken it drops itself and its filter item once, and never a plain item's ghost.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHandSetsTheFilterAndAWrenchFlipsTheOverflow(GameTestHelper helper) {
        BlockPos chest = new BlockPos(1_612_000, 80, 0);
        BlockPos pos = chest.east();
        TestAreas.inLoadedArea(helper, chest, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            sweep(level, pos);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 2.5, pos.getY(), pos.getZ() + 0.5);
            try {
                player.getInventory().clearContent();
                // Sneaking, as on any chest: a plain click opens it.
                player.setShiftKeyDown(true);
                click(player, level, new ItemStack(ModItems.STORAGE_LABEL.get()), new BlockHitResult(Vec3.atCenterOf(chest).add(0.45, 0, 0), Direction.EAST, chest, false));
                player.setShiftKeyDown(false);
                BlockState state = level.getBlockState(pos);
                helper.assertTrue(state.is(ModBlocks.STORAGE_LABEL.get()) && state.getValue(StorageLabelBlock.FACING) == Direction.EAST
                        && StorageLabelBlock.labelled(pos, state).equals(chest), "placed on the chest's east side: " + state);
                StorageLabelBlockEntity label = (StorageLabelBlockEntity) level.getBlockEntity(pos);
                BlockHitResult corner = new BlockHitResult(new Vec3(pos.getX() + 0.125, pos.getY() + 0.1, pos.getZ() + 0.9), Direction.EAST, pos, false);
                BlockHitResult middle = new BlockHitResult(new Vec3(pos.getX() + 0.125, pos.getY() + 0.5, pos.getZ() + 0.5), Direction.EAST, pos, false);

                ItemStack left = click(player, level, new ItemStack(Items.IRON_INGOT, 3), corner);
                helper.assertTrue(label.filter().is(Items.IRON_INGOT) && !label.holdsFilterItem() && left.getCount() == 3,
                        "clicked with 3 iron at a corner it shows " + label.filter() + " and the hand holds " + left);
                left = click(player, level, listFilter(), middle);
                helper.assertTrue(isListFilter(label.filter()) && label.holdsFilterItem() && left.isEmpty(),
                        "clicked with a List Filter it shows " + label.filter() + " and the hand holds " + left);

                for (boolean overflow : new boolean[] {true, false, true}) {
                    click(player, level, new ItemStack(AllItems.WRENCH.get()), middle);
                    helper.assertTrue(label.overflow() == overflow && level.getBlockState(pos).getValue(StorageLabelBlock.OVERFLOW) == overflow
                            && isListFilter(label.filter()) && level.getBlockState(pos).getValue(StorageLabelBlock.FACING) == Direction.EAST,
                            "a wrench should leave overflow " + overflow + ": " + level.getBlockState(pos) + ", filter " + label.filter());
                }
                player.getInventory().clearContent();
                click(player, level, ItemStack.EMPTY, middle);
                helper.assertTrue(label.filter().isEmpty() && player.getInventory().countItem(AllItems.FILTER.get()) == 1,
                        "an empty hand should take the List Filter out: it shows " + label.filter() + ", the pockets hold " + player.getInventory().countItem(AllItems.FILTER.get()));

                level.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(level.getBlockState(pos).is(ModBlocks.STORAGE_LABEL.get()), "with its chest gone the label is " + level.getBlockState(pos));
                click(player, level, new ItemStack(Items.IRON_INGOT), middle);
                level.destroyBlock(pos, true);
                helper.assertTrue(lying(level, pos, ModItems.STORAGE_LABEL.get()) == 1 && lying(level, pos, Items.IRON_INGOT) == 0,
                        "broken showing plain iron: " + lying(level, pos, ModItems.STORAGE_LABEL.get()) + " labels and " + lying(level, pos, Items.IRON_INGOT) + " iron lie there");
                sweep(level, pos);
                set(level, pos, Direction.EAST);
                click(player, level, listFilter(), middle);
                level.destroyBlock(pos, true);
                helper.assertTrue(lying(level, pos, ModItems.STORAGE_LABEL.get()) == 1 && lying(level, pos, AllItems.FILTER.get()) == 1,
                        "broken with a List Filter: " + lying(level, pos, ModItems.STORAGE_LABEL.get()) + " labels and " + lying(level, pos, AllItems.FILTER.get()) + " filters lie there");
            } finally {
                TestPlayers.remove(player);
                sweep(level, pos);
            }
            helper.succeed();
        });
    }

    /** A click with {@code held} at {@code hit}, as the server runs one; what the main hand holds after it. */
    private static ItemStack click(ServerPlayer player, ServerLevel level, ItemStack held, BlockHitResult hit) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        return player.getMainHandItem();
    }

    /** On a Create contraption a label goes with the block it is on, without glue, and holds nothing else to it: Create asks each face. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLabelGoesWithItsContainerOnAContraption(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_615_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            for (Direction facing : Direction.values()) {
                set(level, pos, facing);
                for (Direction side : Direction.values()) {
                    boolean attached = BlockMovementChecks.isBlockAttachedTowards(level.getBlockState(pos), level, pos, side);
                    helper.assertTrue(attached == (side == facing.getOpposite()), "a label facing " + facing + " is attached toward " + side + ": " + attached);
                }
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }
}
