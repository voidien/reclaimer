package com.voidreclaimer.body;

import com.voidreclaimer.VoidReclaimer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * "PACK FULL" on the action bar while a body is touching an item it has no room for (the owner's answer of 2026-11-25, Running page row
 * n1125b-full-pack-cue). Vanilla says nothing when a pickup is refused: the item just stays on the floor under the player, and the
 * Tractor Beam pulls it in to the same end. The look is the pickup's own box, once every {@link #EVERY} ticks, which is also how often the
 * line comes again: the action bar keeps a line for three seconds, so it stays up while the item is there and goes when the pack has room.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class PackFull {
    public static final String KEY = "message.void_reclaimer.pack_full";
    /** Ticks between looks, and so between showings: three seconds. */
    static final int EVERY = 60;

    private PackFull() {}

    /** Whether this tick of a player is a look. Pure. */
    static boolean looks(int tickCount) {
        return tickCount % EVERY == 0;
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && looks(player.tickCount) && refusing(player)) {
            player.displayClientMessage(Component.translatable(KEY).withStyle(ChatFormatting.GOLD), true);
        }
    }

    /** Whether an item the player could pick up now lies in the pickup's box and the pack has no room for it. */
    public static boolean refusing(ServerPlayer player) {
        if (player.isSpectator() || !player.isAlive()) {
            return false;
        }
        // Vanilla's pickup box.
        AABB reach = player.getBoundingBox().inflate(1.0, 0.5, 1.0);
        for (ItemEntity drop : player.level().getEntitiesOfClass(ItemEntity.class, reach, item -> item.isAlive() && !item.hasPickUpDelay())) {
            if (!takes(player.getInventory(), drop.getItem())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether {@code pack} would take at least some of {@code stack}: an open empty slot, or an open stack of the same with room, the offhand
     * included. A slot the body has not unlocked is neither ({@link InventoryLock}), as it is not for a pickup ({@code InventoryLockMixin}): a
     * body with rows locked has empty slots that take nothing, and counting them would say "room" where the item stays on the floor. Nor
     * is the empty hand of a Tractor Beam, which never takes what it draws in (row n1126b-beam-sets-the-drop).
     */
    public static boolean takes(Inventory pack, ItemStack stack) {
        for (int i = 0; i < pack.items.size(); i++) {
            ItemStack held = pack.items.get(i);
            if (!InventoryLock.isLocked(pack.player, i) && (held.isEmpty() ? !handKept(pack, i) : roomFor(held, stack))) {
                return true;
            }
        }
        return roomFor(pack.offhand.get(0), stack);
    }

    /** The empty hand of a tool that works on its own is no room: nothing is put there ({@link InventoryLock#keepsHandEmpty}). */
    private static boolean handKept(Inventory pack, int slot) {
        return slot == pack.selected && InventoryLock.keepsHandEmpty(pack.player);
    }

    private static boolean roomFor(ItemStack held, ItemStack stack) {
        return !held.isEmpty() && ItemStack.isSameItemSameComponents(held, stack) && held.isStackable() && held.getCount() < held.getMaxStackSize();
    }
}
