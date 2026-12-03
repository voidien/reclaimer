package com.voidreclaimer.station;

import com.voidreclaimer.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.entity.BlockEntity;

/** A Station Core's screen: the station's chest, a page at a time ({@link PagedChestMenu}), under its name. */
public class StationCoreMenu extends PagedChestMenu {
    /** The chest's first row, under its pane's header; the body's inventory 6 px under that pane, as on every machine on the standard. */
    public static final int CHEST_Y = 34;
    public static final int INVENTORY_Y = 95;
    public static final int HOTBAR_Y = 153;

    /** On the client: the slots and numbers arrive from the server. */
    public StationCoreMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, buffer.readBlockPos(), null, com.voidreclaimer.link.FarMenus.read(buffer));
    }

    /** On the server, for {@code core}. */
    public StationCoreMenu(int id, Inventory inventory, StationCoreBlockEntity core) {
        this(id, inventory, core.getBlockPos(), core, com.voidreclaimer.link.FarMenus.opening(inventory.player));
    }

    private StationCoreMenu(int id, Inventory inventory, BlockPos pos, @javax.annotation.Nullable StationCoreBlockEntity core,
            @javax.annotation.Nullable com.voidreclaimer.link.FarMenus.Check far) {
        super(ModMenus.STATION_CORE.get(), id, inventory, pos, core, far, PAGED_DATA, CHEST_Y, INVENTORY_Y, HOTBAR_Y);
    }

    @Override
    protected boolean opensOn(@javax.annotation.Nullable BlockEntity found) {
        return found instanceof StationCoreBlockEntity;
    }
}
