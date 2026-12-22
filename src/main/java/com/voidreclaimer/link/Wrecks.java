package com.voidreclaimer.link;

import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.IssuedParts;
import com.voidreclaimer.registry.ModAttachments;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * What is left of a destroyed shell. It keeps the shell's look, but everything it carried or was built from, sections and modules
 * too, is one list of stacks that a player takes out by hand; a main body's wreck less the parts issued with a new body ({@link IssuedParts}). Nothing goes on the floor, because a stack on the floor despawns.
 */
public final class Wrecks {
    /** Blocks a tick: 0.3 blocks a second, about a kilometre an hour, and only while it is loaded. */
    private static final double DRIFT = 0.015;

    private Wrecks() {}

    /** A shell's wreck, which keeps everything: {@link #make(BodyHost, boolean)} without leaving out issued parts. */
    static void make(BodyHost shell) {
        make(shell, false);
    }

    /**
     * Turns {@code shell} into a wreck in place: the same entity, so the same id and the same chunk. A main body's wreck ({@code mainBody})
     * leaves out the parts issued with a new body, carried or installed, as the player goes on in a new one, or every death would make
     * a set (body.IssuedParts). A shell's wreck keeps them: scrapping a shell built from them gives them back.
     */
    static void make(BodyHost shell, boolean mainBody) {
        make(shell, mainBody ? (Predicate<ItemStack>) IssuedParts::issued : null);
    }

    /**
     * {@link #make(BodyHost, boolean)} leaving out what {@code leaveOut} names: a flown drone body's wreck leaves out only the body's own
     * parts ({@code DroneBodies.own}), so a main body's issued part it held is kept, as leaving it would have taken that part home. With
     * none ({@code null}), a shell's wreck, everything is kept.
     *
     * <p>A new starter shell's own parts ({@link IssuedParts#ofStarterShell}), those it is built from, are left out of any lost body's
     * wreck, whatever {@code leaveOut} says; what it carries is kept (the owner's answer of 2026-12-03, row n1121b-lost-unreadable-home).
     */
    static void make(BodyHost shell, @javax.annotation.Nullable Predicate<ItemStack> leaveOut) {
        make(shell, leaveOut, true);
    }

    /**
     * {@link #make(BodyHost, Predicate)}, for a body {@code lost}, or scrapped: a scrapped new starter shell keeps its own parts, without
     * their mark, so they are a spare set of the main body's issue as any issued part is. Whatever a wreck keeps loses the mark, a marked
     * part carried in the hold too, so the same part never comes out of it twice in two kinds that will not stack.
     */
    private static void make(BodyHost shell, @javax.annotation.Nullable Predicate<ItemStack> leaveOut, boolean lost) {
        HolderLookup.Provider registries = shell.registryAccess();
        // What a wreck keeps is an ordinary item: a new starter shell's part carried in a hold loses its mark too.
        ListTag contents = IssuedParts.withoutStarterShellMark(leaveOut == null ? shell.items() : IssuedParts.without(shell.items(), leaveOut, registries),
                registries);
        if (leaveOut != null) {
            // A carried part left out (an issued core) still hands its HUD Link to the wreck: only the part was issued.
            ListTag carried = shell.items();
            for (int i = 0; i < carried.size(); i++) {
                if (carried.get(i) instanceof CompoundTag entry) {
                    ItemStack stack = ItemStack.parseOptional(registries, entry);
                    if (leaveOut.test(stack)) {
                        keepLink(contents, stack, registries);
                    }
                }
            }
        }
        BodyData body = shell.getData(ModAttachments.BODY);
        // A body docked in the frame (and one docked in it) is in the wreck too.
        for (BodyData each : body.bodies()) {
            each.sections().values().forEach(stack -> addBuilt(contents, stack, leaveOut, lost, registries));
            each.modules().values().forEach(stack -> addBuilt(contents, stack, leaveOut, lost, registries));
            each.pending().forEach(stack -> add(contents, unmarked(stack), leaveOut, registries));
            // Parts and items from a mod that has gone go in as saved, and salvage leaves them until the mod comes back. The wreck's
            // body is only its look, so it lets them go: kept in both, they would be two once the mod is back. A docked body is the same.
            BodyData.Unread unread = each.unread();
            unread.sections().forEach(entry -> keep(contents, entry, true));
            unread.modules().forEach(entry -> keep(contents, entry, true));
            unread.pending().forEach(entry -> keep(contents, entry, false));
            unread.docked().forEach(saved -> contents.addAll(BodyData.savedItems(saved)));
        }
        if (!body.unread().equals(BodyData.Unread.NONE) || body.docked() != null) {
            // The client is sent the docked body (its look, modular body PR 3), so it hears that the wreck holds none now: setting the
            // body sends it to whoever tracks the shell.
            shell.setData(ModAttachments.BODY, body.withUnread(BodyData.Unread.NONE).withDocked(null));
        }
        shell.setItems(contents);
        shell.setEffects(new ListTag());
        shell.removeAllEffects();
        shell.setRole(HostRole.WRECK);
        shell.setHealth(shell.getMaxHealth());
        shell.setDeltaMovement(Vec3.ZERO);
        Links.note(shell);
    }

