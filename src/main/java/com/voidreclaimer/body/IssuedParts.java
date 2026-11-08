package com.voidreclaimer.body;

import com.voidreclaimer.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.voidreclaimer.registry.ModAttachments;

/**
 * Parts that came with a new starter body ({@link Bodies#starter}). A wreck keeps everything a body carried and was built from, and the
 * player goes on in a new starter body, so without this every death would leave a free set of Drone parts to loot. Issued parts are the
 * body's, not the player's: the main body's wreck leaves them out, installed or carried. A shell's wreck keeps them, so scrapping a shell
 * built from them gives them back. Parts made or found go into a wreck as before. Bodies saved before this have no mark, so their parts
 * still go in once.
 *
 * <p>Each issued part carries the player's starter issue number ({@code ModAttachments.STARTER_ISSUE}), raised with each new starter body
 * ({@link #issueStarter}), and fits only the main body of its own issue: parts put away in a chest before a death don't fit the next body,
 * and a shell takes none, or swapping one onto a shell would free the shell's own part before each death (the owner's choices,
 * 2026-11-07). Parts marked before the number read as issue 0, the first, so a part stashed before an older death fits once more.
 */
public final class IssuedParts {
    private IssuedParts() {}

    /** {@code stack} marked as issued with starter body number {@code issue}. */
    public static ItemStack issue(ItemStack stack, int issue) {
        if (!stack.isEmpty()) {
            stack.set(ModDataComponents.ISSUED.get(), issue);
        }
        return stack;
    }

    public static boolean issued(ItemStack stack) {
        return stack.has(ModDataComponents.ISSUED.get());
    }

    /** The starter body number {@code player} is on now: 0 for the first. */
    public static int current(Player player) {
        return player.getData(ModAttachments.STARTER_ISSUE);
    }

    /** Whether {@code stack} may go into the body {@code player} is in: anything not issued, or a part of their main body's issue, in it. */
    public static boolean fits(Player player, ItemStack stack) {
        return refusal(player, stack) == null;
    }

    /** Why {@code stack} may not go into the body {@code player} is in, or null when it may. */
    @javax.annotation.Nullable
    public static BodyRules.Check refusal(Player player, ItemStack stack) {
        Integer issue = stack.get(ModDataComponents.ISSUED.get());
        if (issue == null) {
            return null;
        }
        if (issue != current(player)) {
            return BodyRules.Check.OLD_ISSUE;
        }
        return inShell(player) ? BodyRules.Check.NOT_MAIN_BODY : null;
    }

    /** Whether {@code player} is linked into a shell: the link on a server; on a client, the home dust cap, which is set only while linked. */
    public static boolean inShell(Player player) {
        return player instanceof ServerPlayer server ? server.getData(ModAttachments.LINK).linked()
                : player.getData(ModAttachments.HOME_DUST_CAPACITY) >= 0f;
    }

    /** Gives {@code player} a new starter body, issued under the next number, so the parts of every body before it no longer fit. */
    public static void issueStarter(ServerPlayer player) {
        int next = current(player) + 1;
        player.setData(ModAttachments.STARTER_ISSUE, next);
        Bodies.store(player, Bodies.starter(next));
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

    /** The tooltip line an issued part shows to {@code viewer}: one from an older body says it no longer fits. */
    public static Component tooltip(ItemStack stack, @javax.annotation.Nullable Player viewer) {
        if (viewer != null && refusal(viewer, stack) == BodyRules.Check.OLD_ISSUE) {
            return Component.translatable("tooltip.void_reclaimer.issued_old").withStyle(ChatFormatting.GOLD);
        }
        return Component.translatable("tooltip.void_reclaimer.issued").withStyle(ChatFormatting.GRAY);
    }
}
