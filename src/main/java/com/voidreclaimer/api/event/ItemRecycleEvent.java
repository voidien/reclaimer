package com.voidreclaimer.api.event;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A Recycler is about to work on an item it would take; on the game bus and the server side, before any power is spent on it. Change the
 * dust it gives ({@link #setDust}), or cancel to refuse the item: it stays in the Recycler, whose goggles say something refused it.
 *
 * <p>It is a question, not news: it is asked as each item comes up, again when the Recycler is loaded or the recipes are, and every few
 * seconds while the answer is no, so a listener should do nothing but answer. The item is used up only once the Recycler has worked its
 * time and has room for all of its dust. An item the Recycler refuses by its own rules is not asked about.
 */
public class ItemRecycleEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final BlockPos pos;
    private final ItemStack stack;
    private Map<ResourceLocation, Float> dust = Map.of();

    public ItemRecycleEvent(ServerLevel level, BlockPos pos, ItemStack stack, Map<ResourceLocation, Float> dust) {
        this.level = level;
        this.pos = pos.immutable();
        this.stack = stack.copyWithCount(1);
        setDust(dust);
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** Where the Recycler stands, in its own coordinates: in a ship's plot when it is aboard one. */
    public BlockPos getPos() {
        return pos;
    }

    /** The one item it would use up, a copy: changing it changes nothing. */
    public ItemStack getStack() {
        return stack;
    }

    /** The dust it gives for the item, per kind id: none for an issued part, which is used up for nothing. Unmodifiable. */
    public Map<ResourceLocation, Float> getDust() {
        return dust;
    }

    /**
     * Sets the dust it gives; amounts that are not positive finite numbers are dropped, and null is none. With none left the item is
     * refused, as if cancelled, unless it is one that gave none to begin with.
     */
    public void setDust(Map<ResourceLocation, Float> dust) {
        Map<ResourceLocation, Float> kept = new HashMap<>();
        if (dust != null) {
            dust.forEach((kind, amount) -> {
                if (kind != null && amount != null && Float.isFinite(amount) && amount > 0f) {
                    kept.put(kind, amount);
                }
            });
        }
        this.dust = Map.copyOf(kept);
    }
}
