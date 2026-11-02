package com.voidreclaimer.api.event;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/** Fired on the game bus (server side) when a village has a tribute ready. Change {@link #getItems} to change it, or cancel for none today. */
public class VillageTributeEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final BlockPos monolith;
    private final int trust;
    private final List<ItemStack> items;

    public VillageTributeEvent(ServerLevel level, BlockPos monolith, int trust, List<ItemStack> items) {
        this.level = level;
        this.monolith = monolith;
        this.trust = trust;
        this.items = items;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** Where the Monolith that holds it stands. */
    public BlockPos getMonolith() {
        return monolith;
    }

    public int getTrust() {
        return trust;
    }

    /** What goes in the Monolith's slots: a list this event's listeners may change. */
    public List<ItemStack> getItems() {
        return items;
    }
}
