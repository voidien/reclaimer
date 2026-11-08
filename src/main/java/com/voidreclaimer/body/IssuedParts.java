package com.voidreclaimer.body;

import com.voidreclaimer.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;

/**
 * Parts that came with a new starter body ({@link Bodies#starter}). A wreck keeps everything a body carried and was built from, and the
 * player goes on in a new starter body, so without this every death would leave a free set of Drone parts to loot. Issued parts are the
 * body's, not the player's: the main body's wreck leaves them out, installed or carried. A shell's wreck keeps them, so scrapping a shell
 * built from them gives them back. Parts made or found go into a wreck as before. Bodies saved before this have no mark, so their parts
 * still go in once. Parts put away in a chest before a death still come back (the owner's call, PROGRESS.md "Decisions pending").
 */
public final class IssuedParts {
    private IssuedParts() {}

    /** {@code stack} marked as issued with a new body. */
    public static ItemStack issue(ItemStack stack) {
        if (!stack.isEmpty()) {
            stack.set(ModDataComponents.ISSUED.get(), Unit.INSTANCE);
        }
        return stack;
    }

    public static boolean issued(ItemStack stack) {
        return stack.has(ModDataComponents.ISSUED.get());
    }

    /** {@code items} without the stacks that are issued parts. An entry that can't be read (an item from a mod that has gone) stays. */
    public static ListTag withoutIssued(ListTag items, HolderLookup.Provider registries) {
        ListTag kept = new ListTag();
        for (int i = 0; i < items.size(); i++) {
            if (!(items.get(i) instanceof CompoundTag entry) || !issued(ItemStack.parseOptional(registries, entry))) {
                kept.add(items.get(i));
            }
        }
        return kept;
    }

    /** The tooltip line an issued part shows. */
    public static Component tooltip() {
        return Component.translatable("tooltip.void_reclaimer.issued").withStyle(ChatFormatting.GRAY);
    }
}
