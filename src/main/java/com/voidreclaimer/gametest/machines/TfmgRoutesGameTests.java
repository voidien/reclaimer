package com.voidreclaimer.gametest.machines;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.machine.HeaterBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModFluids;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * TFMG's outputs as second routes into ours (the owner's answers of 2026-12-07, IDEA-006): its Coal Coke burns in a Heater, and
 * its Cooling Fluid fills the spout steps that ask for Coolant. Ours still works in both; nothing of TFMG's is required.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TfmgRoutesGameTests {
    private TfmgRoutesGameTests() {}

    private static void needTfmg(GameTestHelper helper) {
        if (!ModList.get().isLoaded("tfmg")) {
            helper.fail("TFMG is a required mod and is not loaded");
        }
    }

    /** A Heater under a Basin with something in it lights a piece of TFMG's Coal Coke, as it does Carbon Flakes. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHeaterBurnsTfmgCoalCoke(GameTestHelper helper) {
        needTfmg(helper);
        BlockPos pos = new BlockPos(221_500, 300, 8);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.HEATER.get().defaultBlockState(), 3);
            level.setBlock(pos.above(), AllBlocks.BASIN.getDefaultState(), 3);
            HeaterBlockEntity heater = (HeaterBlockEntity) level.getBlockEntity(pos);
            BasinBlockEntity basin = (BasinBlockEntity) level.getBlockEntity(pos.above());
            ItemStack coke = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tfmg", "coal_coke")), 3);
            helper.assertTrue(HeaterBlockEntity.isFuel(coke), "TFMG's Coal Coke is not Heater fuel");
            helper.assertTrue(heater.fuel().insertItem(0, coke, false).isEmpty(), "the Heater refused Coal Coke");
            basin.getInputInventory().insertItem(0, new ItemStack(Items.COBBLESTONE), false);
            helper.startSequence()
                    .thenExecuteAfter(10, () -> {
                        helper.assertTrue(heater.fuel().getStackInSlot(0).getCount() == 2 && heater.burningTicks() > 0,
                                "a Basin asked for heat and no piece of Coal Coke was lit: " + heater.fuel().getStackInSlot(0).getCount() + " left, "
                                        + heater.burningTicks() + " ticks burning");
                        basin.getInputInventory().extractItem(0, 64, false);
                        level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenSucceed();
        });
    }

    /** The Dyson Shell Truss Module's and the Quantum Receiver's spout steps take TFMG's Cooling Fluid as well as our Coolant. */
    @GameTest(template = "empty")
    public static void theCoolantSpoutStepsTakeTfmgCoolingFluid(GameTestHelper helper) {
        needTfmg(helper);
        Fluid tfmg = BuiltInRegistries.FLUID.get(ResourceLocation.fromNamespaceAndPath("tfmg", "cooling_fluid"));
        helper.assertTrue(BuiltInRegistries.FLUID.getKey(tfmg).getNamespace().equals("tfmg"), "no tfmg:cooling_fluid");
        Fluid ours = ModFluids.COOLANT_FLUID.source().get();
        var manager = helper.getLevel().getServer().getRecipeManager();
        for (String name : List.of("create/frame/dyson_shell_truss_module", "create/receiver/quantum_receiver")) {
            var holder = manager.byKey(VoidReclaimer.id(name)).orElse(null);
            helper.assertTrue(holder != null && holder.value() instanceof SequencedAssemblyRecipe, name + " did not load as a sequenced assembly");
            int spouts = 0;
            for (SequencedRecipe<?> step : ((SequencedAssemblyRecipe) holder.value()).getSequence()) {
                if (!(step.getRecipe() instanceof ProcessingRecipe<?, ?> processing) || processing.getFluidIngredients().isEmpty()) {
                    continue;
                }
                var input = processing.getFluidIngredients().get(0);
                if (!input.test(new FluidStack(ours, 1000))) {
                    continue;
                }
                spouts++;
                helper.assertTrue(input.test(new FluidStack(tfmg, 1000)), name + "'s Coolant step does not take TFMG's Cooling Fluid");
            }
            helper.assertTrue(spouts == 1, name + " has " + spouts + " Coolant steps, expected 1");
        }
        helper.succeed();
    }
}
