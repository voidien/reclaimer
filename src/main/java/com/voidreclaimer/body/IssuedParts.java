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

    /**
     * The number a flown helper drone's own body is issued under (drone takeover, {@code link.DroneBodies}): no starter body has it, so
     * such a part fits nothing, and it never leaves its body: it can't be taken off or swapped out ({@link BodyRules}).
     */
    public static final int DRONE_BODY = -1;

    /** Whether {@code stack} is one of a flown drone body's own parts, which belong to no one. */
    public static boolean droneBody(ItemStack stack) {
        Integer issue = stack.get(ModDataComponents.ISSUED.get());
        return issue != null && issue == DRONE_BODY;
    }

    /** {@code stack} marked as a part of a new starter shell ({@link ModDataComponents#STARTER_SHELL}). */
    public static ItemStack starterShell(ItemStack stack) {
        if (!stack.isEmpty()) {
            stack.set(ModDataComponents.STARTER_SHELL.get(), net.minecraft.util.Unit.INSTANCE);
        }
        return stack;
    }

    /**
     * Whether {@code stack} is one of the parts a new starter shell was made with: a lost one's wreck leaves them out ({@link
     * ModDataComponents#STARTER_SHELL}).
     */
    public static boolean ofStarterShell(ItemStack stack) {
        return stack.has(ModDataComponents.STARTER_SHELL.get());
    }

    /** The mark's id as a saved stack's components name it. */
    private static final String STARTER_SHELL_KEY = com.voidreclaimer.VoidReclaimer.id("starter_shell").toString();

    /**
     * {@code items} (saved stacks) with the mark of a new starter shell's part taken off each marked stack, a slot kept; any other entry,
     * one a mod that has gone left unreadable among them, is kept as saved.
     */
    public static ListTag withoutStarterShellMark(ListTag items, HolderLookup.Provider registries) {
        ListTag kept = new ListTag();
        for (int i = 0; i < items.size(); i++) {
            // Only a stack that names the mark is read, so no other (one from a mod that has gone) is parsed and logged for nothing.
            if (items.get(i) instanceof CompoundTag entry && entry.getCompound("components").contains(STARTER_SHELL_KEY)) {
                ItemStack stack = ItemStack.parseOptional(registries, entry);
                if (ofStarterShell(stack)) {
                    stack.remove(ModDataComponents.STARTER_SHELL.get());
                    CompoundTag saved = (CompoundTag) stack.save(registries);
                    if (entry.contains("Slot")) {
                        saved.putByte("Slot", entry.getByte("Slot"));
                    }
                    kept.add(saved);
                    continue;
                }
            }
            kept.add(items.get(i));
        }
        return kept;
    }

    /** The starter body number {@code player} is on now: 0 for the first. */
    public static int current(Player player) {
        return player.getData(ModAttachments.STARTER_ISSUE);
    }

    /** Whether {@code stack} may go into the body {@code player} is in: anything not issued, or a part of their main body's issue, in it. */
    public static boolean fits(Player player, ItemStack stack) {
        return refusal(player, stack) == null;
    }

    /** Why {@code stack} may not go into the body {@code player} is in, or null when it may: not a shell, nor a frame with a body docked in it. */
    @javax.annotation.Nullable
    public static BodyRules.Check refusal(Player player, ItemStack stack) {
        Integer issue = stack.get(ModDataComponents.ISSUED.get());
        if (issue == null) {
            return null;
        }
        if (issue != current(player)) {
            return BodyRules.Check.OLD_ISSUE;
        }
        // A frame with a body docked in it is a shell again once the body undocks, so it takes none either (the reviewer, dock-server).
        return inShell(player) || Bodies.data(player).docked() != null ? BodyRules.Check.NOT_MAIN_BODY : null;
    }

    /** Whether {@code player} is linked into a shell: the link on a server; on a client, the home dust cap, which is set only while linked. */
    public static boolean inShell(Player player) {
        return player instanceof ServerPlayer server ? server.getData(ModAttachments.LINK).linked()
                : player.getData(ModAttachments.HOME_DUST_CAPACITY) >= 0f;
    }

    /**
     * For {@code debug issued}: the starter issue {@code player} is on, and the issued parts in the body they are in (its sections, modules
     * and waiting parts, with those of the bodies docked in it) and in their inventory, each place's count split into this issue's and other issues'.
     */
    public static java.util.List<String> countLines(Player player) {
        int current = current(player);
        // The bodies docked in it too (modular body PR 1b): their parts go wherever the body goes.
        java.util.List<ItemStack> inBody = new java.util.ArrayList<>();
        for (BodyData body : Bodies.data(player).bodies()) {
            inBody.addAll(body.sections().values());
            inBody.addAll(body.modules().values());
            inBody.addAll(body.pending());
        }
        java.util.List<ItemStack> carried = new java.util.ArrayList<>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            carried.add(player.getInventory().getItem(slot));
        }
        return java.util.List.of(player.getScoreboardName() + " is on starter issue " + current + (inShell(player) ? ", in a shell" : ", in the main body"),
                "In the body: " + count(inBody, current), "In the inventory: " + count(carried, current));
    }

    private static String count(java.util.List<ItemStack> stacks, int current) {
        int now = 0;
        int other = 0;
        for (ItemStack stack : stacks) {
            Integer issue = stack.isEmpty() ? null : stack.get(ModDataComponents.ISSUED.get());
            if (issue != null) {
                if (issue == current) {
                    now += stack.getCount();
                } else {
                    other += stack.getCount();
                }
            }
        }
        return (now + other) + " issued (" + now + " of this issue, " + other + " of another)";
    }

    /**
     * {@code body} with the issued parts fitted in it, or waiting in it, marked as of {@code issue}: a parked body climbed into is the main
     * body, whose issue the player is on now, and one parked since before a death has parts of an older ({@link #refusal} would keep one
     * taken off from going back). What it carries keeps its mark, so a part stashed before a death fits no better for passing through it. A
     * flown drone's own parts keep theirs ({@link #DRONE_BODY}). Returns {@code body} itself where there is nothing to change.
     */
    public static BodyData reissued(BodyData body, int issue) {
        BodyData now = body;
        for (var section : body.sections().entrySet()) {
            if (ofOtherIssue(section.getValue(), issue)) {
                now = now.withSection(section.getKey(), issue(section.getValue().copy(), issue));
            }
        }
        for (var module : body.modules().entrySet()) {
            if (ofOtherIssue(module.getValue(), issue)) {
                now = now.withModule(module.getKey(), issue(module.getValue().copy(), issue));
            }
        }
        if (body.pending().stream().anyMatch(stack -> ofOtherIssue(stack, issue))) {
            now = now.withPending(body.pending().stream().map(stack -> ofOtherIssue(stack, issue) ? issue(stack.copy(), issue) : stack).toList());
        }
        return now;
    }

    private static boolean ofOtherIssue(ItemStack stack, int issue) {
        Integer own = stack.isEmpty() ? null : stack.get(ModDataComponents.ISSUED.get());
        return own != null && own != issue && own != DRONE_BODY;
    }

    /** Gives {@code player} a new starter body, issued under the next number, so the parts of every body before it no longer fit. */
    public static void issueStarter(ServerPlayer player) {
        int next = current(player) + 1;
        player.setData(ModAttachments.STARTER_ISSUE, next);
        Bodies.store(player, Bodies.starter(next));
    }

    /** {@code items} without the stacks that are issued parts. An entry that can't be read (an item from a mod that has gone) stays. */
    public static ListTag withoutIssued(ListTag items, HolderLookup.Provider registries) {
        return without(items, IssuedParts::issued, registries);
    }

    /** {@code items} less every stack {@code leaveOut} says goes. */
    public static ListTag without(ListTag items, java.util.function.Predicate<ItemStack> leaveOut, HolderLookup.Provider registries) {
        ListTag kept = new ListTag();
        for (int i = 0; i < items.size(); i++) {
            if (!(items.get(i) instanceof CompoundTag entry) || !leaveOut.test(ItemStack.parseOptional(registries, entry))) {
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
