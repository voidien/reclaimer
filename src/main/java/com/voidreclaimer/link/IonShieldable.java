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
}
