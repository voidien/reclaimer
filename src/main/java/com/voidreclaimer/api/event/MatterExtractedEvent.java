package com.voidreclaimer.api.event;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A working Matter Extractor has earned its share of a pass (each second): the items its black hole kind's loot table rolled and the
 * dust its yield gives, about to go into its output and its dust store; on the game bus and the server side, once per working extractor
 * per pass. Change the items ({@link #getItems}, a list a listener may add to, remove from or replace in) or the dust ({@link #setDust}),
 * or cancel to earn nothing this pass. The power it drew for the pass is spent either way, and the part of a roll it carries to the next
 * pass is kept either way. Items that find no room in its output wait in it, and dust over its store's cap of a kind is lost, as with what
 * it earns itself.
 */
public class MatterExtractedEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final BlockPos pos;
    private final ResourceLocation kind;
    private final long hole;
    private final double share;
    private final List<ItemStack> items;
    private Map<ResourceLocation, Float> dust;

    public MatterExtractedEvent(ServerLevel level, BlockPos pos, ResourceLocation kind, long hole, double share, List<ItemStack> items,
                                Map<ResourceLocation, Float> dust) {
        this.level = level;
        this.pos = pos.immutable();
        this.kind = kind;
        this.hole = hole;
        this.share = share;
        this.items = new ArrayList<>();
        for (ItemStack stack : items) {
            this.items.add(stack.copy());
        }
        setDust(dust);
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** Where the extractor stands, in its own coordinates: in a ship's plot when it is aboard one. */
    public BlockPos getPos() {
        return pos;
    }

    /** The id of the black hole kind it works ({@code void_reclaimer:black_hole_kind}), whose loot table and yield it earned from. */
    public ResourceLocation getKind() {
        return kind;
    }

    /** The key of the black hole it works ({@link com.voidreclaimer.api.blackhole.VesselStanding#hole}): extractors with the same key share it. */
    public long getHole() {
        return hole;
    }

    /** The share of its kind's yield it earned this pass, from 0 to 1: its depth, standing and power, split among those sharing its hole. */
    public double getShare() {
        return share;
    }

    /** The items it will take in, copies of what the loot table rolled; mutable: empty stacks are skipped. */
    public List<ItemStack> getItems() {
        return items;
    }

    /** The dust it will take in, per kind id; kinds no mod here knows included. Unmodifiable. */
    public Map<ResourceLocation, Float> getDust() {
        return dust;
    }

    /** Sets the dust it will take in; amounts that are not positive finite numbers are dropped, and null takes in none. */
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
