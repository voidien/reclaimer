package com.voidreclaimer.fabricator;

import com.voidreclaimer.Config;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.replicator.RecipeInputs;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * What a Fabricator's recipes are to the tree planner ({@link TreePlanner}), and what a whole tree comes to (Fabricator step 3, the
 * owner's answers of 2026-11-14: "ask for an item and a count, and the whole tree is shown first and queued all or nothing", "trees use
 * saved patterns only"): the planner's patterns from the recipes a Fabricator has saved patterns for, what is held, and from a plan the
 * items to pay, what the job makes and what it costs in body energy, time and dust. It changes nothing and holds no player, so a client
 * can quote a tree for its screen and the server quotes it again when it queues one ({@link Fabricator#queueTree}).
 */
public final class TreeRecipes {
    /** The most runs a tree may have. A tree is one job, paid and made as one, so it is held to what one job could reasonably be. */
    public static final int MOST_RUNS = 512;

    private TreeRecipes() {}

    /** A recipe a pattern names, as the planner sees it, and what one run of it costs. */
    public record Known(RecipeHolder<?> holder, TreePlanner.Pattern pattern, float energy, int ticks, DustCost dust) {}

    /** One line of a tree: {@code runs} runs of {@code known}. */
    public record Used(Known known, long runs) {}

    /** What a tree asked for comes to. */
    public sealed interface Quote {
        /**
         * The tree can be made and paid.
         *
         * @param pay     what to take from what is held, as slots of the row the quote was made over
         * @param results what the one job makes: the item asked for with what was made beyond it, and the surplus
         * @param root    the recipe of the item asked for, the one the job is named for
         */
        record Ready(TreePlanner.Plan plan, List<Used> steps, RecipeInputs.Plan pay, List<ItemStack> results, ResourceLocation root,
                     float energy, int ticks, DustCost dust) implements Quote {}

        /** The planner could not plan it: no pattern makes something short, the patterns loop, or it is too big. */
        record Cannot(TreePlanner.Result why) implements Quote {}

        /** What it makes would not fit the Fabricator's output. */
        record NoRoom() implements Quote {}

        /** The row has not what the plan takes from it (a stack that can't be used as a part, such as one worn or named). */
        record Short() implements Quote {}
    }

    /** An item's registry id, as the planner names it. */
    public static String idOf(ItemStack stack) {
        return idOf(stack.getItem());
    }

    public static String idOf(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    private static List<String> idsOf(Ingredient ingredient) {
        List<String> ids = new ArrayList<>();
        for (ItemStack stack : ingredient.getItems()) {
            String id = idOf(stack);
            if (!ids.contains(id)) {
                ids.add(id);
            }
        }
        return ids;
    }

    /**
     * Recipe {@code id} as the planner sees it, or null when the Fabricator runs no such recipe or it makes nothing. A crafting recipe takes
     * one of each ingredient's items for each place of its grid and gives back what its ingredients leave (the bucket of a cake's milk);
     * one of the Fabricator's own takes its counts, and what it makes beyond its first result is extra.
     */
    @Nullable
    public static Known of(Level level, ResourceLocation id) {
        RecipeHolder<FabricatingRecipe> own = Fabricator.fabricating(level, id);
        if (own != null) {
            FabricatingRecipe recipe = own.value();
            if (recipe.results().isEmpty() || recipe.results().get(0).isEmpty()) {
                return null;
            }
            ItemStack first = recipe.results().get(0);
            List<TreePlanner.Made> extras = new ArrayList<>();
            for (ItemStack other : recipe.results().subList(1, recipe.results().size())) {
                if (!other.isEmpty()) {
                    extras.add(new TreePlanner.Made(idOf(other), other.getCount()));
                }
            }
            List<TreePlanner.Input> inputs = new ArrayList<>();
            for (SizedIngredient input : recipe.inputs()) {
                List<String> items = idsOf(input.ingredient());
                if (items.isEmpty() || input.count() < 1) {
                    return null;
                }
                inputs.add(new TreePlanner.Input(items, input.count()));
            }
            return new Known(own, new TreePlanner.Pattern(id.toString(), idOf(first), first.getCount(), extras, inputs), recipe.energy(), recipe.ticks(), recipe.cost());
        }
        RecipeHolder<CraftingRecipe> holder = Fabricator.recipe(level, id);
        if (holder == null) {
            return null;
        }
        ItemStack result = holder.value().getResultItem(level.registryAccess());
        if (result.isEmpty()) {
            return null;
        }
        List<TreePlanner.Input> inputs = new ArrayList<>();
        List<TreePlanner.Made> extras = new ArrayList<>();
        for (Ingredient ingredient : holder.value().getIngredients()) {
            if (ingredient.isEmpty()) {
                continue;
            }
            List<String> items = idsOf(ingredient);
            if (items.isEmpty()) {
                return null;
            }
            inputs.add(new TreePlanner.Input(items, 1));
            ItemStack left = ingredient.getItems()[0].getCraftingRemainingItem();
            if (!left.isEmpty()) {
                extras.add(new TreePlanner.Made(idOf(left), left.getCount()));
            }
        }
        return new Known(holder, new TreePlanner.Pattern(id.toString(), idOf(result), result.getCount(), extras, inputs),
                Config.FABRICATOR_ENERGY.get().floatValue(), Config.FABRICATOR_CRAFT_TICKS.get(), DustCost.NONE);
    }

    /**
     * What the saved patterns make, by item: for each item the first of {@code saved}, in the order saved, that {@code usable} lets
     * through and the Fabricator still runs. A pattern whose recipe is gone makes nothing, and stays saved.
     */
    public static Map<String, Known> byItem(Level level, List<ResourceLocation> saved, Predicate<ResourceLocation> usable) {
        Map<String, Known> byItem = new LinkedHashMap<>();
        for (ResourceLocation id : saved) {
            if (!usable.test(id)) {
                continue;
            }
            Known known = of(level, id);
            if (known != null) {
                byItem.putIfAbsent(known.pattern().item(), known);
            }
        }
        return byItem;
    }

    /** How many of each item the row holds that a recipe could take, as the planner asks. */
    public static ToLongFunction<String> held(List<ItemStack> stacks) {
        Map<String, Long> counts = new HashMap<>();
        for (ItemStack stack : stacks) {
            if (Fabricator.usable(stack)) {
                counts.merge(idOf(stack), (long) stack.getCount(), Long::sum);
            }
        }
        return item -> counts.getOrDefault(item, 0L);
    }

    /** How to pay what a plan takes from {@code stacks}, the row it was quoted over, or null when the row has not all of it. Changes nothing. */
    @Nullable
    public static RecipeInputs.Plan pay(List<ItemStack> stacks, Map<String, Long> take) {
        // A stack that can't be used as a part (worn, enchanted, named) stays in its place in the row but is not seen.
        List<ItemStack> seen = new ArrayList<>(stacks.size());
        for (ItemStack stack : stacks) {
            seen.add(Fabricator.usable(stack) ? stack : ItemStack.EMPTY);
        }
        List<SizedIngredient> inputs = new ArrayList<>();
        for (Map.Entry<String, Long> entry : take.entrySet()) {
            Item item = ResourceLocation.tryParse(entry.getKey()) == null ? null : BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(entry.getKey())).orElse(null);
            if (item == null || entry.getValue() > Integer.MAX_VALUE) {
                return null;
            }
            inputs.add(SizedIngredient.of(item, entry.getValue().intValue()));
        }
        return RecipeInputs.plan(seen, inputs);
    }

    /**
     * What the job makes: the item asked for, with what its runs made beyond that, first, and then the rest of the surplus, in stacks. Null
     * when that is more stacks than the output has slots, so a count past that is never built.
     */
    @Nullable
    public static List<ItemStack> results(TreePlanner.Plan plan) {
        Map<String, Long> totals = new LinkedHashMap<>();
        totals.put(plan.item(), plan.count());
        plan.surplus().forEach((item, count) -> totals.merge(item, count, Long::sum));
        List<ItemStack> results = new ArrayList<>();
        for (Map.Entry<String, Long> entry : totals.entrySet()) {
            Item item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(entry.getKey())).orElse(null);
            if (item == null) {
                return null;
            }
            long left = entry.getValue();
            int most = Math.max(1, new ItemStack(item).getMaxStackSize());
            if ((left + most - 1) / most + results.size() > FabricatorBlockEntity.OUTPUT_SLOTS) {
                return null;
            }
            while (left > 0) {
                int each = (int) Math.min(left, most);
                results.add(new ItemStack(item, each));
                left -= each;
            }
        }
        return results;
    }

    /** The sum of two dust costs. */
    private static DustCost plus(DustCost a, DustCost b) {
        if (b.isFree()) {
            return a;
        }
        DustCost.Builder sum = DustCost.builder();
        a.amounts().forEach(sum::add);
        b.amounts().forEach(sum::add);
        return sum.build();
    }

    /**
     * Quotes {@code count} of {@code item} from the patterns {@code saved}, as far as {@code usable} lets them be used, over the row
     * {@code stacks}: the plan and what it costs, or why there is none. Changes nothing.
     */
    public static Quote quote(Level level, List<ResourceLocation> saved, Predicate<ResourceLocation> usable, List<ItemStack> stacks, ResourceLocation item, long count) {
        Map<String, Known> byItem = byItem(level, saved, usable);
        Map<String, Known> byRecipe = new HashMap<>();
        byItem.values().forEach(known -> byRecipe.put(known.pattern().recipe(), known));
        TreePlanner.Result result = TreePlanner.plan(item.toString(), count, key -> {
            Known known = byItem.get(key);
            return known == null ? null : known.pattern();
        }, held(stacks), MOST_RUNS);
        if (!(result instanceof TreePlanner.Result.Planned planned)) {
            return new Quote.Cannot(result);
        }
        TreePlanner.Plan plan = planned.plan();
        List<Used> steps = new ArrayList<>();
        float energy = 0f;
        long ticks = 0;
        DustCost dust = DustCost.NONE;
        for (TreePlanner.Step step : plan.steps()) {
            Known known = byRecipe.get(step.recipe());
            steps.add(new Used(known, step.runs()));
            energy += known.energy() * step.runs();
            ticks += (long) known.ticks() * step.runs();
            dust = plus(dust, known.dust().scale(step.runs()));
        }
        List<ItemStack> results = results(plan);
        if (results == null || !FabricatorBlockEntity.fitsEmpty(results)) {
            return new Quote.NoRoom();
        }
        RecipeInputs.Plan pay = pay(stacks, plan.take());
        if (pay == null) {
            return new Quote.Short();
        }
        ResourceLocation root = steps.get(steps.size() - 1).known().holder().id();
        return new Quote.Ready(plan, steps, pay, results, root, energy, (int) Math.min(Integer.MAX_VALUE, Math.max(1, ticks)), dust);
    }
}
