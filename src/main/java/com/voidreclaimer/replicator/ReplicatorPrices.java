package com.voidreclaimer.replicator;

import com.voidreclaimer.dust.DustData;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.world.item.ItemStack;

/**
 * Which of a recipe's two prices a body pays (the owner's answer of 2026-11-15, "One row with two prices"). A recipe that takes items for
 * its components ({@link ReplicatorRecipe#inputs}) may also have {@link ReplicatorRecipe#dustOnly}, the dust it cost before components, for
 * a body that holds none. The Replicator takes the cheaper price the body can pay; a recipe with one price has no choice.
 *
 * <p>Pure: the client and the server both ask it, so the screen shows the price the server will take.
 */
public final class ReplicatorPrices {
    private ReplicatorPrices() {}

    /**
     * The price a body pays: {@code recipe} as it is paid (the recipe itself, or {@link ReplicatorRecipe#asDustOnly} for its dust-only
     * price) and {@code plan}, the items it takes from the inventory (null when a recipe's items are not all held).
     *
     * @param dustOnly whether this is the dust-only price of a recipe that has two
     */
    public record Chosen(ReplicatorRecipe recipe, @Nullable RecipeInputs.Plan plan, boolean dustOnly) {}

    /**
     * The price {@code recipe} would be paid at by a body holding {@code dust} and {@code inventory}:
     * <ol>
     *   <li>a recipe with one price: that price;</li>
     *   <li>both prices can be paid: the one with less dust, and when they take the same the dust-only one, which spends no items;</li>
     *   <li>one can be paid: that one;</li>
     *   <li>neither can: the component price when the body holds any of its items (short of dust, or short of the rest of the items), else
     *       the dust-only price, so what the screen shows as short is the price the body is closest to.</li>
     * </ol>
     */
    public static Chosen choose(ReplicatorRecipe recipe, DustData dust, List<ItemStack> inventory) {
        return choose(recipe, dust, inventory, 0);
    }

    /**
     * {@link #choose(ReplicatorRecipe, DustData, List)} over a row whose first {@code first} slots are spent before the rest
     * ({@link RecipeInputs#plan(List, List, int)}): the inventory before the core's HUD Link ({@link CoreLinkPay}).
     */
    public static Chosen choose(ReplicatorRecipe recipe, DustData dust, List<ItemStack> inventory, int first) {
        RecipeInputs.Plan plan = RecipeInputs.plan(inventory, recipe.inputs(), first);
        if (recipe.dustOnly().isEmpty()) {
            return new Chosen(recipe, plan, false);
        }
        DustCost plain = recipe.dustOnly().get();
        boolean withItems = plan != null && recipe.cost().canAfford(dust);
        boolean withDust = plain.canAfford(dust);
        if (withItems && withDust) {
            return plain.total() <= recipe.cost().total() ? dustOnly(recipe) : new Chosen(recipe, plan, false);
        }
        if (withItems) {
            return new Chosen(recipe, plan, false);
        }
        if (withDust) {
            return dustOnly(recipe);
        }
        return plan != null || holdsAny(recipe, inventory) ? new Chosen(recipe, plan, false) : dustOnly(recipe);
    }

    /** Whether the body holds any of the items the component price takes: it is working towards that price, so its shortfall is what to show. */
    private static boolean holdsAny(ReplicatorRecipe recipe, List<ItemStack> inventory) {
        for (net.neoforged.neoforge.common.crafting.SizedIngredient input : recipe.inputs()) {
            if (RecipeInputs.held(inventory, input) > 0) {
                return true;
            }
        }
        return false;
    }

    private static Chosen dustOnly(ReplicatorRecipe recipe) {
        return new Chosen(recipe.asDustOnly(), RecipeInputs.NOTHING, true);
    }

    /**
     * The dust-only price of a recipe that has two, whatever the body holds or can pay (a held Shift on Replicate, the owner's answer of
     * 2026-11-16: a body keeps a rare part when it would rather pay dust), or null for a recipe with one price, which has no choice.
     */
    @Nullable
    public static Chosen dustAlone(ReplicatorRecipe recipe) {
        return recipe.dustOnly().isPresent() ? dustOnly(recipe) : null;
    }
}
