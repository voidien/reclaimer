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
     * Whether {@code blockEntity} keeps any stack it can't read: such a block is never taken apart for its dust, which would leave no item
     * to carry them (the Salvage Tool, the Salvage Turtle); it breaks as any block and drops itself carrying them (the owner's answer of
     * 2026-11-28, {@code n1128q-ingredient-carrying}). What its item carried and it left untaken, in its own components (a printer's
     * schematic, a key it has no list for: {@code SavedStacks.keepOtherKeys}), counts too.
     */
    static boolean keepsAny(@javax.annotation.Nullable Object blockEntity) {
        return blockEntity instanceof KeepsUnread keeps && (keeps.keptLists().stream().anyMatch(list -> !list.kept().get().isEmpty())
                || blockEntity instanceof net.minecraft.world.level.block.entity.BlockEntity block
                && block.components().has(ModDataComponents.KEPT_UNREAD.get()));
    }

    /**
     * One list it keeps: the key it is saved and carried under, where the stack is in an entry (the entry itself, or a part of it), and
     * the block's own field, read and set. {@code keep} is called only as {@link SavedStacks#keepCarried} sets the block down, and only
     * where the block's own call allows it: the Blueprint Printer calls it only while it holds and keeps no schematic, so its {@code keep}
     * never stands a kept one beside a held one.
     */
    record KeptList(String key, Function<CompoundTag, Tag> stackOf, Supplier<List<CompoundTag>> kept, Consumer<List<CompoundTag>> keep) {
    }
}
