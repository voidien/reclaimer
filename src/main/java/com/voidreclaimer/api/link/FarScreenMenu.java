package com.voidreclaimer.api.link;

import javax.annotation.Nullable;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * A menu a {@link FarScreenHost} makes, which may be opened from afar. Opened so, it is controls only: it must offer no player inventory
 * slots, take no slot click and move nothing by shift-click, so no item goes to or from the player's body; and it looks its block up
 * through itself, never through {@code player.level()}, since a far machine can be in another dimension.
 *
 * <p>Its server constructor keeps {@link #opening}; the host's {@code writeClientSideData} calls {@link #write} after the block's
 * position; the client constructor keeps {@link #read} after reading that position. Its {@code stillValid} asks the check when there is
 * one ({@link FarScreenCheck#stillValid}), and the usual reach otherwise.
 */
public interface FarScreenMenu {
    /** How it was opened from afar, or null when it was opened by hand at the block. */
    @Nullable
    FarScreenCheck far();

    /** In a menu's server constructor: the check for a menu being opened from afar for {@code player}, or null for one opened by hand. */
    @Nullable
    static FarScreenCheck opening(Player player) {
        return com.voidreclaimer.link.FarMenus.opening(player);
    }

    /** In a host's {@code writeClientSideData}, after the position: whether {@code menu} was opened from afar. */
    static void write(AbstractContainerMenu menu, FriendlyByteBuf buffer) {
        com.voidreclaimer.link.FarMenus.write(menu, buffer);
    }

    /** In a menu's client constructor, after its position: the check for a menu opened from afar, or null for one opened by hand. */
    @Nullable
    static FarScreenCheck read(FriendlyByteBuf buffer) {
        return com.voidreclaimer.link.FarMenus.read(buffer);
    }
}
