package com.voidreclaimer.fabricator;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

/**
 * Why a put into a Fabricator's storage left something over ({@link StoragePut#why}), in the words the Storage tab, the Fabricator's screen
 * and its goggles share. Its {@link #id} is what a computer reads.
 */
public enum StorageRefusal {
    /** It all went in. */
    NONE,
    /** The block reaches no container at all. */
    NO_STORAGE,
    /** No container is for the item: none its labels, what it holds or its emptiness offers the item to, or each of those will not have it. */
    NO_PLACE,
    /** There are containers for the item, and no room left in them. */
    FULL;

    private static final String KEY = "message.void_reclaimer.fabricator.storage.";

    /** What put it so: {@code refused}, whether anything was left over; {@code reached}, any container; {@code full}, one for the item with no room. Pure. */
    static StorageRefusal of(boolean refused, boolean reached, boolean full) {
        if (!refused) {
            return NONE;
        }
        return !reached ? NO_STORAGE : full ? FULL : NO_PLACE;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The reason of that id; {@link #NONE} for one nothing knows. */
    static StorageRefusal byId(String id) {
        for (StorageRefusal why : values()) {
            if (why.id().equals(id)) {
                return why;
            }
        }
        return NONE;
    }

    /** The key of the line that says it, its one argument the item's name. None for {@link #NONE}. */
    public String key() {
        return KEY + id();
    }

    /** The key of the line under it on the screen: what to do about it. */
    public String tipKey() {
        return key() + ".tip";
    }

    public MutableComponent line(ItemStack stack) {
        return Component.translatable(key(), stack.getHoverName());
    }

    /** An item that was left over, one of it, and why. */
    public record Left(StorageRefusal why, ItemStack stack) {
        public static final Left NOTHING = new Left(NONE, ItemStack.EMPTY);

        public Left {
            stack = stack.copyWithCount(Math.min(1, stack.getCount()));
        }

        /** Whether there is something to say: an item was left, and the reason is known. */
        public boolean says() {
            return why != NONE && !stack.isEmpty();
        }

        public MutableComponent line() {
            return why.line(stack);
        }
    }
}
