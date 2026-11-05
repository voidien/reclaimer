package com.voidreclaimer.debug.showcase.factory;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.registry.ModRecipeTypes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

/**
 * The factory's machines that stand as their Ponder rigs do, each with what a visitor needs to run it: a hopper and chest to feed a
 * Basin, a Millstone or the wheels (items don't fall in deep space), pumps for the Electrolyzer, a projector reading the machine.
 */
final class Machines {
    private Machines() {}

    static RigExhibit electrolyzer() {
        return new RigExhibit("electrolyzer", 0, "electrolyzer", List.of(
                "Electrolyzer: Water into Oxygen and Hydrogen",
                "Scroll both creative motors up to 64 RPM",
                "Pour the chest's water into the far tank:",
                "a pump feeds it in, and the other pump",
                "draws the gas off into the near tank.",
                "Goggles show its three tanks."),
                Machines::pumps, Machines::pumpDrive, level -> Supplies.buckets(Fluids.WATER, 8), (site, plan) -> {});
    }

    /** The rig's pipes become pumps, both pushing north: from the water tank in, and from the machine out to the gas tank. */
    private static Map<BlockPos, BlockState> pumps(Site site) {
        BlockState pump = AllBlocks.MECHANICAL_PUMP.getDefaultState().setValue(PumpBlock.FACING, Direction.NORTH);
        return Map.of(new BlockPos(2, 1, 3), pump, new BlockPos(2, 1, 1), pump);
    }

