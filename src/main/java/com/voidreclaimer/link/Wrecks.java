package com.voidreclaimer.link;

import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * What is left of a destroyed shell. It keeps the shell's look, but everything it carried or was built from, sections and modules
 * too, is one list of stacks that a player takes out by hand. Nothing goes on the floor, because a stack on the floor despawns.
 */
public final class Wrecks {
    /** Blocks a tick: 0.3 blocks a second, about a kilometre an hour, and only while it is loaded. */
    private static final double DRIFT = 0.015;

    private Wrecks() {}

    /** Turns {@code shell} into a wreck in place: the same entity, so the same id and the same chunk. */
    static void make(BodyHost shell) {
        HolderLookup.Provider registries = shell.registryAccess();
        ListTag contents = shell.items();
        BodyData body = shell.getData(ModAttachments.BODY);
        body.sections().values().forEach(stack -> add(contents, stack, registries));
        body.modules().values().forEach(stack -> add(contents, stack, registries));
        body.pending().forEach(stack -> add(contents, stack, registries));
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

    /** Its owner gives up an idle shell: it becomes a wreck to loot like any other. Nothing else ends a parked shell. */
    static void scrap(ServerPlayer player, BodyHost shell) {
        if (!player.getUUID().equals(shell.owner())) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.shell.not_yours"), true);
            return;
        }
        make(shell);
        player.displayClientMessage(Component.translatable("message.void_reclaimer.shell.scrapped"), true);
        Links.saveNow(player.getServer());
    }

    private static void add(ListTag contents, ItemStack stack, HolderLookup.Provider registries) {
        if (!stack.isEmpty()) {
            contents.add(stack.save(registries));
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
        for (int i = 0; i < contents.size(); i++) {
            ItemStack stack = ItemStack.parseOptional(registries, contents.getCompound(i));
            if (stack.isEmpty()) {
                // An item from a mod that has gone stays, in case the mod comes back.
                if (!contents.getCompound(i).isEmpty()) {
                    left.add(contents.get(i));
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
        if (left.isEmpty()) {
            Links.destroyed(wreck);
            wreck.discard();
            player.displayClientMessage(Component.translatable("message.void_reclaimer.wreck.empty", taken), true);
        } else {
            Links.salvaged(wreck);
            player.displayClientMessage(Component.translatable("message.void_reclaimer.wreck.left", taken, left.size()), true);
        }
        Links.saveNow(player.getServer());
    }
}
