package com.voidreclaimer.api.event;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A block holding dust has been broken (a Dust Tank, or a Matter Extractor's dust store), and its dust is about to spill as a small saved
 * puff where it stood, for a body to gather as it would a cloud's; on the game bus and the server side. Change the dust that spills
 * ({@link #setDust}), or cancel to spill none: the block is emptied either way, so dust a listener keeps out of the puff is lost unless it
 * puts it somewhere itself. Tell the two apart by the block at {@link #getPos} (it is still there as the event is posted).
 */
public class DustSpillEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final BlockPos pos;
    private final Vec3 at;
    private Map<ResourceLocation, Float> dust;

    public DustSpillEvent(ServerLevel level, BlockPos pos, Vec3 at, Map<ResourceLocation, Float> dust) {
        this.level = level;
        this.pos = pos.immutable();
        this.at = at;
        this.dust = Map.copyOf(dust);
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** Where the block stood, in its own coordinates: in a ship's plot when it was aboard one. */
    public BlockPos getPos() {
        return pos;
    }

    /**
     * Where the dust spills in the world: the block's middle, carried out of the plot when it was aboard a ship. A new puff's middle is
     * here; dust spilled inside a puff already there joins it, and that puff keeps its own middle, up to {@code dust.spillRadius} away.
     */
    public Vec3 getAt() {
        return at;
    }

    /** The dust that will spill, per kind id; kinds no mod here knows included. Unmodifiable. */
    public Map<ResourceLocation, Float> getDust() {
        return dust;
    }

    /** Sets the dust that will spill; amounts that are not positive finite numbers are dropped, and null spills none. */
    public void setDust(Map<ResourceLocation, Float> dust) {
        Map<ResourceLocation, Float> kept = new HashMap<>();
        if (dust == null) {
            this.dust = Map.of();
            return;
        }
        dust.forEach((kind, amount) -> {
            if (kind != null && amount != null && Float.isFinite(amount) && amount > 0f) {
                kept.put(kind, amount);
            }
        });
        this.dust = Map.copyOf(kept);
    }
}
