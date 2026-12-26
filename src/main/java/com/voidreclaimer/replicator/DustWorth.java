package com.voidreclaimer.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.FabricatingRecipe;
import com.voidreclaimer.registry.ModRecipeTypes;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * What one of an item is worth in dust alone, by its cheapest way to be made: a Replicator recipe's price in dust alone, or a recipe's
 * dust and what its inputs are worth, over the Replicator, the Fabricator, crafting and the stonecutter. An input no recipe here makes
 * (glass, a dye) counts as none, and so does one made only from itself in another shape (an ingot, from its nuggets or its block), which
 * has no worth of its own either and prices only what has no other way; of an input any of several items fills (a tag), the cheapest known counts. So a painted or
 * armored hull plating, a slab or stairs, which no Replicator recipe makes, is worth what the hull plating it comes from is. Block wear's
 * mend prices a stage from it (PR 5b, the owner's answer of 2026-11-18: "a fifth of one block's share of its recipe").
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DustWorth {
    /** Rounds of the search that find no new price: enough for what we have to settle, and a stop for a loop that makes something from less of itself. */
    static final int MOST_ROUNDS = 64;
    private static final Map<RecipeManager, Map<Item, DustCost>> WORTHS = new WeakHashMap<>();

    private DustWorth() {}

    /** One way to make {@code count} of {@code made}: {@code dust}, plus each input times its count. */
    public record Way<K>(K made, int count, DustCost dust, List<Input<K>> inputs) {}

    /** An input: {@code count} of any one of {@code anyOf}. */
    public record Input<K>(List<K> anyOf, int count) {}

    /**
     * Each item's worth, for one of it, by its cheapest way (the least dust in all), worked out round by round until nothing gets
     * cheaper. An input made by some way whose worth is not known yet holds its way back a round; one no way makes counts as none. What is
     * left when nothing more gets a price waits on a circle (an ingot from its nuggets and its block, both made from it): the things in
     * the circle have no worth, count as none as an input, and the search goes on for what needed them. Leaving an input out like that makes
     * a way look cheaper than it is, so it prices only what has no worth without it: a worth found before stays. The order of {@code ways}
     * does not matter to which things get a worth. Pure, for the unit tests.
     */
    public static <K> Map<K, DustCost> worths(List<Way<K>> ways) {
        List<Way<K>> usable = ways.stream().filter(way -> way.count() > 0).toList();
        Set<K> awaited = new HashSet<>();
        usable.forEach(way -> awaited.add(way.made()));
        Map<K, DustCost> best = new HashMap<>();
        while (true) {
            price(usable, awaited, best);
            Set<K> circles = circles(usable, awaited, best);
            if (circles.isEmpty()) {
                return best;
            }
            awaited.removeAll(circles);
        }
    }

    /**
     * Prices every way whose inputs are all known, until nothing gets cheaper. {@code awaited} are the things some way makes that are not
     * known to go round in a circle: an input of anything else counts as none, and nothing else gets a price. What {@code best} already
     * holds is left as it is.
     */
    private static <K> void price(List<Way<K>> ways, Set<K> awaited, Map<K, DustCost> best) {
        Set<K> settled = Set.copyOf(best.keySet());
        boolean changed = true;
        // Only rounds that find nothing new count: a stop short of a thing's first price would take it for one in a circle.
        for (int round = 0; changed && round < MOST_ROUNDS; round++) {
            changed = false;
            for (Way<K> way : ways) {
                if (!awaited.contains(way.made()) || settled.contains(way.made())) {
                    continue;
                }
                DustCost.Builder sum = DustCost.builder();
                way.dust().amounts().forEach(sum::add);
                boolean priced = true;
                for (Input<K> input : way.inputs()) {
                    DustCost cheapest = cheapest(input, best);
                    if (cheapest != null) {
                        cheapest.scale(input.count()).amounts().forEach(sum::add);
                    } else if (input.anyOf().stream().anyMatch(awaited::contains)) {
                        priced = false;
                        break;
                    }
                }
                if (!priced) {
                    continue;
                }
                DustCost each = sum.build().scale(1f / way.count());
                DustCost now = best.get(way.made());
                if (now == null || each.total() < now.total() - 1e-6f) {
                    best.put(way.made(), each);
                    changed = true;
                    round = now == null ? 0 : round;
                }
            }
        }
    }

    /** The least worth known of what fills {@code input}, or null when none of it has one. */
    @Nullable
    private static <K> DustCost cheapest(Input<K> input, Map<K, DustCost> best) {
        DustCost cheapest = null;
        for (K item : input.anyOf()) {
            DustCost known = best.get(item);
            if (known != null && (cheapest == null || known.total() < cheapest.total())) {
                cheapest = known;
            }
        }
        return cheapest;
    }

    /**
     * The things still without a price that wait on nothing but each other, all such circles at once. What waits on a circle from outside
     * it (a motor, on an ingot) is not in it, nor is a circle that waits on another: once that one counts as none, it may get a price.
     */
    private static <K> Set<K> circles(List<Way<K>> ways, Set<K> awaited, Map<K, DustCost> best) {
        Map<K, Set<K>> waitsOn = new HashMap<>();
        Map<K, Set<K>> waitedOnBy = new HashMap<>();
        for (Way<K> way : ways) {
            if (!awaited.contains(way.made()) || best.containsKey(way.made())) {
                continue;
            }
            Set<K> on = waitsOn.computeIfAbsent(way.made(), key -> new HashSet<>());
            for (Input<K> input : way.inputs()) {
                if (cheapest(input, best) == null) {
                    input.anyOf().stream().filter(awaited::contains).forEach(item -> {
                        on.add(item);
                        waitedOnBy.computeIfAbsent(item, key -> new HashSet<>()).add(way.made());
                    });
                }
            }
        }
        Set<K> circles = new HashSet<>();
        Set<K> unseen = new HashSet<>(waitsOn.keySet());
        while (!unseen.isEmpty()) {
            K at = unseen.iterator().next();
            while (at != null) {
                Set<K> below = reach(at, waitsOn);
                Set<K> above = reach(at, waitedOnBy);
                // Whatever waits on this one is in the same circle or outside every circle: either way it is judged.
                unseen.removeAll(above);
                at = below.stream().filter(item -> !above.contains(item)).findFirst().orElse(null);
                if (at == null) {
                    circles.addAll(below);
                }
            }
        }
        return circles;
    }

    /** {@code from} and everything {@code links} leads to from it. */
    private static <K> Set<K> reach(K from, Map<K, Set<K>> links) {
        Set<K> reached = new HashSet<>(Set.of(from));
        Deque<K> open = new ArrayDeque<>(reached);
        while (!open.isEmpty()) {
            for (K next : links.getOrDefault(open.pop(), Set.of())) {
                if (reached.add(next)) {
                    open.push(next);
                }
            }
        }
        return reached;
    }

    /** What one {@code item} is worth in dust alone, by the recipes {@code recipes} holds; nothing when no recipe here makes it, or only from itself in another shape. */
    public static DustCost of(RecipeManager recipes, HolderLookup.Provider registries, Item item) {
        Map<Item, DustCost> worths;
        synchronized (WORTHS) {
            worths = WORTHS.computeIfAbsent(recipes, manager -> worths(ways(manager, registries)));
        }
        return worths.getOrDefault(item, DustCost.NONE);
    }

    /** Every way the recipes hold to make an item: the Replicator's (each price), the Fabricator's, crafting's and the stonecutter's. */
    static List<Way<Item>> ways(RecipeManager recipes, HolderLookup.Provider registries) {
        List<Way<Item>> ways = new ArrayList<>();
        for (RecipeHolder<ReplicatorRecipe> holder : recipes.getAllRecipesFor(ModRecipeTypes.REPLICATOR.get())) {
            ReplicatorRecipe recipe = holder.value();
            for (ItemStack result : recipe.results()) {
                recipe.priceInDustAlone().ifPresent(dust -> ways.add(new Way<>(result.getItem(), recipe.totalCount(), dust, List.of())));
                if (!recipe.inputs().isEmpty()) {
                    ways.add(new Way<>(result.getItem(), recipe.totalCount(), recipe.cost(), sized(recipe.inputs())));
                }
            }
        }
        for (RecipeHolder<FabricatingRecipe> holder : recipes.getAllRecipesFor(ModRecipeTypes.FABRICATING.get())) {
            FabricatingRecipe recipe = holder.value();
            int count = recipe.results().stream().mapToInt(ItemStack::getCount).sum();
            for (ItemStack result : recipe.results()) {
                ways.add(new Way<>(result.getItem(), count, recipe.cost(), sized(recipe.inputs())));
            }
        }
        recipes.getAllRecipesFor(RecipeType.CRAFTING).forEach(holder -> plain(ways, holder.value(), registries));
        recipes.getAllRecipesFor(RecipeType.STONECUTTING).forEach(holder -> plain(ways, holder.value(), registries));
        return ways;
    }

    /** A crafting or stonecutter recipe: no dust, one of each ingredient. A special one (dyeing armour, a map) makes nothing fixed. */
    private static void plain(List<Way<Item>> ways, Recipe<?> recipe, HolderLookup.Provider registries) {
        ItemStack result = recipe.getResultItem(registries);
        if (recipe.isSpecial() || result.isEmpty()) {
            return;
        }
        List<Input<Item>> inputs = new ArrayList<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (!ingredient.isEmpty()) {
                inputs.add(new Input<>(items(ingredient), 1));
            }
        }
        ways.add(new Way<>(result.getItem(), result.getCount(), DustCost.NONE, inputs));
    }

    private static List<Input<Item>> sized(List<SizedIngredient> inputs) {
        List<Input<Item>> out = new ArrayList<>();
        for (SizedIngredient input : inputs) {
            out.add(new Input<>(items(input.ingredient()), input.count()));
        }
        return out;
    }

    private static List<Item> items(Ingredient ingredient) {
        List<Item> items = new ArrayList<>();
        for (ItemStack stack : ingredient.getItems()) {
            items.add(stack.getItem());
        }
        return items;
    }

    /** Recipes may change on a reload: the worths are worked out again at the next ask. */
    @SubscribeEvent
    static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener((ResourceManagerReloadListener) manager -> forget());
    }

    /** Drops the worths worked out from {@code recipes}: a client's are given new recipes with no reload of its own. */
    public static void forget(RecipeManager recipes) {
        synchronized (WORTHS) {
            WORTHS.remove(recipes);
        }
    }

    /** Drops every worth worked out so far. */
    public static void forget() {
        synchronized (WORTHS) {
            WORTHS.clear();
        }
    }
}
