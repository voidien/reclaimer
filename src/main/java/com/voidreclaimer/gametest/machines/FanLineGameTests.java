package com.voidreclaimer.gametest.machines;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.Rigs;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModMaterials;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Rig {@code fan_line}: the line that blasted Metallic Grains in the replay of 2026-11-24 (finding 28, row {@code n1124f-fan-line-word}),
 * run on a real Solar Tracker (deep space's sun turns it, at +16 RPM): the Encased Fan on the tracker's west end, so that it pulls, the lit
 * Heater two blocks out in its line and the Depot one block under the air's path between them. The Ponder scene {@code fan_line} is built on
 * this structure. The layouts that did nothing in the replay run beside it, and so does the fan on the tracker's other end, so what the scene
 * says about where the Depot goes is read from the game and not from a memory of Create.
 *
 * <p>Along the line, west to east, the rig has the Heater at x 1, the fan at x 3 (facing west) and the tracker at x 4. The air's path runs
 * at y 2; the Depot stands at y 1 under it, or at y 2 in it.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FanLineGameTests {
    /** Ticks given to the working line, and the ticks the others are watched for. */
    private static final int LIMIT = 600;

    private FanLineGameTests() {}

    /** The rig as the scene shows it: pulling, the Heater two blocks out, the Depot under the path between. */
    private static final int PULL_DEPOT_UNDER = 0;
    /** The replay's second layout: the Depot stands in the path itself, between the fan and the Heater. */
    private static final int PULL_DEPOT_IN_LINE = 1;
    /** The replay's first layout: the Heater next to the fan and the Depot beyond it, in the path. */
    private static final int PULL_HEATER_FIRST = 2;
    /** The fan on the tracker's other end, which pushes: the Heater next to it and the Depot beyond. */
    private static final int PUSH_HEATER_FIRST = 3;

    private static List<ItemStack> held(DepotBlockEntity depot) {
        List<ItemStack> stacks = new ArrayList<>();
        var items = depot.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, depot.getBlockPos(), null);
        for (int slot = 0; slot < items.getSlots(); slot++) {
            if (!items.getStackInSlot(slot).isEmpty()) {
                stacks.add(items.getStackInSlot(slot));
            }
        }
        return stacks;
    }

    private static void clear(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
    }

    /** Builds a layout, lights the Heater, puts Grains on the Depot and calls {@code check} each tick with the ticks gone and what the Depot holds. */
    private static void run(GameTestHelper helper, int x, int layout, BiFunction<Integer, List<ItemStack>, Boolean> check) {
        BlockPos area = new BlockPos(x, 80, 0);
        TestAreas.inLoadedArea(helper, area, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Rigs.place(level, area, "fan_line");
            BlockPos heater = area.offset(1, 2, 2);
            BlockPos depotAt = area.offset(2, 1, 2);
            switch (layout) {
                case PULL_DEPOT_UNDER -> { }
                case PULL_DEPOT_IN_LINE -> {
                    clear(level, depotAt);
                    depotAt = area.offset(2, 2, 2);
                    level.setBlock(depotAt, AllBlocks.DEPOT.getDefaultState(), 3);
                }
                case PULL_HEATER_FIRST -> {
                    clear(level, depotAt);
                    clear(level, heater);
                    heater = area.offset(2, 2, 2);
                    level.setBlock(heater, ModBlocks.HEATER.get().defaultBlockState(), 3);
                    depotAt = area.offset(1, 2, 2);
                    level.setBlock(depotAt, AllBlocks.DEPOT.getDefaultState(), 3);
                }
                case PUSH_HEATER_FIRST -> {
                    clear(level, depotAt);
                    clear(level, heater);
                    clear(level, area.offset(3, 2, 2));
                    level.setBlock(area.offset(5, 2, 2), AllBlocks.ENCASED_FAN.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.EAST), 3);
                    heater = area.offset(6, 2, 2);
                    level.setBlock(heater, ModBlocks.HEATER.get().defaultBlockState(), 3);
                    depotAt = area.offset(7, 2, 2);
                    level.setBlock(depotAt, AllBlocks.DEPOT.getDefaultState(), 3);
                }
            }
            level.getCapability(Capabilities.ItemHandler.BLOCK, heater, null).insertItem(0, new ItemStack(ModMaterials.CARBON_FLAKES.get(), 2), false);
            DepotBlockEntity depot = (DepotBlockEntity) level.getBlockEntity(depotAt);
            depot.setHeldItem(new ItemStack(ModMaterials.METALLIC_GRAINS.get()));
            watch(helper, depot, 1, check);
        });
    }

    /**
     * Looks at the Depot each tick and passes when {@code check} says so. Each look asks for the next with a new lambda, because this runs
     * inside a scheduled task: {@code onEachTick} there rehashes the map {@code GameTestInfo} is walking and crashes the server.
     */
    private static void watch(GameTestHelper helper, DepotBlockEntity depot, int ticks, BiFunction<Integer, List<ItemStack>, Boolean> check) {
        helper.runAfterDelay(1, () -> {
            if (check.apply(ticks, held(depot))) {
                helper.succeed();
            } else {
                watch(helper, depot, ticks + 1, check);
            }
        });
    }

    private static boolean made(List<ItemStack> stacks) {
        return stacks.stream().anyMatch(stack -> stack.is(ModMaterials.REFINED_METAL_NODULE.get()));
    }

    /** Passes once the Grains are blasted; fails when {@link #LIMIT} ticks go by first. */
    private static BiFunction<Integer, List<ItemStack>, Boolean> blasts(GameTestHelper helper) {
        return (ticks, stacks) -> {
            if (made(stacks)) {
                return true;
            }
            helper.assertTrue(ticks < LIMIT, "the Grains were not blasted in " + LIMIT + " ticks: " + stacks);
            return false;
        };
    }

    /** Passes after {@link #LIMIT} ticks with the Grains unblasted; fails the moment a nodule appears. */
    private static BiFunction<Integer, List<ItemStack>, Boolean> blastsNothing(GameTestHelper helper, String what) {
        return (ticks, stacks) -> {
            helper.assertTrue(!made(stacks), what + " blasted the Grains after " + ticks + " ticks: " + stacks);
            return ticks >= LIMIT;
        };
    }

    /** The replay's line: a pulling fan, a lit Heater two blocks out in its line, the Depot under the air's path between them: the Grains are blasted. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aPullingFanBlastsGrainsOnADepotUnderItsPathWithTheHeaterInLine(GameTestHelper helper) {
        run(helper, 231_000, PULL_DEPOT_UNDER, blasts(helper));
    }

    /** The second layout that did nothing: the Depot stands in the air's own line, between the fan and the Heater. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aDepotInTheAirsOwnLineBlastsNothing(GameTestHelper helper) {
        run(helper, 231_200, PULL_DEPOT_IN_LINE, blastsNothing(helper, "a Depot in the air's own line"));
    }

    /** The first layout that did nothing: the Heater next to the pulling fan and the Depot beyond it. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aHeaterBetweenThePullingFanAndTheDepotBlastsNothing(GameTestHelper helper) {
        run(helper, 231_400, PULL_HEATER_FIRST, blastsNothing(helper, "a Depot behind the Heater"));
    }

    /** The tracker's other end: the fan there pushes, so the Heater goes next to it and the Depot beyond, and the Grains are blasted. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aFanOnTheTrackersOtherEndPushesSoTheHeaterGoesFirst(GameTestHelper helper) {
        run(helper, 231_600, PUSH_HEATER_FIRST, blasts(helper));
    }
}
