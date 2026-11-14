package com.voidreclaimer.fabricator;

import com.voidreclaimer.Config;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The storage a Fabricator pays a job from after the body: the containers touching it, by their item handlers (a chest, a barrel, a
 * Create vault, a storage block on a vessel, another Fabricator's output). A container has to touch one of its six faces, so a chain of
 * belts or funnels into a chest beside it reaches farther, as in any Create factory. A double chest touching with both halves counts once.
 */
public final class StorageLinks {
    private StorageLinks() {}

    /** The handlers of the containers touching {@code pos}, none when {@code fabricator.storageLinks} is off. Reads nothing in an unloaded chunk. */
    public static List<IItemHandler> around(Level level, BlockPos pos) {
        List<IItemHandler> found = new ArrayList<>();
        if (!Config.FABRICATOR_STORAGE.get()) {
            return found;
        }
        for (Direction side : Direction.values()) {
            BlockPos at = pos.relative(side);
            if (!level.isLoaded(at)) {
                continue;
            }
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, at, side.getOpposite());
            if (handler != null && !found.contains(handler)) {
                found.add(handler);
            }
        }
        return found;
    }

    /** Copies of what the storage touching {@code pos} holds, the slots a job could take from: for a screen to count and a computer to read. */
    public static List<ItemStack> stacks(Level level, BlockPos pos) {
        return PayPool.of(List.of(), around(level, pos), Config.FABRICATOR_STORAGE_SLOTS.get()).stacks();
    }

    /**
     * How many items the storage touching {@code pos} holds that {@code counts}, in every slot of it, however many there are (a job reads
     * only the first {@code fabricator.storageSlots}, so a stock must not miss what lies past them), and with no copy made.
     */
    public static long count(Level level, BlockPos pos, Predicate<ItemStack> counts) {
        long total = 0;
        for (IItemHandler handler : around(level, pos)) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack stack = handler.getStackInSlot(slot);
                if (!stack.isEmpty() && counts.test(stack)) {
                    total += stack.getCount();
                }
            }
        }
        return total;
    }

    /**
     * What a screen is told of the storage: the stacks a job could use, merged by item and data and split at the item's stack size, in the
     * order they were first met. A slot counts for at most one stack of its item, as {@code StackedContents} counts it when a job is
     * planned, so the client reaches the answer the server does; what a job would never take (damaged, enchanted or named items, an
     * artifact) is left out. It is never longer than the slots it was made from.
     */
    public static List<ItemStack> compact(List<ItemStack> slots) {
        List<ItemStack> kinds = new ArrayList<>();
        List<int[]> totals = new ArrayList<>();
        Map<Integer, List<Integer>> byHash = new HashMap<>();
        for (ItemStack stack : slots) {
            if (!Fabricator.usable(stack)) {
                continue;
            }
            int hash = ItemStack.hashItemAndComponents(stack);
            List<Integer> same = byHash.computeIfAbsent(hash, key -> new ArrayList<>(1));
            int found = -1;
            for (int index : same) {
                if (ItemStack.isSameItemSameComponents(kinds.get(index), stack)) {
                    found = index;
                    break;
                }
            }
            if (found < 0) {
                found = kinds.size();
                kinds.add(stack.copyWithCount(1));
                totals.add(new int[1]);
                same.add(found);
            }
            totals.get(found)[0] += Math.min(stack.getCount(), stack.getMaxStackSize());
        }
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < kinds.size(); i++) {
            int left = totals.get(i)[0];
            int size = kinds.get(i).getMaxStackSize();
            while (left > 0) {
                int count = Math.min(left, size);
                out.add(kinds.get(i).copyWithCount(count));
                left -= count;
            }
        }
        return out;
    }

    /** What {@link #stacks} holds, {@link #compact compacted}: the list sent to a player with the Fabricator's screen open. */
    public static List<ItemStack> forScreen(Level level, BlockPos pos) {
        return compact(stacks(level, pos));
    }
}
