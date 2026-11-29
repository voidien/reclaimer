package com.voidreclaimer.replicator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/** Finds the items a recipe takes in a row of inventory slots. Nothing is taken until the whole recipe can be paid. */
public final class RecipeInputs {
    /** What a recipe would take: how many from each slot, and the items as they are, wear and all, to give back on a cancel. */
    public record Plan(Map<Integer, Integer> slots, List<ItemStack> items) {
        public void take(List<ItemStack> inventory) {
            slots.forEach((slot, count) -> inventory.get(slot).shrink(count));
        }
    }

    public static final Plan NOTHING = new Plan(Map.of(), List.of());

    private RecipeInputs() {}

    /** Where a recipe looks: the main inventory, then the offhand, then armor, so something worn goes last. */
    public static List<ItemStack> slots(Inventory inventory) {
        List<ItemStack> slots = new ArrayList<>(inventory.items);
        slots.addAll(inventory.offhand);
        slots.addAll(inventory.armor);
        return slots;
    }

    /**
     * Whether {@code input} can use {@code stack}. An artifact is one of a kind, so it is never spent as a part in a recipe, nor an item that
     * carries stacks its block kept and could not read, which would be lost with it (the owner's answer of 2026-11-28,
     * {@code n1128q-ingredient-carrying}).
     */
    private static boolean takes(SizedIngredient input, ItemStack stack) {
        return input.ingredient().test(stack) && com.voidreclaimer.relic.Artifact.of(stack) == null
                && !com.voidreclaimer.registry.SavedStacks.carriesUnread(stack);
    }

    /** How many of the items {@code input} takes are in {@code inventory}. */
    public static int held(List<ItemStack> inventory, SizedIngredient input) {
        int held = 0;
        for (ItemStack stack : inventory) {
            if (takes(input, stack)) {
                held += stack.getCount();
            }
        }
        return held;
    }

    /** How to pay {@code inputs} from {@code inventory}, or null when something is missing. Changes nothing. */
    @Nullable
    public static Plan plan(List<ItemStack> inventory, List<SizedIngredient> inputs) {
        return plan(inventory, inputs, 0);
    }

    /**
     * {@link #plan(List, List)} over a row whose first {@code first} slots are spent before the rest whatever they hold: a Fabricator's
     * storage, ahead of the body's pockets ({@code PayPool}; the owner's answer of 2026-11-14, "Storage first, keeping pockets for flying").
     */
    @Nullable
    public static Plan plan(List<ItemStack> inventory, List<SizedIngredient> inputs, int first) {
        if (inputs.isEmpty()) {
            return NOTHING;
        }
        int[] spare = inventory.stream().mapToInt(ItemStack::getCount).toArray();
        Map<Integer, Integer> slots = new LinkedHashMap<>();
        List<ItemStack> items = new ArrayList<>();
        for (SizedIngredient input : inputs) {
            if (pay(inventory, spare, input, first, slots, items) > 0) {
                return null;
            }
        }
        return new Plan(slots, items);
    }

    /**
     * What each of {@code inputs} would take from {@code inventory}, one list for each input in the order given: the stacks
     * {@link #plan(List, List, int)} spends for it, paid one input after another as it pays them, and as far as they go for an input
     * that is short (a plan would be null then). For a screen to name what a tagged input will take before it is spent (the owner's
     * yes of 2026-11-23, row n1123d-pay-says-which). Changes nothing.
     */
    public static List<List<ItemStack>> shares(List<ItemStack> inventory, List<SizedIngredient> inputs, int first) {
        int[] spare = inventory.stream().mapToInt(ItemStack::getCount).toArray();
        List<List<ItemStack>> shares = new ArrayList<>();
        for (SizedIngredient input : inputs) {
            List<ItemStack> items = new ArrayList<>();
            pay(inventory, spare, input, first, new LinkedHashMap<>(), items);
            shares.add(items);
        }
        return shares;
    }

    /** Pays one input from what is {@code spare}, noting the slots and the stacks taken; returns how many it is still short of. */
    private static int pay(List<ItemStack> inventory, int[] spare, SizedIngredient input, int first, Map<Integer, Integer> slots, List<ItemStack> items) {
        int needed = input.count();
        for (int slot : payers(inventory, spare, input, first)) {
            if (needed <= 0) {
                break;
            }
            int taken = Math.min(needed, spare[slot]);
            spare[slot] -= taken;
            needed -= taken;
            slots.merge(slot, taken, Integer::sum);
            items.add(inventory.get(slot).copyWithCount(taken));
        }
        return needed;
    }

    /**
     * The slots that can pay {@code input}, in the order they are spent. An input several items can pay (a tag) spends them in its own
     * order, slot order within one item: {@code #void_reclaimer:components/plate} lists our Plate before the iron, copper, brass and gold
     * sheets, so a Circuit takes a Plate and leaves the brass (playtest of 2026-11-23: with slot order alone a Circuit and a Motor spent
     * three brass sheets as plates). An item the input's list does not name goes last. That order holds inside each part of the row: every
     * payer among the first {@code first} slots goes before any payer after them, so a brass sheet in storage is spent before a Plate
     * in the pockets.
     */
    private static List<Integer> payers(List<ItemStack> inventory, int[] spare, SizedIngredient input, int first) {
        List<Integer> payers = new ArrayList<>();
        for (int slot = 0; slot < spare.length; slot++) {
            if (spare[slot] > 0 && takes(input, inventory.get(slot))) {
                payers.add(slot);
            }
        }
        ItemStack[] listed = input.ingredient().getItems();
        if (payers.size() > 1 && listed.length > 1) {
            payers.sort(java.util.Comparator.<Integer>comparingInt(slot -> slot < first ? 0 : 1)
                    .thenComparingInt(slot -> rank(listed, inventory.get(slot))));
        }
        return payers;
    }

    /** Where {@code stack}'s item stands in an input's list of items; past the end when it is not there. */
    public static int rank(ItemStack[] listed, ItemStack stack) {
        for (int place = 0; place < listed.length; place++) {
            if (stack.is(listed[place].getItem())) {
                return place;
            }
        }
        return listed.length;
    }
}
