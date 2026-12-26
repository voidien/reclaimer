package com.voidreclaimer.recycler;

import com.voidreclaimer.Config;
import com.voidreclaimer.replicator.DustCost;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;

/**
 * What a recipe viewer lists for the Recycler: every item that gives dust as it comes new, and the dust, by the same rules the block asks
 * ({@link Recycling}, then {@link RecyclerWork#verdict}). What an addon's {@code ItemRecycleEvent} would say is not in it: that is asked
 * on the server, of one Recycler and one item. An issued part, taken for nothing, is no way to get dust and is left out too.
 */
public final class RecyclerPages {
    private RecyclerPages() {}

    /** One {@code item} as it comes new, and the {@code dust} it gives. */
    public record Entry(ItemStack item, DustCost dust) {}

    /** Every item that gives dust to a Recycler whose tank holds {@code capacity} of each kind, in the item registry's order. */
    public static List<Entry> list(RecipeManager recipes, HolderLookup.Provider registries, float capacity) {
        List<Entry> entries = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            RecycleRules.Answer answer = Recycling.of(recipes, registries, stack);
            RecyclerWork.Verdict verdict = RecyclerWork.verdict(answer, false, answer.dust(), capacity);
            if (verdict.taken() && !verdict.dust().isFree()) {
                entries.add(new Entry(stack, verdict.dust()));
            }
        }
        return entries;
    }

    /** The Forge Energy one item takes. */
    public static long energy() {
        return (long) Config.RECYCLER_ENERGY.get() * Config.RECYCLER_TICKS.get();
    }

    /** The seconds one item takes. */
    public static float seconds() {
        return Config.RECYCLER_TICKS.get() / 20f;
    }
}
