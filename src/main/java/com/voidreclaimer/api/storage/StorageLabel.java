package com.voidreclaimer.api.storage;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

/**
 * A block entity that says what the container beside it is for, as the Storage Label does (storage sorting, the owner's answers of
 * 2026-12-21). What a player puts into a Fabricator's storage, and what the Fabricator puts there itself, goes first to a container with a
 * label that {@link #matches} the item, then to one that already holds the item, then to one with an {@link #overflow} label that matches it,
 * then to an empty container with no label; what finds none of these stays where it is. Without a label on any container of the storage's
 * own side, whatever has room takes the item.
 *
 * <p>Implement it on a block entity that sits against a container, on any face of any of its blocks: no registration is needed. It is read
 * on the server each time something is put away, so what it answers counts at once, and it must be quick and change nothing. A container may
 * have several labels, and takes what any of them matches. Hoppers, funnels and helper drones do not read labels.
 * One that throws is logged once and matches nothing.
 */
public interface StorageLabel {
    /** The side of this block its container is on. */
    Direction labelledSide();

    /** Whether the label says nothing at all just now, so its container counts as having none. False by default. */
    default boolean isBlank() {
        return false;
    }

    /** Whether the container is for {@code stack}, or, for an {@link #overflow} label, takes it when no other place does. The stack is a copy. */
    boolean matches(ItemStack stack);

    /** Whether this is an overflow label: what it matches comes here only after the labels that are not, and the containers holding the item. */
    default boolean overflow() {
        return false;
    }
}
