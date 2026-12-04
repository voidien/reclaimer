package com.voidreclaimer.gametest.machines;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.Rigs;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.machine.FreezingRecipe;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Rig {@code fan}: an Encased Fan blowing through a catalyst onto a Depot. Every recipe of ours a fan runs goes through it, in deep space;
 * blasting twice, over lava and over our Heater lit on Carbon Flakes, as survival has no lava (the survival run check of 2026-11-21).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FanRigGameTests {
    private static final BlockPos AREA = new BlockPos(224_000, 80, 0);
    private static final BlockPos MOTOR = new BlockPos(0, 1, 2);
    private static final BlockPos CATALYST = new BlockPos(2, 1, 2);
    private static final BlockPos DEPOT = new BlockPos(3, 1, 2);
    private static final int LIMIT = 300;

    private FanRigGameTests() {}

    /** A recipe, and what it needs in the air stream. */
    private record Job(String name, Ingredient input, ItemStack made, Block catalyst) {}

    private static void add(ServerLevel level, List<Job> jobs, RecipeType<?> type, Block catalyst) {
        level.getRecipeManager().getRecipes().stream()
                .filter(holder -> holder.value().getType() == type && holder.id().getNamespace().equals(VoidReclaimer.MOD_ID))
                .sorted(Comparator.comparing(holder -> holder.id().toString()))
                .forEach(holder -> jobs.add(job(level, holder, catalyst)));
    }

    private static boolean heater(Block catalyst) {
        return catalyst == com.voidreclaimer.registry.ModBlocks.HEATER.get();
    }

    private static Job job(ServerLevel level, RecipeHolder<?> holder, Block catalyst) {
        String name = holder.id().getPath() + (heater(catalyst) ? " over a Heater" : "");
        // Our own freezing recipe keeps its ingredient to itself, as nothing but the fan has needed it.
        return holder.value() instanceof FreezingRecipe freezing ? new Job(name, freezing.ingredient(), freezing.results().get(0), catalyst)
                : new Job(name, holder.value().getIngredients().get(0), holder.value().getResultItem(level.registryAccess()), catalyst);
    }

    /** All it holds now: what is in its hand, and what is waiting to come off. */
    private static List<ItemStack> held(DepotBlockEntity depot) {
        List<ItemStack> stacks = new ArrayList<>();
        var items = depot.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, depot.getBlockPos(), null);
        for (int slot = 0; slot < items.getSlots(); slot++) {
            if (!items.getStackInSlot(slot).isEmpty()) {
                stacks.add(items.getStackInSlot(slot));
            }
        }
        return stacks;
    }

    @GameTest(template = "empty", timeoutTicks = 1_800)
    public static void everyFanRecipeRunsOnARealFan(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, AREA, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Rigs.place(level, AREA, "fan");
            Rigs.turn(level, AREA.offset(MOTOR), 256);
            BlockPos catalyst = AREA.offset(CATALYST);
            DepotBlockEntity depot = (DepotBlockEntity) level.getBlockEntity(AREA.offset(DEPOT));
            List<Job> jobs = new ArrayList<>();
            add(level, jobs, AllRecipeTypes.SPLASHING.getType(), Blocks.WATER);
            add(level, jobs, RecipeType.BLASTING, Blocks.LAVA);
            add(level, jobs, RecipeType.BLASTING, com.voidreclaimer.registry.ModBlocks.HEATER.get());
            add(level, jobs, com.voidreclaimer.registry.ModRecipeTypes.FREEZING.get(), Blocks.POWDER_SNOW);
            Rigs.<Job>runAll(helper, jobs, LIMIT, Job::name,
                    job -> {
                        level.setBlock(catalyst, job.catalyst().defaultBlockState(), 3);
                        if (heater(job.catalyst())) {
                            level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, catalyst, null)
                                    .insertItem(0, new ItemStack(com.voidreclaimer.registry.ModMaterials.CARBON_FLAKES.get(), 2), false);
                        }
                        depot.setHeldItem(job.input().getItems()[0].copy());
                    },
                    job -> {
                        List<ItemStack> stacks = held(depot);
                        if (stacks.stream().anyMatch(job.input())) {
                            return null;
                        }
                        return stacks.stream().anyMatch(stack -> ItemStack.isSameItem(stack, job.made())) ? "" : "made " + stacks + ", wanted " + job.made();
                    },
                    job -> {
                        depot.setHeldItem(ItemStack.EMPTY);
                        if (heater(job.catalyst())) {
                            // Its fuel goes with it, not loose in the air the fan blows on.
                            level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, catalyst, null).extractItem(0, 64, false);
                        }
                        level.setBlock(catalyst, Blocks.AIR.defaultBlockState(), 3);
                    });
        });
    }
}