    /** A main body goes on moving a little. The way it died has nothing to do with it: a wreck that flew off at speed could never be found. */
    static void setDrifting(BodyHost wreck) {
        var random = wreck.getRandom();
        Vec3 way = new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5);
        wreck.setDrift(way.lengthSqr() < 1.0e-4 ? new Vec3(DRIFT, 0.0, 0.0) : way.normalize().scale(DRIFT));
    }

    /**
     * Its owner gives up an idle shell: it becomes a wreck to loot like any other. Nothing else ends a parked shell. A player is asked first,
     * and a second click on it in time does it ({@link ScrapAsk}). A machine's click has nobody to ask, so it scraps at once.
     */
    static void scrap(ServerPlayer player, BodyHost shell) {
        if (!player.getUUID().equals(shell.owner())) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.shell.not_yours"), true);
            return;
        }
        if (!(player instanceof net.neoforged.neoforge.common.util.FakePlayer)) {
            long now = shell.level().getGameTime();
            boolean confirmed = player.getData(ModAttachments.SCRAP_ASK).confirmedBy(shell.getUUID(), now);
            player.setData(ModAttachments.SCRAP_ASK, confirmed ? ScrapAsk.NONE : new ScrapAsk(shell.getUUID(), now));
            if (!confirmed) {
                player.displayClientMessage(Component.translatable("message.void_reclaimer.shell.scrap_confirm"), true);
                return;
            }
        }
        make(shell, null, false);
        // The list is saved now and the shell's chunk is not: a crash would bring the chunk's shell back whole under a list that
        // says wreck. So the wreck is a new generation with its copy in the outbox, as after a salvage: the chunk's shell is then an old copy,
        // and goes when the wreck is rebuilt (BodyHost.restore) or at its own next check (Links.replaced).
        Links.salvaged(shell);
        player.displayClientMessage(Component.translatable("message.void_reclaimer.shell.scrapped"), true);
        Links.saveNow(player.getServer());
    }

    /** A kept entry's item as saved: a section's or module's under its {@code item}, a waiting item as it is. */
    private static void keep(ListTag contents, Tag entry, boolean inEntry) {
        if (entry instanceof CompoundTag compound) {
            CompoundTag item = inEntry ? compound.getCompound("item") : compound;
            if (!item.isEmpty()) {
                contents.add(item.copy());
            }
        }
    }

    /** A part the body is built from: one of a new starter shell's own is left out of a lost body's wreck, and loses its mark in a scrap. */
    private static void addBuilt(ListTag contents, ItemStack stack, @javax.annotation.Nullable Predicate<ItemStack> leaveOut, boolean lost,
                                 HolderLookup.Provider registries) {
        if (!lost || !IssuedParts.ofStarterShell(stack)) {
            add(contents, unmarked(stack), leaveOut, registries);
        } else {
            keepLink(contents, stack, registries);
        }
    }

    /** {@code stack} without a new starter shell's mark: what a wreck keeps is an ordinary item. */
    private static ItemStack unmarked(ItemStack stack) {
        if (!IssuedParts.ofStarterShell(stack)) {
            return stack;
        }
        ItemStack kept = stack.copy();
        kept.remove(com.voidreclaimer.registry.ModDataComponents.STARTER_SHELL.get());
        return kept;
    }

    private static void add(ListTag contents, ItemStack stack, @javax.annotation.Nullable Predicate<ItemStack> leaveOut, HolderLookup.Provider registries) {
        if (!stack.isEmpty() && (leaveOut == null || !leaveOut.test(stack))) {
            contents.add(stack.save(registries));
        } else {
            keepLink(contents, stack, registries);
        }
    }

    /**
     * The HUD Link a part left out of the wreck carries (an issued core, a new starter shell's, a flown drone body's own), into the wreck on
     * its own: the part was issued and goes, the Link the player made does not ({@code body.HudLinks}).
     */
    private static void keepLink(ListTag contents, ItemStack left, HolderLookup.Provider registries) {
        if (!left.isEmpty() && com.voidreclaimer.api.body.HudLink.carries(left)) {
            contents.add(com.voidreclaimer.body.HudLinks.takeOff(left.copy()).save(registries));
        }
    }

    /**
     * Moves what fits into {@code player}'s inventory. An emptied wreck goes, and takes its outbox with it, or a crash would bring it back full;
     * one that has things left has them, and only them, put in its outbox, for the same reason.
     */
    static void salvage(ServerPlayer player, BodyHost wreck) {
        // Their list is not in memory to be told, so taking from their wreck now could bring it back full when they next log in.
        if (wreck.owner() != null && Links.owner(wreck) == null) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.wreck.owner_away"), true);
            return;
        }
        HolderLookup.Provider registries = player.registryAccess();
        Inventory inventory = player.getInventory();
        ListTag contents = wreck.items();
        ListTag left = new ListTag();
        int taken = 0;
        int unread = 0;
        for (int i = 0; i < contents.size(); i++) {
            // Read whole or not at all: a lenient read would hand over a known item stripped of a gone mod's component.
            ItemStack stack = com.voidreclaimer.registry.SavedStacks.readWhole(registries, contents.getCompound(i)).orElse(ItemStack.EMPTY);
            if (stack.isEmpty()) {
                // An item from a mod that has gone stays, in case the mod comes back.
                if (!contents.getCompound(i).isEmpty()) {
                    left.add(contents.get(i));
                    unread++;
                }
                continue;
            }
            int before = stack.getCount();
            inventory.add(stack);
            if (stack.getCount() < before) {
                taken++;
            }
            if (!stack.isEmpty()) {
                left.add(stack.save(registries));
            }
        }
        wreck.setItems(left);
        // Dust that waited in the body comes out as its items do: what there is room for, and the rest stays.
        // A machine's hand (a Deployer) takes items only: dust in its reserve would be gone, so it stays for a player.
        float dust = player instanceof FakePlayer ? 0f : LeftDust.pour(player, wreck);
        float dustLeft = LeftDust.in(wreck).total();
        if (left.isEmpty() && dustLeft > 0f) {
            Links.salvaged(wreck);
            player.displayClientMessage(Component.translatable("message.void_reclaimer.wreck.dust_left", stacks(taken), (int) Math.floor(dust),
                    (int) Math.ceil(dustLeft)), true);
        } else if (left.isEmpty()) {
            Links.destroyed(wreck);
            wreck.discard();
            player.displayClientMessage(Component.translatable("message.void_reclaimer.wreck.empty", stacks(taken)), true);
        } else {
            Links.salvaged(wreck);
            player.displayClientMessage(leftLine(taken, left.size() - unread, unread), true);
        }
        Links.saveNow(player.getServer());
    }

    /** What salvage took and left: {@code noRoom} stacks that did not fit, and {@code unread} that no room would free, as their mod isn't loaded. */
    private static Component leftLine(int taken, int noRoom, int unread) {
        if (unread == 0) {
            return Component.translatable("message.void_reclaimer.wreck.left", stacks(taken), noRoom);
        }
        return noRoom == 0 ? Component.translatable("message.void_reclaimer.wreck.left_unread", stacks(taken), unread)
                : Component.translatable("message.void_reclaimer.wreck.left_both", stacks(taken), noRoom, unread);
    }

    /** "1 stack" or "3 stacks", for the salvage line. */
    static Component stacks(int count) {
        return count == 1 ? Component.translatable("message.void_reclaimer.wreck.stacks_one")
                : Component.translatable("message.void_reclaimer.wreck.stacks", count);
    }
}
