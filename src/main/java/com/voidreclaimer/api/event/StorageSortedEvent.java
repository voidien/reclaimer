package com.voidreclaimer.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;

/**
 * Items have just been put away into a container of a block's linked storage, on the game bus and the server side: what a player put in at a
 * Fabricator, what the Fabricator made, or what an undone take or a cancelled job gave back. Once for each container that took some, and only
 * when the whole put is over. For reacting only: to choose where items go, put an {@link com.voidreclaimer.api.storage.StorageLabel} beside
 * the container.
 *
 * <p>What a hopper, a funnel, a helper drone or a hand in the container's own screen moves fires nothing.
 */
public final class StorageSortedEvent extends Event {
    /** Which step of the order let the items into the container. */
    public enum Rule {
        /** A label of the container matches the item. */
        LABEL,
        /** The container held the item already. */
        HOLDS,
        /** An overflow label of the container matches the item. */
        OVERFLOW,
        /** The container was empty and has no label. */
        EMPTY,
        /** It had room, and nothing more was asked: no label steers the storage, sorting is off, or the items were given back. */
        ANY
    }

    private final ServerLevel level;
    private final BlockPos source;
    private final BlockPos container;
    private final ItemStack stack;
    private final Rule rule;

    public StorageSortedEvent(ServerLevel level, BlockPos source, BlockPos container, ItemStack stack, Rule rule) {
        this.level = level;
        this.source = source.immutable();
        this.container = container.immutable();
        this.stack = stack.copy();
        this.rule = rule;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The block whose storage it is: a Fabricator, a Repair Bay, or a drone's pad. */
    public BlockPos getSource() {
        return source;
    }

    /** The container's place: the lower half of a double chest, the controller of a vault, else its block. */
    public BlockPos getContainer() {
        return container;
    }

    /** What went in, with how many. A copy. */
    public ItemStack getStack() {
        return stack.copy();
    }

    public Rule getRule() {
        return rule;
    }
}
