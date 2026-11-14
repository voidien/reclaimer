package com.voidreclaimer.fabricator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * What the Fabricator's Storage tab shows of the storage (the owner's answers of 2026-11-14: every item with its count, a search, take
 * one or a stack by click, put in by shift-click): every item the storage holds, merged by item and data into one entry with its count,
 * most first. Pure over item stacks, so it is tested without a world. Nothing is left out here, as {@link StorageLinks#compact} leaves out
 * what a job would never take: this is a window onto the storage, not what a job pays from.
 */
public final class StorageView {
    /** The most kinds of item one view holds: the rest wait behind the search, which the screen does on what it was sent. */
    public static final int MOST_KINDS = 2048;

    /** One kind of item, and how many of it the storage holds. {@code stack} is a template of one. */
    public record Entry(ItemStack stack, long count) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                ItemStack.STREAM_CODEC, Entry::stack,
                ByteBufCodecs.VAR_LONG, Entry::count,
                Entry::new);

        public Entry {
            stack = stack.copyWithCount(1);
        }
    }

    /**
     * What the storage holds, as the tab shows it.
     *
     * @param entries the kinds, the most numerous first (then by item id, so the order is the same for the same storage), up to {@link #MOST_KINDS}
     * @param kinds   how many kinds there were before the cap
     */
    public record View(List<Entry> entries, int kinds) {
        public static final View EMPTY = new View(List.of(), 0);
        public static final StreamCodec<RegistryFriendlyByteBuf, View> STREAM_CODEC = StreamCodec.composite(
                Entry.STREAM_CODEC.apply(ByteBufCodecs.list()), View::entries,
                ByteBufCodecs.VAR_INT, View::kinds,
                View::new);

        /** Whether the cap cut some kinds off. */
        public boolean truncated() {
            return kinds > entries.size();
        }

        /** Whether {@code other} says the same: the same kinds in the same order, each with the same count. */
        public boolean sameAs(View other) {
            if (kinds != other.kinds || entries.size() != other.entries.size()) {
                return false;
            }
            for (int i = 0; i < entries.size(); i++) {
                Entry mine = entries.get(i);
                Entry theirs = other.entries.get(i);
                if (mine.count() != theirs.count() || !ItemStack.isSameItemSameComponents(mine.stack(), theirs.stack())) {
                    return false;
                }
            }
            return true;
        }
    }

    private StorageView() {}

    /** A count as it fits on a cell of the tab: nothing for one, then 999, 1.2k, 12k, 1.2M, 12M. */
    public static String countText(long count) {
        if (count < 2) {
            return null;
        }
        if (count < 1_000) {
            return Long.toString(count);
        }
        if (count < 10_000) {
            long tenths = count / 100;
            return tenths / 10 + (tenths % 10 == 0 ? "" : "." + tenths % 10) + "k";
        }
        if (count < 1_000_000) {
            return count / 1_000 + "k";
        }
        if (count < 10_000_000) {
            long tenths = count / 100_000;
            return tenths / 10 + (tenths % 10 == 0 ? "" : "." + tenths % 10) + "M";
        }
        return count / 1_000_000 + "M";
    }

    /** Every item in {@code slots} (empty slots and the nothing they hold are skipped), merged by item and data, most numerous first. */
    public static View of(List<ItemStack> slots) {
        List<ItemStack> kinds = new ArrayList<>();
        List<long[]> totals = new ArrayList<>();
        Map<Integer, List<Integer>> byHash = new HashMap<>();
        for (ItemStack stack : slots) {
            if (stack.isEmpty()) {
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
                totals.add(new long[1]);
                same.add(found);
            }
            totals.get(found)[0] += stack.getCount();
        }
        List<Entry> entries = new ArrayList<>(kinds.size());
        for (int i = 0; i < kinds.size(); i++) {
            entries.add(new Entry(kinds.get(i), totals.get(i)[0]));
        }
        entries.sort(Comparator.<Entry>comparingLong(Entry::count).reversed()
                .thenComparing(entry -> BuiltInRegistries.ITEM.getKey(entry.stack().getItem()).toString()));
        int total = entries.size();
        return new View(List.copyOf(entries.subList(0, Math.min(total, MOST_KINDS))), total);
    }
}
