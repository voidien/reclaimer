package com.voidreclaimer.fabricator;

import com.voidreclaimer.replicator.RecipeInputs;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The row of stacks a Fabricator job is paid from: the body's own slots first, then the slots of the storage touching the Fabricator
 * ({@link StorageLinks}). A recipe's plan ({@link RecipeInputs.Plan}) is made over the whole row, and the earliest slot that fits is
 * taken, so what the body carries is spent before the storage's. The storage part is a copy: {@link #take} is what changes it, through
 * the containers' own handlers, so a container that refuses to give an item stops the whole payment before the body pays anything.
 */
public final class PayPool {
    private final List<ItemStack> stacks;
    private final int bodySlots;
    private final List<IItemHandler> handlers = new ArrayList<>();
    private final IntList places = new IntArrayList();

    private PayPool(List<ItemStack> body) {
        this.stacks = new ArrayList<>(body);
        this.bodySlots = body.size();
    }

    /**
     * The row of {@code body} (its live stacks, which {@link #take} shrinks) and then copies of the slots of every handler in
     * {@code storage}, up to {@code limit} of them.
     */
    public static PayPool of(List<ItemStack> body, List<IItemHandler> storage, int limit) {
        PayPool pool = new PayPool(body);
        for (IItemHandler handler : storage) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                if (pool.handlers.size() >= limit) {
                    return pool;
                }
                pool.stacks.add(handler.getStackInSlot(slot).copy());
                pool.handlers.add(handler);
                pool.places.add(slot);
            }
        }
        return pool;
    }

    /** The whole row, body first: what a recipe's plan is made over. */
    public List<ItemStack> stacks() {
        return stacks;
    }

    /** How many slots at the start of the row are the body's. */
    public int bodySlots() {
        return bodySlots;
    }

    /**
     * Pays {@code plan}: takes its items out of the storage first, through the handlers (each checked as a trial before any is taken), and
     * then from the body. False, with nothing taken, when a container will not give what the plan counted on. If a container gives less
     * than its trial said, what was already taken goes back into its container, and what no longer fits goes to {@code spill}.
     */
    public boolean take(RecipeInputs.Plan plan, Consumer<ItemStack> spill) {
        List<Map.Entry<Integer, Integer>> fromStorage = plan.slots().entrySet().stream().filter(entry -> entry.getKey() >= bodySlots).toList();
        for (Map.Entry<Integer, Integer> entry : fromStorage) {
            int index = entry.getKey() - bodySlots;
            ItemStack trial = handlers.get(index).extractItem(places.getInt(index), entry.getValue(), true);
            if (trial.getCount() != entry.getValue() || !ItemStack.isSameItemSameComponents(trial, stacks.get(entry.getKey()))) {
                return false;
            }
        }
        List<ItemStack> taken = new ArrayList<>();
        List<IItemHandler> from = new ArrayList<>();
        for (Map.Entry<Integer, Integer> entry : fromStorage) {
            int index = entry.getKey() - bodySlots;
            ItemStack got = handlers.get(index).extractItem(places.getInt(index), entry.getValue(), false);
            if (!got.isEmpty()) {
                taken.add(got);
                from.add(handlers.get(index));
            }
            if (got.getCount() != entry.getValue() || !ItemStack.isSameItemSameComponents(got, stacks.get(entry.getKey()))) {
                for (int i = 0; i < taken.size(); i++) {
                    ItemStack left = ItemHandlerHelper.insertItemStacked(from.get(i), taken.get(i), false);
                    if (!left.isEmpty()) {
                        spill.accept(left);
                    }
                }
                return false;
            }
        }
        plan.take(stacks);
        return true;
    }
}
