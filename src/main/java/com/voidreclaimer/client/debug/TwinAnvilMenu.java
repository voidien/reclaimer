package com.voidreclaimer.client.debug;

import com.voidreclaimer.VoidReclaimer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;

/**
 * The anvil twin's client menu ({@link VanillaScreens}): it keeps every name to itself. Vanilla's anvil screen sends a rename to the server
 * only when its menu says the name changed ({@code AnvilScreen.onNameChanged}), and this menu never says so: not for the empty name the
 * screen's {@code init} gives the box on opening, not for the name a {@code resize} (a GUI-scale change, a window resize) puts back into
 * the new box, and not for typing. With {@code nameIsPicture} (the {@code anvilname} twin option) the name is only a picture in the box and
 * the menu ignores it; otherwise it takes it as a client's anvil does, so typing still shows the renamed result.
 */
public final class TwinAnvilMenu extends AnvilMenu {
    private final boolean nameIsPicture;
    private int kept;

    public TwinAnvilMenu(int containerId, Inventory inventory, boolean nameIsPicture) {
        super(containerId, inventory);
        this.nameIsPicture = nameIsPicture;
    }

    /** Takes the name locally (unless it is a picture) and always answers that nothing changed, so no rename is sent. */
    @Override
    public boolean setItemName(String name) {
        kept++;
        if (!nameIsPicture) {
            super.setItemName(name);
        }
        VoidReclaimer.LOGGER.info("[twinoption] the anvil twin kept a name to itself, no rename sent ({} so far): \"{}\"", kept, name);
        return false;
    }

    /** How many names the screen gave this menu, each of which a real anvil could have sent. */
    public int kept() {
        return kept;
    }
}
