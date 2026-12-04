package com.voidreclaimer.gametest.machines;

import com.simibubi.create.AllItems;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.Rigs;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Rigs {@code mixer}, {@code mixer_heated} and {@code compactor}: every Basin recipe we ship runs on a real Basin, at the heat it
 * asks for. Items and fluids go in through the Basin's own handlers, as funnels and pipes do.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BasinRigGameTests {
    private static final int LIMIT = 120;

    private BasinRigGameTests() {}

    /**
     * A rig: where its motor and Basin stand, and what its burner burns, if it has one. With {@code heater}, our Heater stands where
     * the Blaze Burner was, on its fuel, or on Forge Energy when the fuel is empty.
     */
    private record Rig(String name, BlockPos area, BlockPos motor, BlockPos basin, BlockPos burner, ItemStack fuel, boolean heater) {
        Rig(String name, BlockPos area, BlockPos motor, BlockPos basin, BlockPos burner, ItemStack fuel) {
            this(name, area, motor, basin, burner, fuel, false);
        }
    }

    private static boolean holds(IItemHandler items, ItemStack wanted) {
        for (int slot = 0; slot < items.getSlots(); slot++) {
            if (ItemStack.isSameItem(items.getStackInSlot(slot), wanted)) {
                return true;
            }
        }
        return false;
    }

    private static boolean holds(IFluidHandler fluids, FluidStack wanted) {
        for (int tank = 0; tank < fluids.getTanks(); tank++) {
            FluidStack held = fluids.getFluidInTank(tank);
            if (FluidStack.isSameFluid(held, wanted) && held.getAmount() >= wanted.getAmount()) {
                return true;
            }
        }
        return false;
    }

    private static void run(GameTestHelper helper, Rig rig, RecipeType<?> type, HeatCondition heat) {
        TestAreas.inLoadedArea(helper, rig.area(), 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Rigs.place(level, rig.area(), rig.name());
            if (rig.heater()) {
                level.setBlock(rig.area().offset(rig.burner()), com.voidreclaimer.registry.ModBlocks.HEATER.get().defaultBlockState(), 3);
            }
            Rigs.turn(level, rig.area().offset(rig.motor()), 256);
            BlockPos at = rig.area().offset(rig.basin());
            BlockState basin = level.getBlockState(at);
            List<RecipeHolder<?>> recipes = Rigs.recipes(level, type).stream()
                    .filter(holder -> ((BasinRecipe) holder.value()).getRequiredHeat() == heat)
                    .toList();
            Rigs.<RecipeHolder<?>>runAll(helper, recipes, LIMIT, holder -> holder.id().getPath(),
                    holder -> {
                        BasinRecipe recipe = (BasinRecipe) holder.value();
                        if (rig.heater()) {
                            BlockPos heater = rig.area().offset(rig.burner());
                            if (rig.fuel().isEmpty()) {
                                level.getCapability(Capabilities.EnergyStorage.BLOCK, heater, null).receiveEnergy(com.voidreclaimer.Config.HEATER_FE_BUFFER.get(), false);
                            } else {
                                level.getCapability(Capabilities.ItemHandler.BLOCK, heater, null).insertItem(0, rig.fuel().copy(), false);
                            }
                        } else if (rig.burner() != null) {
                            BlockPos burner = rig.area().offset(rig.burner());
                            BlazeBurnerBlock.tryInsert(level.getBlockState(burner), level, burner, rig.fuel().copy(), false, true, false);
                        }
                        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
                        recipe.getIngredients().forEach(input -> helper.assertTrue(ItemHandlerHelper.insertItem(items, input.getItems()[0].copy(), false).isEmpty(), "the basin refused " + input));
                        IFluidHandler fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, at, null);
                        recipe.getFluidIngredients().forEach(input -> {
                            FluidStack fluid = input.getFluids()[0];
                            helper.assertTrue(fluids.fill(fluid.copy(), IFluidHandler.FluidAction.EXECUTE) == fluid.getAmount(), "the basin refused " + fluid.getHoverName().getString());
                        });
                    },
                    holder -> {
                        BasinRecipe recipe = (BasinRecipe) holder.value();
                        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
                        IFluidHandler fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, at, null);
                        boolean done = recipe.getRollableResultsAsItemStacks().stream().allMatch(result -> holds(items, result))
                                && recipe.getFluidResults().stream().allMatch(result -> holds(fluids, result));
                        return done ? "" : null;
                    },
                    holder -> {
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(at, basin, 3);
                    });
        });
    }

    /**
     * The Levitite Blend fed one item at a time, {@code gap} ticks apart (i095): a Basin starts the first recipe that matches, so the order
     * decides what comes out. The JEI note on the fluid ({@code jei.void_reclaimer.levitite_blend}) says what the two tests below pin. A
     * wrong pair fails: the blend where slurry is wanted, or the other way round. Where slurry is wanted it must also stay, and turn
     * into the blend once Carbon Flakes are put in with it.
     */
    private static void levititeFed(GameTestHelper helper, int x, Item first, Item second, int gap, boolean makesBlend) {
        Rig rig = heated(x, new ItemStack(Items.COAL_BLOCK));
        TestAreas.inLoadedArea(helper, rig.area(), 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Rigs.place(level, rig.area(), rig.name());
            Rigs.turn(level, rig.area().offset(rig.motor()), 256);
            BlockPos burner = rig.area().offset(rig.burner());
            BlazeBurnerBlock.tryInsert(level.getBlockState(burner), level, burner, rig.fuel().copy(), false, true, false);
            BlockPos at = rig.area().offset(rig.basin());
            IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
            IFluidHandler fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, at, null);
            List<FluidStack> blends = Rigs.recipes(level, AllRecipeTypes.MIXING.getType()).stream()
                    .filter(holder -> holder.id().getPath().endsWith("levitite_blend"))
                    .flatMap(holder -> ((BasinRecipe) holder.value()).getFluidResults().stream()).toList();
            helper.assertTrue(blends.size() == 1, "the Levitite Blend recipe's fluid results: " + blends);
            FluidStack blend = blends.get(0);
            ItemStack slurry = new ItemStack(com.voidreclaimer.registry.ModMaterials.SILICON_CARBIDE_SLURRY.get());
            helper.startSequence()
                    .thenIdle(60)
                    .thenExecute(() -> helper.assertTrue(ItemHandlerHelper.insertItem(items, new ItemStack(first), false).isEmpty(), "the basin refused the first item"))
                    .thenIdle(gap)
                    .thenExecute(() -> helper.assertTrue(ItemHandlerHelper.insertItem(items, new ItemStack(second), false).isEmpty(), "the basin refused the second item"))
                    .thenWaitUntil(() -> helper.assertTrue(makesBlend ? holds(fluids, blend) : holds(items, slurry),
                            makesBlend ? "no Levitite Blend after the powder and the dust" : "no Silicon-Carbide Slurry after the dust and the powder"))
                    // Whatever the other order would make has had time to show up by now: slurry alone made the blend within 200 ticks.
                    .thenIdle(makesBlend ? 100 : 300)
                    .thenExecute(() -> helper.assertTrue(makesBlend ? !holds(items, slurry) : !holds(fluids, blend) && holds(items, slurry),
                            makesBlend ? "slurry came out beside the blend" : "the hot Basin made the blend of the slurry by itself"))
                    .thenExecute(() -> {
                        if (!makesBlend) {
                            helper.assertTrue(ItemHandlerHelper.insertItem(items, new ItemStack(com.voidreclaimer.registry.ModMaterials.CARBON_FLAKES.get()), false).isEmpty(),
                                    "the basin refused the Carbon Flakes");
                        }
                    })
                    .thenWaitUntil(() -> helper.assertTrue(holds(fluids, blend) && !holds(items, slurry), "no Levitite Blend of the slurry and the Carbon Flakes"))
                    .thenSucceed();
        });
    }

    /** The powder first, the dust a hopper's 8 ticks later: the powder waits in the Basin, and the dust joins it. */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void aHeatedBasinFedThePowderFirstMakesLevititeBlend(GameTestHelper helper) {
        levititeFed(helper, 217_500, com.voidreclaimer.registry.ModMaterials.FINE_CARBON_POWDER.get(),
                com.voidreclaimer.registry.ModMaterials.PURE_SILICON_DUST.get(), 8, true);
    }

    /**
     * The dust first, the powder 40 ticks later: the dust alone has melted into Liquid Silicon by then, and the powder makes slurry of
     * that. The slurry stays slurry in the hot Basin (the owner's answer of 2026-11-23, n1123h-slurry-levitite: from 2026-11-13 the heat
     * alone made Levitite Blend of it, and ate the slurry mixed there for tiles) until Carbon Flakes join it: then it is the blend.
     */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void aHeatedBasinFedTheDustFirstMakesSlurryThatStaysUntilCarbonFlakesJoinIt(GameTestHelper helper) {
        levititeFed(helper, 217_700, com.voidreclaimer.registry.ModMaterials.PURE_SILICON_DUST.get(),
                com.voidreclaimer.registry.ModMaterials.FINE_CARBON_POWDER.get(), 40, false);
    }

    private static Rig plain(int x) {
        return new Rig("mixer", new BlockPos(x, 80, 0), new BlockPos(1, 4, 2), new BlockPos(2, 1, 2), null, ItemStack.EMPTY);
    }

    private static Rig heated(int x, ItemStack fuel) {
        return new Rig("mixer_heated", new BlockPos(x, 80, 0), new BlockPos(1, 5, 2), new BlockPos(2, 2, 2), new BlockPos(2, 1, 2), fuel);
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void everyUnheatedMixingRecipeRuns(GameTestHelper helper) {
        run(helper, plain(198_000), AllRecipeTypes.MIXING.getType(), HeatCondition.NONE);
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void everyHeatedMixingRecipeRuns(GameTestHelper helper) {
        run(helper, heated(199_000, new ItemStack(Items.COAL_BLOCK)), AllRecipeTypes.MIXING.getType(), HeatCondition.HEATED);
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void everySuperheatedMixingRecipeRuns(GameTestHelper helper) {
        run(helper, heated(200_000, AllItems.BLAZE_CAKE.asStack()), AllRecipeTypes.MIXING.getType(), HeatCondition.SUPERHEATED);
    }

    /** Our Heater in the Blaze Burner's place, on Carbon Flakes: Create takes it as heated. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void everyHeatedMixingRecipeRunsOnAHeater(GameTestHelper helper) {
        Rig burner = heated(205_000, ItemStack.EMPTY);
        run(helper, new Rig(burner.name(), burner.area(), burner.motor(), burner.basin(), burner.burner(),
                new ItemStack(com.voidreclaimer.registry.ModMaterials.CARBON_FLAKES.get(), 2), true), AllRecipeTypes.MIXING.getType(), HeatCondition.HEATED);
    }

    /** Our Heater on Forge Energy alone: Create takes it as superheated. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void everySuperheatedMixingRecipeRunsOnAHeater(GameTestHelper helper) {
        Rig burner = heated(207_000, ItemStack.EMPTY);
        run(helper, new Rig(burner.name(), burner.area(), burner.motor(), burner.basin(), burner.burner(), ItemStack.EMPTY, true),
                AllRecipeTypes.MIXING.getType(), HeatCondition.SUPERHEATED);
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void everyCompactingRecipeRuns(GameTestHelper helper) {
        Rig rig = new Rig("compactor", new BlockPos(201_000, 80, 0), new BlockPos(0, 3, 2), new BlockPos(2, 1, 2), null, ItemStack.EMPTY);
        run(helper, rig, AllRecipeTypes.COMPACTING.getType(), HeatCondition.NONE);
    }
}
