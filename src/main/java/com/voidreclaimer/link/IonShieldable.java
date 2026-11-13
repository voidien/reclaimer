package com.voidreclaimer.link;

import net.minecraft.world.item.ItemStack;

/** A block entity that takes an Ion Shield Upgrade. It holds on to the item, and the block drops it. */
public interface IonShieldable {
    /** The upgrade it holds, or an empty stack. */
    ItemStack ionShield();

    void setIonShield(ItemStack stack);

    default boolean shielded() {
        return !ionShield().isEmpty();
    }

    /** Saved upgrades it keeps as saved, that couldn't be read whole or had no room (extensibility rule 9); they drop with it if they can be read by then. */
    default java.util.List<net.minecraft.nbt.CompoundTag> keptIonShields() {
        return java.util.List.of();
    }
}
