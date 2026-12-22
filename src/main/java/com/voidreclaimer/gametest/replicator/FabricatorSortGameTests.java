package com.voidreclaimer.gametest.replicator;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.StorageLabelBlock;
import com.voidreclaimer.fabricator.StorageLinks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code fabricator sort} names the container a real put then uses, and moves nothing itself ({@code fabricator/FabricatorSort}). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FabricatorSortGameTests {
    private FabricatorSortGameTests() {}

    private static void clear(ServerLevel level, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 3, 3))) {
            if (level.getBlockEntity(at) instanceof Clearable old) {
                old.clearContent();
            }
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /** A barrel at {@code at} with {@code first} in it and, when {@code full}, stone in every other slot. */
    private static void barrel(ServerLevel level, BlockPos at, ItemStack first, boolean full) {
        if (level.getBlockEntity(at) instanceof Clearable old) {
            old.clearContent();
        }
        level.setBlock(at, Blocks.BARREL.defaultBlockState(), 3);
        Container barrel = (Container) level.getBlockEntity(at);
        barrel.setItem(0, first);
        for (int slot = 1; full && slot < barrel.getContainerSize(); slot++) {
            barrel.setItem(slot, new ItemStack(Items.STONE, 64));
        }
    }

    private static void label(ServerLevel level, BlockPos on, ItemStack filter, boolean overflow) {
        level.setBlock(on.above(), ModBlocks.STORAGE_LABEL.get().defaultBlockState().setValue(StorageLabelBlock.FACING, Direction.UP).setValue(StorageLabelBlock.OVERFLOW, overflow), 3);
        BlockEntityBehaviour.get(level.getBlockEntity(on.above()), FilteringBehaviour.TYPE).setFilter(filter);
    }

    /** How many of {@code item} each side's container holds, in the order of the directions; 0 where there is none. */
    private static List<Integer> held(ServerLevel level, BlockPos pos, Item item) {
        return IntStream.range(0, 6).map(side -> level.getBlockEntity(pos.relative(Direction.values()[side])) instanceof Container container ? container.countItem(item) : 0).boxed().toList();
    }

    /**
     * Asks where one {@code item} goes, then puts one in: the first line names the container that then gained it, or the item is left over and
     * the line says {@code words}. The asking itself moves nothing and tells nobody of a put.
     */
    private static List<String> agrees(GameTestHelper helper, ServerLevel level, BlockPos pos, Item item, @javax.annotation.Nullable Direction side, String words) {
        List<Integer> before = held(level, pos, item);
        TestEventListeners.SORTED.removeIf(event -> event.getSource().equals(pos));
        TestEventListeners.WATCH_SORTED.add(pos);
        List<String> lines = TestCommands.run(level.getServer().createCommandSourceStack().withLevel(level).withPermission(2),
                "void_reclaimer fabricator sort " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item));
        boolean told = TestEventListeners.SORTED.stream().anyMatch(event -> event.getSource().equals(pos));
        TestEventListeners.WATCH_SORTED.remove(pos);
        List<Integer> asked = held(level, pos, item);
        int left = StorageLinks.put(level, pos, new ItemStack(item)).getCount();
        List<Integer> after = held(level, pos, item);
        TestEventListeners.SORTED.removeIf(event -> event.getSource().equals(pos));
        helper.assertTrue(asked.equals(before) && !told, "asking about " + item + " moved items, from " + before + " to " + asked + ", or told of a put: " + told);
        Direction went = null;
        for (int i = 0; i < 6; i++) {
            if (after.get(i) > before.get(i)) {
                went = Direction.values()[i];
            }
        }
        helper.assertTrue(went == side && left == (side == null ? 1 : 0), "a put of " + item + " went " + went + " with " + left + " left, so this case is not the one meant: " + side);
        String first = lines.isEmpty() ? "" : lines.getFirst();
        helper.assertTrue(first.contains(side == null ? "goes nowhere" : "goes into Barrel at " + pos.relative(side).toShortString() + ",") && first.contains(words),
                "a put of " + item + " went " + went + ", and the command said: " + lines);
        return lines;
    }

    /** By a label, by what a container holds, by an overflow label, to an empty one, to any with room, and nowhere for each of the three reasons. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theContainerItNamesIsTheOneAPutUses(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_721_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 1, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            agrees(helper, level, pos, Items.IRON_INGOT, null, "No storage here for");
            barrel(level, pos.north(), new ItemStack(Items.GOLD_INGOT), false);
            agrees(helper, level, pos, Items.STICK, Direction.NORTH, "any with room");
            barrel(level, pos.north(), new ItemStack(Items.GOLD_INGOT), false);
            barrel(level, pos.south(), new ItemStack(Items.GOLD_INGOT), false);
            barrel(level, pos.west(), new ItemStack(Items.DIAMOND), false);
            barrel(level, pos.east(), new ItemStack(Items.COBBLESTONE), false);
            label(level, pos.east(), new ItemStack(Items.IRON_INGOT), false);
            agrees(helper, level, pos, Items.IRON_INGOT, Direction.EAST, "its label is for it");
            agrees(helper, level, pos, Items.DIAMOND, Direction.WEST, "it holds some already");
            agrees(helper, level, pos, Items.EMERALD, null, "No container takes");
            label(level, pos.south(), ItemStack.EMPTY, true);
            List<String> lines = agrees(helper, level, pos, Items.GOLD_INGOT, Direction.NORTH, "it holds some already");
            List<String> containers = lines.subList(lines.size() - 4, lines.size());
            List<String> want = List.of("1. Barrel at " + pos.north().toShortString() + ": it holds some already: takes it",
                    "2. Barrel at " + pos.south().toShortString() + ", label [On: Barrel; Overflow: takes what has no other place]: it holds some already: asked only when those above are full",
                    "3. Barrel at " + pos.west().toShortString() + ": never asked, it has no label and holds only other items",
                    "4. Barrel at " + pos.east().toShortString() + ", label [On: Barrel; For: Iron Ingot]: never asked, its label is not for it and it holds none");
            helper.assertTrue(containers.stream().map(String::strip).toList().equals(want), "the containers are listed as " + containers);
            agrees(helper, level, pos, Items.EMERALD, Direction.SOUTH, "its overflow label takes it");
            barrel(level, pos.south(), ItemStack.EMPTY, false);
            level.setBlock(pos.south().above(), Blocks.AIR.defaultBlockState(), 3);
            agrees(helper, level, pos, Items.STICK, Direction.SOUTH, "it is empty and has no label");
            barrel(level, pos.east(), new ItemStack(Items.IRON_INGOT, 64), true);
            List<String> full = agrees(helper, level, pos, Items.IRON_INGOT, null, "No room left for");
            helper.assertTrue(full.stream().anyMatch(line -> line.contains("1. Barrel at " + pos.east().toShortString()) && line.endsWith(": full")), "the full one is listed as " + full);
            clear(level, pos);
            helper.succeed();
        });
    }
}
