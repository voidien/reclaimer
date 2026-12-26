package com.voidreclaimer.hull;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The game's own crafting grid on a Galley Counter. The server's side only: a client is told it is a crafting table's, and shows that screen.
 * What is left on the grid goes back to the player as it closes, as from a crafting table.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class GalleyMenu extends CraftingMenu {
    private final ContainerLevelAccess at;

    GalleyMenu(int id, Inventory inventory, ContainerLevelAccess at) {
        super(id, inventory, at);
        this.at = at;
    }

    /** The game's own check, of a counter: its reach is one Sable corrects aboard a vessel. */
    @Override
    public boolean stillValid(Player player) {
        return stillValid(at, player, ModBlocks.GALLEY_COUNTER.get());
    }

    /**
     * Before a player who leaves is saved: the game closes the grid only after that, and throws what is on it on the floor, which a vessel
     * flies away from.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        Player player = event.getEntity();
        if (player.isAlive() && player.containerMenu instanceof GalleyMenu galley) {
            // Slot 0 is the result, which is not made yet.
            for (int slot = 1; slot <= 9; slot++) {
                player.getInventory().placeItemBackInInventory(galley.getSlot(slot).remove(Integer.MAX_VALUE));
            }
            player.getInventory().placeItemBackInInventory(galley.getCarried());
            galley.setCarried(ItemStack.EMPTY);
        }
    }
}
