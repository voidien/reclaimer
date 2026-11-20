package com.voidreclaimer.api.link;

import javax.annotation.Nullable;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * A menu a {@link FarScreenHost} makes, which may be opened from afar. Opened so, it is controls only: it must offer no player inventory
 * slots and move nothing itself, so no item goes to or from the player's body; the server runs no slot click for it, shift-click
 * included, whatever the menu does with one (so a menu's own refusal is no longer needed, though harmless); and it looks its block up
 * through itself, never through {@code player.level()}, since a far machine can be in another dimension.
 *
 * <p>Its server constructor keeps {@link #opening}; the host's {@code writeClientSideData} calls {@link #write} after the block's
 * position; the client constructor keeps {@link #read} after reading that position. Its {@code stillValid} asks the check when there is
 * one ({@link FarScreenCheck#stillValid}), and the usual reach otherwise.
 *
 * <p>What else holds, or a far open goes wrong:
 * <ul>
 *   <li>The client has no copy of a far block: the screen shows only what the menu carries (data slots, its own payloads), and never
 *       reads {@code level.getBlockEntity} for it.</li>
 *   <li>Every open, by hand too, goes through the host's {@code writeClientSideData} (as {@code player.openMenu(host)} does), since the
 *       client constructor reads the far flag after the position.</li>
 *   <li>A button acts through {@code clickMenuButton}, which vanilla runs only while {@code stillValid} holds; a payload of the
 *       addon's own must ask {@code stillValid} itself and act on the menu's block.</li>
 *   <li>A far open whose menu kept any of the body's slots is shut at once and refused.</li>
 * </ul>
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
