package com.voidreclaimer.registry;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * A block entity that keeps saved stacks it can't read whole, in one or more lists (extensibility rule 9), and gives them to its own item
 * when it breaks, so that setting the item down keeps them again (L134). {@link SavedStacks#carryUnread(net.minecraft.core.component.DataComponentMap.Builder,
 * KeepsUnread, net.minecraft.core.component.DataComponentMap, net.minecraft.core.HolderLookup.Provider)} and {@link SavedStacks#keepCarried}
 * do both for every such block alike, so no block's copy drifts from the others (the owner's answer of 2026-11-28,
 * {@code n1128q-kept-unread-helper}).
 */
public interface KeepsUnread {
    /**
     * Its lists, in the order it saves them, each under its own key: two under one key would each be given the other's carried entries
     * when the block is set down, and only the last would be carried when it breaks.
     */
    List<KeptList> keptLists();

    /**
     * Whether {@code blockEntity} keeps any stack it can't read now (one it can read drops as it breaks, so a block keeping only such is
     * taken apart as any other, n1201a-x-machine-unread's review): such a block is never taken apart for its dust, which would leave no item
     * to carry them (the Salvage Tool, the Salvage Turtle); it breaks as any block and drops itself carrying them (the owner's answer of
     * 2026-11-28, {@code n1128q-ingredient-carrying}). What its item carried and it left untaken, in its own components (a printer's
     * schematic, a key it has no list for: {@code SavedStacks.keepOtherKeys}), counts too.
     */
    static boolean keepsAny(@javax.annotation.Nullable Object blockEntity) {
        if (!(blockEntity instanceof KeepsUnread keeps)) {
            return false;
        }
        net.minecraft.world.level.block.entity.BlockEntity block = blockEntity instanceof net.minecraft.world.level.block.entity.BlockEntity be ? be : null;
        net.minecraft.core.HolderLookup.Provider registries = block == null || block.getLevel() == null ? null : block.getLevel().registryAccess();
        // A stack it kept that can be read now (kept for want of room, or its mod back) drops as the block breaks, so it does not count;
        // with no level to read by, every stack it kept does.
        return keeps.keptLists().stream().anyMatch(list -> registries == null ? !list.kept().get().isEmpty()
                        : !SavedStacks.unreadable(list.kept().get(), list.stackOf(), registries).isEmpty())
                || block != null && block.components().has(ModDataComponents.KEPT_UNREAD.get());
    }

    /**
     * How many stacks {@code blockEntity} keeps in its lists that it can't read now, for its goggles ("N kept for a missing mod"); a kept
     * stack that can be read again does not count, as in {@link #keepsAny}. 0 for any other block and for one in no level (nothing to read
     * by). What its item carried under a key it has no list for is not in it.
     */
    static int count(@javax.annotation.Nullable Object blockEntity) {
        if (!(blockEntity instanceof KeepsUnread keeps) || !(blockEntity instanceof net.minecraft.world.level.block.entity.BlockEntity block)
                || block.getLevel() == null) {
            return 0;
        }
        net.minecraft.core.HolderLookup.Provider registries = block.getLevel().registryAccess();
        return keeps.keptLists().stream().mapToInt(list -> SavedStacks.unreadable(list.kept().get(), list.stackOf(), registries).size()).sum();
    }

    /**
     * One list it keeps: the key it is saved and carried under, where the stack is in an entry (the entry itself, or a part of it), and
     * the block's own field, read and set. {@code keep} is called only as {@link SavedStacks#keepCarried} sets the block down, and only
     * where the block's own call allows it: the Blueprint Printer calls it only while it holds and keeps no schematic, so its {@code keep}
     * never stands a kept one beside a held one. A machine that holds items ({@code machine.HoldsItems}) also empties each list with it as
     * it is cleared.
     */
    record KeptList(String key, Function<CompoundTag, Tag> stackOf, Supplier<List<CompoundTag>> kept, Consumer<List<CompoundTag>> keep) {
    }
}
