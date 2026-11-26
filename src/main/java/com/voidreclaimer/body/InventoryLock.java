package com.voidreclaimer.body;

import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.energy.Energy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;

/**
 * Main-inventory rows unlocked by the body: the hotbar always, then one row per frame base row and storage row
 * ({@link BodyStats#rows()}); a flown drone's body opens slot 0 alone, the drone's one cargo stack (drone takeover PR 3, the owner's
 * {@code ar1116-drone-body}; {@link BodyRules#droneBody}, read from the synced body, so both sides agree). Locked slots can't take new items (they can still be emptied, so nothing is ever
 * trapped). Creative and spectator players are not limited. Enforced by {@code InventoryLockMixin} (picking up and
 * {@code Inventory#add}), {@code SlotLockMixin} (menus) and {@code PlayerInvLockMixin} (NeoForge's player item handler, which
 * {@code ItemHandlerHelper.giveItemToPlayer} and addons use).
 */
public final class InventoryLock {
    /** Hotbar slots 0..8 are always usable. */
    private static final int HOTBAR = 9;
    /** The slots a flown drone's body opens: its one cargo stack, in slot 0. */
    public static final int DRONE_SLOTS = 1;
    /** Player main inventory size (hotbar + 3 rows). */
    private static final int MAIN = 36;

    private InventoryLock() {}

    /**
     * Whether a new item should keep out of the selected slot: an empty hand is what holds a tool module, so filling it
     * would switch the tool off. {@code InventoryLockMixin} still uses the slot when it is the only one free, so nothing
     * is ever refused for this, unless the tool {@link #keepsHandEmpty keeps the hand empty}.
     */
    public static boolean keepsHandFree(Player player) {
        return Modules.activeType(player) != null;
    }

    /**
     * Whether a new item never goes into the empty hand, not even as the last slot free: the active tool works on its own
     * ({@code ToolModuleType#worksOnItsOwn}, the Tractor Beam), so it is what brought the item, and an item in the hand would switch it off
     * and be set down as a block by the use still held (the owner's answer of 2026-11-26, row n1126b-beam-sets-the-drop; replay finding
     * 63: a mined Depot drawn into the hand was placed where the crosshair pointed). The item stays out and {@link PackFull} says why.
     */
    public static boolean keepsHandEmpty(Player player) {
        com.voidreclaimer.api.body.ToolModuleType type = Modules.activeType(player);
        return type != null && type.worksOnItsOwn();
    }

    /**
     * Whether a new item put straight into main-inventory slot {@code index} should be refused there: a locked slot (empty or not: a
     * locked slot that holds the same item takes no more of it, as with {@code Inventory#add}), or the empty hand
     * that holds a tool module while another open slot is empty (or always, for a tool that {@link #keepsHandEmpty keeps the hand empty}). The same choice {@code InventoryLockMixin} makes for
     * {@code Inventory#add}, for code that fills one slot at a time (NeoForge's {@code PlayerMainInvWrapper}).
     */
    public static boolean keepsOut(Inventory inventory, int index) {
        Player player = inventory.player;
        if (isLocked(player, index)) {
            return true;
        }
        if (index != inventory.selected || !inventory.items.get(index).isEmpty() || !keepsHandFree(player)) {
            return false;
        }
        if (keepsHandEmpty(player)) {
            return true;
        }
        for (int i = 0; i < inventory.items.size(); i++) {
            if (i != index && inventory.items.get(i).isEmpty() && !isLocked(player, i)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether a slot is give-only (the owner's answer of 2026-11-25, row n1125b-give-only-slots): locked, yet still holding items, which can
     * only be taken out. A body with fewer slots than it had leaves them there, and nothing said so before the screen's frame and tooltip.
     */
    public static boolean giveOnly(boolean locked, boolean holdsItem) {
        return locked && holdsItem;
    }

    /** How many main-inventory slots the body opens, as the body panel says it: a flown drone's body its one, any other its parts' count. */
    public static int openSlots(Player player) {
        return BodyRules.droneBody(Bodies.data(player)) ? DRONE_SLOTS : Bodies.stats(player).inventorySlots();
    }

    /** Whether main-inventory slot {@code index} (0..35) is locked. Other indices (armor, offhand) never are. */
    public static boolean isLocked(Player player, int index) {
        return isLocked(player, index, Bodies.stats(player).inventorySlots());
    }

    /** As {@link #isLocked(Player, int)}, for a body that would unlock {@code slots} main-inventory slots. */
    public static boolean isLocked(Player player, int index, int slots) {
        if (index < 0 || index >= MAIN || Energy.isExempt(player)) {
            return false;
        }
        if (BodyRules.droneBody(Bodies.data(player))) {
            return index >= DRONE_SLOTS;
        }
        return index >= HOTBAR && index >= slots;
    }
}
