package com.voidreclaimer.debug.showcase.factory;

import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.FabricatingRecipe;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/** The Fabricator on a hopper that empties its output into a chest beside it, and the inputs of an Electron Tube in the supply chest. */
final class FabricatorExhibit extends FactoryExhibit {
    private static final ResourceLocation TUBE = ResourceLocation.parse("create:electron_tube");
    private static final BlockPos FABRICATOR = new BlockPos(0, 1, 0);

    FabricatorExhibit() {
        super("fabricator", 5);
    }

    @Override
    public List<String> label() {
        return List.of(
                "Fabricator: crafting from what your body carries",
                "Take the items from the supply chest, then",
                "right-click it and queue an Electron Tube.",
                "It needs its milestone and dust: if you lack",
                "them, run /void_reclaimer showcase kit",
                "Set the creative energy block by it: 4x speed.",
                "What it makes goes down the hopper to the chest.");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        List<ItemStack> wanted = new ArrayList<>();
        RecipeHolder<FabricatingRecipe> tube = tube(level);
        if (tube != null) {
            for (SizedIngredient input : tube.value().inputs()) {
                ItemStack[] options = input.ingredient().getItems();
                if (options.length > 0) {
                    RecipeSupplies.add(wanted, options[0].copyWithCount(input.count() * RecipeSupplies.RUNS));
                }
            }
        }
        List<ItemStack> stacks = new ArrayList<>(RecipeSupplies.stacks(wanted));
        stacks.add(Supplies.creativeEnergy(1));
        return stacks;
    }

    /** The Fabricator's own recipe for an Electron Tube, or null if a datapack took it out. */
    static RecipeHolder<FabricatingRecipe> tube(ServerLevel level) {
        return Fabricator.ownRecipes(level).stream()
                .filter(holder -> BuiltInRegistries.ITEM.getKey(holder.value().result().getItem()).equals(TUBE))
                .findFirst().orElse(null);
    }

    @Override
    List<Placed> layout(Site site) {
        return List.of(new Placed(new BlockPos(0, 0, 0), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST)),
                new Placed(new BlockPos(1, 0, 0), Blocks.CHEST.defaultBlockState()),
                new Placed(FABRICATOR, ModBlocks.FABRICATOR.get().defaultBlockState()));
    }

    @Override
    List<String> problems(Site site) {
        List<String> problems = new ArrayList<>();
        if (!(site.level().getBlockEntity(site.at(FABRICATOR)) instanceof FabricatorBlockEntity fabricator)) {
            problems.add("no Fabricator at " + FABRICATOR.toShortString());
        } else if (!fabricator.jobs().isEmpty() || fabricator.storedEnergy() > 0) {
            problems.add("the Fabricator is not idle: " + fabricator.jobs().size() + " jobs, " + fabricator.storedEnergy() + " FE");
        }
        if (tube(site.level()) == null) {
            problems.add("no Fabricator recipe makes an Electron Tube, which the label offers");
        }
        return problems;
    }
}
