package com.voidreclaimer.debug.showcase.factory;

import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.machine.FreezingRecipe;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

/**
 * What a machine's supply chest holds: the inputs of every recipe of ours it runs, as {@code gametest/Rigs.recipes} picks them, enough
 * for a few runs of each. Items come as items, fluids as buckets.
 */
final class RecipeSupplies {
    /** How many runs of each recipe a chest holds. */
    static final int RUNS = 4;

    private RecipeSupplies() {}

    /** Every recipe of {@code type} that we ship, in a fixed order. */
    static List<RecipeHolder<?>> ours(Level level, RecipeType<?> type, Predicate<Recipe<?>> keep) {
        return level.getRecipeManager().getRecipes().stream()
                .filter(holder -> holder.value().getType() == type && holder.id().getNamespace().equals(VoidReclaimer.MOD_ID) && keep.test(holder.value()))
                .sorted(Comparator.comparing(holder -> holder.id().toString()))
                .<RecipeHolder<?>>map(holder -> holder)
                .toList();
    }

    static List<RecipeHolder<?>> ours(Level level, RecipeType<?> type) {
        return ours(level, type, recipe -> true);
    }

    /** The inputs of {@code recipes}, {@link #RUNS} runs of each, like items together. */
    static List<ItemStack> inputs(List<RecipeHolder<?>> recipes) {
        List<ItemStack> wanted = new ArrayList<>();
        for (RecipeHolder<?> holder : recipes) {
            Recipe<?> recipe = holder.value();
            List<Ingredient> items = recipe instanceof FreezingRecipe freezing ? List.of(freezing.ingredient()) : recipe.getIngredients();
            for (Ingredient ingredient : items) {
                ItemStack[] options = ingredient.getItems();
                if (options.length > 0 && !options[0].isEmpty()) {
                    add(wanted, options[0].copyWithCount(options[0].getCount() * RUNS));
                }
            }
            if (recipe instanceof ProcessingRecipe<?, ?> processing) {
                for (SizedFluidIngredient fluid : processing.getFluidIngredients()) {
                    FluidStack[] options = fluid.getFluids();
                    if (options.length == 0) {
                        continue;
                    }
                    Item bucket = options[0].getFluid().getBucket();
                    if (bucket != Items.AIR) {
                        add(wanted, new ItemStack(bucket, Math.max(1, (fluid.amount() * RUNS + 999) / 1000)));
                    }
                }
            }
        }
        return stacks(wanted);
    }

    /** Adds {@code stack} to {@code wanted}, onto a like stack if there is one. */
    static void add(List<ItemStack> wanted, ItemStack stack) {
        for (ItemStack held : wanted) {
            if (ItemStack.isSameItemSameComponents(held, stack)) {
                held.grow(stack.getCount());
                return;
            }
        }
        wanted.add(stack.copy());
    }

    /** {@code wanted} cut into stacks no bigger than each item stacks. */
    static List<ItemStack> stacks(List<ItemStack> wanted) {
        List<ItemStack> stacks = new ArrayList<>();
        for (ItemStack stack : wanted) {
            int left = stack.getCount();
            while (left > 0) {
                int take = Math.min(left, stack.getMaxStackSize());
                stacks.add(stack.copyWithCount(take));
                left -= take;
            }
        }
        return stacks;
    }
}
