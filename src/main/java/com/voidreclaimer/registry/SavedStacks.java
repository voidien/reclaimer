package com.voidreclaimer.registry;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;

/**
 * Saved item stacks read strictly, so that one that can't be read whole, such as an item from a mod that has gone or a known item with a
 * gone mod's component, is kept as it was saved and written back unchanged, never dropped or read stripped of that part (extensibility
 * rule 9). The one rule {@link ModCodecs#keepingUnread} follows too, for a block's slots: what a block keeps this way waits, unseen, until it
 * can be read again and there is room for it.
 */
public final class SavedStacks {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** The list {@link ContainerHelper#saveAllItems} writes. */
    public static final String ITEMS = "Items";

    private SavedStacks() {
    }

    /** A saved stack read whole, or empty: one with any part that can't be read is not read at all. */
    public static Optional<ItemStack> readWhole(HolderLookup.Provider registries, Tag saved) {
        return ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), saved).result();
    }

    /**
     * Puts the {@code saved} entries into {@code slots}, in order. A stack read whole goes in its own slot, or, when that is taken or out of
     * range, the first empty one that no stack kept here was saved in; one that can't be read, or has no room, is returned as saved, its slot
     * and all, for the caller to write back. An entry that holds nothing (an empty tag, air, a count under one) is let go, said nowhere.
     *
     * @param slotOf  an entry's slot in {@code slots}
     * @param stackOf the saved stack in an entry
     * @param what    what holds them, for the log
     */
    public static List<CompoundTag> fill(List<CompoundTag> saved, List<ItemStack> slots, ToIntFunction<CompoundTag> slotOf,
                                         Function<CompoundTag, Tag> stackOf, HolderLookup.Provider registries, String what) {
        return fill(saved, slots, slotOf, stackOf, registries, what, true);
    }

    /**
     * As {@link #fill(List, List, ToIntFunction, Function, HolderLookup.Provider, String)}; without {@code overflow}, a stack read whole whose
     * own slot is taken is kept rather than moved, for slots whose place means something, such as a pattern's cells.
     */
    public static List<CompoundTag> fill(List<CompoundTag> saved, List<ItemStack> slots, ToIntFunction<CompoundTag> slotOf,
                                         Function<CompoundTag, Tag> stackOf, HolderLookup.Provider registries, String what, boolean overflow) {
        saved = saved.stream().filter(entry -> !holdsNothing(stackOf.apply(entry))).toList();
        List<Optional<ItemStack>> read = saved.stream().map(entry -> readWhole(registries, stackOf.apply(entry))).toList();
        java.util.Set<Integer> claimed = new java.util.HashSet<>();
        for (int i = 0; i < saved.size(); i++) {
            if (read.get(i).isEmpty()) {
                claimed.add(slotOf.applyAsInt(saved.get(i)));
            }
        }
        List<CompoundTag> kept = new ArrayList<>();
        for (int i = 0; i < saved.size(); i++) {
            CompoundTag entry = saved.get(i);
            int slot = read.get(i).isPresent() ? roomFor(slots, slotOf.applyAsInt(entry), claimed, overflow) : -1;
            if (slot >= 0) {
                slots.set(slot, read.get(i).get());
            } else {
                String id = stackOf.apply(entry) instanceof CompoundTag item ? item.getString("id") : "?";
                LOGGER.warn("{} keeps {} as saved: {}", what, id, read.get(i).isPresent() ? "no room for it" : "it can't be read (a missing mod?)");
                kept.add(entry.copy());
            }
        }
        return kept;
    }

    /**
     * Reads the {@code Items} list in {@code tag} as {@link ContainerHelper#loadAllItems} would, but strictly, into {@code slots}; returns what
     * it keeps as saved ({@link #fill}).
     */
    public static List<CompoundTag> loadItems(CompoundTag tag, List<ItemStack> slots, HolderLookup.Provider registries, String what) {
        return loadItems(tag, slots, registries, what, true);
    }

    /** As {@link #loadItems(CompoundTag, List, HolderLookup.Provider, String)}, moving a stack whose slot is taken only with {@code overflow}. */
    public static List<CompoundTag> loadItems(CompoundTag tag, List<ItemStack> slots, HolderLookup.Provider registries, String what, boolean overflow) {
        return fill(entries(tag.getList(ITEMS, Tag.TAG_COMPOUND)), slots, SavedStacks::slotByte, entry -> entry, registries, what, overflow);
    }

    /**
     * What a block that is breaking kept as saved, as stacks to drop: those that can be read whole now (kept for want of room, or their mod
     * back). The rest can't become an item and go with the block; that is logged, with how many.
     *
     * @param stackOf the saved stack in an entry
     * @param what    what held them, for the log
     */
    public static List<ItemStack> keptToDrop(List<CompoundTag> kept, Function<CompoundTag, Tag> stackOf, HolderLookup.Provider registries,
                                             String what, BlockPos pos) {
        List<ItemStack> drops = new ArrayList<>();
        int lost = 0;
        for (CompoundTag entry : kept) {
            Optional<ItemStack> stack = readWhole(registries, stackOf.apply(entry));
            if (stack.isPresent()) {
                drops.add(stack.get());
            } else {
                lost++;
            }
        }
        if (lost > 0) {
            LOGGER.warn("{} at {} broke with {} stack(s) it kept as saved that can't be read (a missing mod?): they are lost", what, pos.toShortString(), lost);
        }
        return drops;
    }

    /** Drops at {@code pos} what {@link #keptToDrop} gives, as a container's contents drop. */
    public static void dropKept(Level level, BlockPos pos, List<CompoundTag> kept, Function<CompoundTag, Tag> stackOf, String what) {
        keptToDrop(kept, stackOf, level.registryAccess(), what, pos).forEach(stack -> Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack));
    }

    /** Writes {@code slots} as {@link ContainerHelper#saveAllItems} does, then {@code kept} after them, as saved. */
    public static void saveItems(CompoundTag tag, net.minecraft.core.NonNullList<ItemStack> slots, List<CompoundTag> kept, HolderLookup.Provider registries) {
        ContainerHelper.saveAllItems(tag, slots, registries);
        ListTag items = tag.getList(ITEMS, Tag.TAG_COMPOUND);
        kept.forEach(entry -> items.add(entry.copy()));
        tag.put(ITEMS, items);
    }

    /** The compound entries of {@code list}. */
    public static List<CompoundTag> entries(ListTag list) {
        List<CompoundTag> entries = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            entries.add(list.getCompound(i));
        }
        return entries;
    }

    /** A {@code Slot} as a container saves it: a byte, read 0 to 255. */
    private static int slotByte(CompoundTag entry) {
        return entry.get("Slot") instanceof ByteTag slot ? slot.getAsByte() & 255 : entry.getInt("Slot");
    }

    /** A saved stack that holds nothing: an empty tag, no id or air, or a count under one. Never kept: there is nothing to keep. */
    private static boolean holdsNothing(Tag saved) {
        if (!(saved instanceof CompoundTag item)) {
            return false;
        }
        String id = item.getString("id");
        return item.isEmpty() || id.isEmpty() || id.equals("minecraft:air") || id.equals("air")
                || item.contains("count", Tag.TAG_ANY_NUMERIC) && item.getInt("count") <= 0;
    }

    private static int roomFor(List<ItemStack> slots, int wanted, java.util.Set<Integer> claimed, boolean overflow) {
        if (wanted >= 0 && wanted < slots.size() && slots.get(wanted).isEmpty()) {
            return wanted;
        }
        if (!overflow) {
            return -1;
        }
        for (int slot = 0; slot < slots.size(); slot++) {
            if (slots.get(slot).isEmpty() && !claimed.contains(slot)) {
                return slot;
            }
        }
        return -1;
    }
}
