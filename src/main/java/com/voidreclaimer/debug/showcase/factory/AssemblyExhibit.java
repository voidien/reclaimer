package com.voidreclaimer.debug.showcase.factory;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.kinetics.press.PressingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Site;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Sequenced Assembly of a Zero-G Precision Frame on a line made from its own recipe: a belt under a Deployer or a Press for each step of
 * each loop, in order, so the frame is made in one pass, as a player builds such a line. The blocks are the Ponder {@code assembly} rig's.
 * If the recipe is gone or takes a step the line can't do, the rig stands as it is.
 */
final class AssemblyExhibit extends FactoryExhibit {
    static final ResourceLocation RECIPE = VoidReclaimer.id("create/frame/zero_g_precision_frame");
    private static final Footprint ROOM = new Footprint(-16, -2, -12, 15, 12, 12);
    /** Where the line starts: the belt's first pulley, under the machines' motor. */
    static final BlockPos START = new BlockPos(-5, 0, 0);
    /** The longest belt Create builds. */
    private static final int MOST_STEPS = 18;

    AssemblyExhibit() {
        super("assembly", 16);
    }

    @Override
    public int span() {
        return 2;
    }

    @Override
    public Footprint bounds() {
        return ROOM;
    }

    @Override
    public List<String> label() {
        return List.of(
                "Sequenced Assembly: a Zero-G Precision Frame",
                "Scroll both creative motors up to 64 RPM",
                "Give each Deployer its part (right-click it);",
                "from the motors: Graphite, Sheet, Graphite,",
                "Sheet. Put a Micro-Alloy Sheet on the start",
                "of the belt: the frame comes off on the Depot.");
    }

    /** The recipe the line is made for, or null if a datapack took it out. */
    @Nullable
    static SequencedAssemblyRecipe recipe(Level level) {
        return level.getRecipeManager().byKey(RECIPE).map(holder -> holder.value() instanceof SequencedAssemblyRecipe sequenced ? sequenced : null).orElse(null);
    }

    /** Its steps, loop after loop, or null if the line can't do one of them. */
    @Nullable
    static List<Recipe<?>> steps(SequencedAssemblyRecipe recipe) {
        List<Recipe<?>> steps = new ArrayList<>();
        for (int loop = 0; loop < recipe.getLoops(); loop++) {
            for (SequencedRecipe<?> step : recipe.getSequence()) {
                if (!(step.getRecipe() instanceof DeployerApplicationRecipe) && !(step.getRecipe() instanceof PressingRecipe)) {
                    return null;
                }
                steps.add(step.getRecipe());
            }
        }
        return steps.size() <= MOST_STEPS ? steps : null;
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        SequencedAssemblyRecipe recipe = recipe(level);
        List<Recipe<?>> steps = recipe == null ? null : steps(recipe);
        if (steps == null) {
            return List.of();
        }
        List<ItemStack> wanted = new ArrayList<>();
        RecipeSupplies.add(wanted, recipe.getIngredient().getItems()[0].copyWithCount(RecipeSupplies.RUNS));
        for (Recipe<?> step : steps) {
            if (step instanceof DeployerApplicationRecipe deploying) {
                RecipeSupplies.add(wanted, deploying.getRequiredHeldItem().getItems()[0].copyWithCount(RecipeSupplies.RUNS));
            }
        }
        return RecipeSupplies.stacks(wanted);
    }

    @Override
    List<Placed> layout(Site site) {
        SequencedAssemblyRecipe recipe = recipe(site.level());
        List<Recipe<?>> steps = recipe == null ? null : steps(recipe);
        if (steps == null) {
            return RigParts.of(site, "assembly", CORNER);
        }
        BlockState deployer = RigParts.stateAt(site, "assembly", new BlockPos(1, 3, 2));
        BlockState press = RigParts.stateAt(site, "assembly", new BlockPos(2, 3, 2));
        int length = steps.size() + 2;
        List<Placed> blocks = new ArrayList<>();
        for (int x = 0; x <= length; x++) {
            for (int z = -1; z <= 1; z++) {
                blocks.add(new Placed(START.offset(x, 0, z), Blocks.SMOOTH_STONE.defaultBlockState()));
            }
        }
        // The rig's belt motor stands north of the belt facing south; here it stands south facing north, so 64 RPM, as the label says,
        // runs the belt east under the machines.
        blocks.add(new Placed(START.offset(0, 1, 1), RigParts.stateAt(site, "assembly", new BlockPos(0, 1, 1))
                .setValue(com.simibubi.create.content.kinetics.motor.CreativeMotorBlock.FACING, net.minecraft.core.Direction.NORTH)));
        // The belt from its start to its end, each segment beside the last.
        for (int x = 0; x < length; x++) {
            BlockPos part = new BlockPos(x == 0 ? 0 : x == length - 1 ? 3 : 1, 1, 2);
            blocks.add(new Placed(START.offset(x, 1, 0), RigParts.stateAt(site, "assembly", part)));
        }
        blocks.add(new Placed(START.offset(length, 1, 0), AllBlocks.DEPOT.getDefaultState()));
        blocks.add(new Placed(START.offset(0, 3, 0), RigParts.stateAt(site, "assembly", new BlockPos(0, 3, 2))));
        for (int i = 0; i < steps.size(); i++) {
            blocks.add(new Placed(START.offset(1 + i, 3, 0), steps.get(i) instanceof DeployerApplicationRecipe ? deployer : press));
        }
        return blocks;
    }

    @Override
    List<String> problems(Site site) {
        SequencedAssemblyRecipe recipe = recipe(site.level());
        if (recipe == null) {
            return List.of("no recipe " + RECIPE + ": the rig stands in its place");
        }
        return steps(recipe) == null ? List.of(RECIPE + " takes a step the line can't do: the rig stands in its place") : List.of();
    }
}