    /** A cogwheel over each pump on one line with a shaft between, and their own motor at the line's end over the water tank. */
    private static List<Placed> pumpDrive(Site site) {
        BlockState cog = AllBlocks.COGWHEEL.getDefaultState().setValue(CogWheelBlock.AXIS, Direction.Axis.Z);
        return List.of(new Placed(new BlockPos(2, 2, 3), cog),
                new Placed(new BlockPos(2, 2, 2), AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, Direction.Axis.Z)),
                new Placed(new BlockPos(2, 2, 1), cog),
                new Placed(new BlockPos(2, 2, 4), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.NORTH)));
    }

    static RigExhibit spinner() {
        return new RigExhibit("spinner", 1, "spinner", List.of(
                "Spinner: High-Purity Graphite into Carbon Thread",
                "Scroll the creative motor up to 64 RPM",
                "Put the graphite in the chest on top;",
                "the thread comes out into the chest below."),
                RigExhibit::none, level -> List.of(new ItemStack(ModMaterials.HIGH_PURITY_GRAPHITE.get(), 16)));
    }

    static RigExhibit heater() {
        return new RigExhibit("heater", 3, "heater", List.of(
                "Heater: heat for a Basin with no Blaze",
                "Put Carbon Flakes in the Heater: heated.",
                "Creative energy beside it: superheated.",
                "Scroll the creative motor up to 64 RPM",
                "Put items in the chest by the Basin, pour",
                "fluids into the Basin, take results by hand."),
                site -> Map.of(), site -> RigExhibit.feeder(new BlockPos(3, 2, 2), Direction.WEST), level -> {
                    List<ItemStack> stacks = new ArrayList<>();
                    stacks.add(new ItemStack(ModMaterials.CARBON_FLAKES.get(), 16));
                    stacks.add(Supplies.creativeEnergy(1));
                    stacks.addAll(RecipeSupplies.inputs(mixing(level, HeatCondition.HEATED)));
                    stacks.addAll(RecipeSupplies.inputs(first(mixing(level, HeatCondition.SUPERHEATED))));
                    stacks.add(new ItemStack(Items.BUCKET, 4));
                    return stacks;
                }, (site, plan) -> {});
    }

    static RigExhibit quantumReceiver() {
        BlockPos projector = new BlockPos(5, 0, 2);
        return new RigExhibit("quantum_receiver", 4, "quantum_receiver", List.of(
                "Quantum Receiver: rotation from the Dyson Sphere",
                "It turns once the sphere has a Shell Truss:",
                "launch one from a Launch Complex, or run",
                "/void_reclaimer dyson set trusses 1",
                "It drives the fan; more trusses, more stress.",
                "The projector beside it reads the sphere."),
                site -> Map.of(), site -> List.of(RigExhibit.projector(projector)), level -> List.of(),
                (site, plan) -> RigExhibit.readout(site, plan, projector, "dyson"));
    }

    static RigExhibit press() {
        return depot("press", 8, "press", List.of(
                "Mechanical Press: our pressing recipes",
                "Scroll the creative motor up to 64 RPM",
                "Put an input from the chest on the Depot",
                "(right-click it), and take the result off."),
                level -> RecipeSupplies.inputs(RecipeSupplies.ours(level, AllRecipeTypes.PRESSING.getType())));
    }

    static RigExhibit fan() {
        return depot("fan", 9, "fan", List.of(
                "Encased Fan: washing, blasting and freezing",
                "Pour water, lava or powder snow between the",
                "glass: water washes, lava blasts, snow freezes.",
                "Scroll the creative motor up to 64 RPM",
                "Put an input from the chest on the Depot",
                "(right-click it), and take the result off."),
                level -> {
                    List<ItemStack> stacks = new ArrayList<>(List.of(new ItemStack(Items.WATER_BUCKET), new ItemStack(Items.LAVA_BUCKET),
                            new ItemStack(Items.POWDER_SNOW_BUCKET), new ItemStack(Items.BUCKET)));
                    List<RecipeHolder<?>> recipes = new ArrayList<>(RecipeSupplies.ours(level, AllRecipeTypes.SPLASHING.getType()));
                    recipes.addAll(RecipeSupplies.ours(level, RecipeType.BLASTING));
                    recipes.addAll(RecipeSupplies.ours(level, ModRecipeTypes.FREEZING.get()));
                    stacks.addAll(RecipeSupplies.inputs(recipes));
                    return stacks;
                });
    }

    static RigExhibit mixer() {
        return basin("mixer", 10, "mixer", new BlockPos(3, 1, 2), List.of(
                "Mechanical Mixer: our unheated mixing recipes",
                "Scroll the creative motor up to 64 RPM",
                "Put items in the chest by the Basin, pour",
                "fluids into the Basin from the buckets, and",
                "take results from it by hand or a bucket."),
                level -> RecipeSupplies.inputs(mixing(level, HeatCondition.NONE)));
    }

    static RigExhibit heatedMixer() {
        return basin("mixer_heated", 11, "mixer_heated", new BlockPos(3, 2, 2), List.of(
                "Heated mixing on a Blaze Burner",
                "Feed the Burner coal for heat, or a Blaze Cake",
                "for superheat (right-click it).",
                "Scroll the creative motor up to 64 RPM",
                "Put items in the chest by the Basin, pour",
                "fluids into the Basin from the buckets, and",
                "take results from it by hand or a bucket."),
                level -> {
                    List<ItemStack> stacks = new ArrayList<>(List.of(new ItemStack(Items.COAL, 32), Supplies.of("create:blaze_cake", 8)));
                    List<RecipeHolder<?>> recipes = new ArrayList<>(mixing(level, HeatCondition.HEATED));
                    recipes.addAll(mixing(level, HeatCondition.SUPERHEATED));
                    stacks.addAll(RecipeSupplies.inputs(recipes));
                    return stacks;
                });
    }

    static RigExhibit compactor() {
        return basin("compactor", 12, "compactor", new BlockPos(3, 1, 2), List.of(
                "Press over a Basin: our compacting recipes",
                "Scroll the creative motor up to 64 RPM",
                "Put items in the chest by the Basin, pour",
                "fluids into the Basin from the buckets, and",
                "take results from it by hand."),
                level -> RecipeSupplies.inputs(RecipeSupplies.ours(level, AllRecipeTypes.COMPACTING.getType())));
    }

    static RigExhibit millstone() {
        return new RigExhibit("millstone", 13, "millstone", List.of(
                "Millstone: our milling recipes",
                "Scroll the creative motor under it to 64 RPM",
                "Put the inputs in the chest on top; take",
                "what it grinds out with a right-click."),
                site -> RigExhibit.feeder(new BlockPos(2, 3, 2), Direction.DOWN),
                level -> RecipeSupplies.inputs(RecipeSupplies.ours(level, AllRecipeTypes.MILLING.getType())));
    }

    static RigExhibit crusher() {
        return new RigExhibit("crusher", 14, "crusher", List.of(
                "Crushing Wheels: our crushing recipes",
                "Each wheel has its own motor behind it:",
                "scroll the right one to 64 RPM and the left",
                "one to -64, so the wheels turn into each other.",
                "Put the inputs in the chest on top;",
                "what they crush comes out on the Depot."),
                site -> RigExhibit.feeder(new BlockPos(2, 3, 2), Direction.DOWN),
                level -> RecipeSupplies.inputs(RecipeSupplies.ours(level, AllRecipeTypes.CRUSHING.getType())));
    }

    static RigExhibit deployer() {
        return depot("deployer", 15, "deployer", List.of(
                "Deployer: our deploying recipes",
                "Scroll the creative motor up to 64 RPM",
                "Give the Deployer the part (right-click it),",
                "put the base from the chest on the Depot,",
                "and take the result off."),
                level -> RecipeSupplies.inputs(RecipeSupplies.ours(level, AllRecipeTypes.DEPLOYING.getType())));
    }

    /** A rig a visitor feeds by hand, through its Depot. */
    private static RigExhibit depot(String id, int slot, String rig, List<String> label, java.util.function.Function<ServerLevel, List<ItemStack>> supplies) {
        return new RigExhibit(id, slot, rig, label, RigExhibit::none, supplies);
    }

    /** A rig with a Basin, fed by a hopper at {@code feeder} pointing west into it, with buckets for what it makes. */
    private static RigExhibit basin(String id, int slot, String rig, BlockPos feeder, List<String> label, java.util.function.Function<ServerLevel, List<ItemStack>> inputs) {
        return new RigExhibit(id, slot, rig, label, site -> RigExhibit.feeder(feeder, Direction.WEST), level -> {
            List<ItemStack> stacks = new ArrayList<>(inputs.apply(level));
            stacks.add(new ItemStack(Items.BUCKET, 4));
            return stacks;
        });
    }

    /** Our mixing recipes that need {@code heat}. */
    static List<RecipeHolder<?>> mixing(ServerLevel level, HeatCondition heat) {
        return RecipeSupplies.ours(level, AllRecipeTypes.MIXING.getType(), recipe -> recipe instanceof BasinRecipe basin && basin.getRequiredHeat() == heat);
    }

    private static List<RecipeHolder<?>> first(List<RecipeHolder<?>> recipes) {
        return recipes.isEmpty() ? List.of() : List.of(recipes.get(0));
    }
}
