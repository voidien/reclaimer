package com.voidreclaimer.recycler;

import com.voidreclaimer.Config;
import com.voidreclaimer.body.IssuedParts;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.replicator.DustWorth;
import com.voidreclaimer.salvage.Salvage;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;

/** What the Recycler gives for a stack: the facts {@link RecycleRules} asks for, read off it, and the config's share. */
public final class Recycling {
    private Recycling() {}

    /** What becomes of ONE of {@code stack}, by the recipes {@code recipes} holds. An empty stack has no worth. */
    public static RecycleRules.Answer of(RecipeManager recipes, HolderLookup.Provider registries, ItemStack stack) {
        if (stack.isEmpty()) {
            return RecycleRules.Answer.without(RecycleRules.Outcome.NO_WORTH);
        }
        DustCost value = Salvage.valueOf(stack.getItem());
        return RecycleRules.answer(new RecycleRules.Facts(stack.is(ModTags.NEVER_RECYCLED), HeldContents.holds(stack), IssuedParts.issued(stack),
                IssuedParts.ofStarterShell(stack), DustWorth.of(recipes, registries, stack.getItem()), value == null ? DustCost.NONE : value,
                condition(stack)), Config.RECYCLER_SHARE.get().floatValue());
    }

    /** How much of a new one is left: a part's condition ({@link Wear}), or a tool's durability. */
    private static float condition(ItemStack stack) {
        float left = stack.isDamageableItem() ? 1f - (float) stack.getDamageValue() / stack.getMaxDamage() : 1f;
        return left * Wear.condition(stack);
    }
}
