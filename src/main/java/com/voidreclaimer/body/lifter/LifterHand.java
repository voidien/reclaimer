package com.voidreclaimer.body.lifter;

import com.voidreclaimer.network.PlayerCache;
import com.voidreclaimer.registry.ModDataComponents;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * A pack that holds a block, moved about in the creative inventory. There the client says what each slot has now, and it was never sent what the
 * block holds ({@link LifterLoad#shown}), so its word alone would empty a chest. The server keeps the loads a player's slots gave up a moment
 * ago and gives the whole of one back to the pack that comes with its id. Kept for as long as the player is there; server thread only.
 */
public final class LifterHand {
    /** How many loads a player can have between slots: more than a hand ever holds. */
    static final int MOST = 8;

    private static final PlayerCache<Map<UUID, LifterLoad>> TAKEN = PlayerCache.create("lifter creative hand");

    private LifterHand() {}

    /** {@code said}, what a creative client says slot {@code slot} has now (under 0: thrown out), with what the server knows of its load. */
    public static ItemStack whole(ServerPlayer player, int slot, ItemStack said) {
        LifterLoad had = slot >= 1 && slot < player.inventoryMenu.slots.size() ? Lifters.load(player.inventoryMenu.getSlot(slot).getItem()) : null;
        LifterLoad load = Lifters.load(said);
        UUID id = load == null || load.block().isPresent() ? null : load.id().orElse(null);
        if (had != null && had.block().isPresent() && had.id().isPresent()) {
            if (had.id().get().equals(id)) {
                return with(said, had);
            }
            keep(player, had.id().get(), had);
        }
        LifterLoad known = id == null ? null : known(player, id);
        return known == null ? said : with(said, known);
    }

    private static ItemStack with(ItemStack said, LifterLoad load) {
        ItemStack whole = said.copy();
        whole.set(ModDataComponents.LIFTER_LOAD.get(), load);
        return whole;
    }

    private static void keep(ServerPlayer player, UUID id, LifterLoad load) {
        Map<UUID, LifterLoad> taken = TAKEN.get(player.getUUID());
        if (taken == null) {
            taken = new LinkedHashMap<>();
            TAKEN.put(player.getUUID(), taken);
        }
        taken.remove(id);
        taken.put(id, load);
        if (taken.size() > MOST) {
            taken.remove(taken.keySet().iterator().next());
        }
    }

    /** The load {@code id}: one a slot gave up, or one still in a slot, as two that swap have the second said first. */
    @Nullable
    private static LifterLoad known(ServerPlayer player, UUID id) {
        Map<UUID, LifterLoad> taken = TAKEN.get(player.getUUID());
        LifterLoad load = taken == null ? null : taken.remove(id);
        if (load != null) {
            return load;
        }
        for (Slot slot : player.inventoryMenu.slots) {
            LifterLoad there = Lifters.load(slot.getItem());
            if (there != null && there.block().isPresent() && id.equals(there.id().orElse(null))) {
                return there;
            }
        }
        return null;
    }
}
