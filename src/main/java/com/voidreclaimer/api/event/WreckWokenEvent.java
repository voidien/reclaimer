package com.voidreclaimer.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * Fired on the game bus (server side) when a wreck has been woken, once for each wreck: it is saved as awake, and the doors of its locked
 * room are open in the chunks that are loaded. Told only.
 */
public class WreckWokenEvent extends Event {
    private final ServerLevel level;
    private final BlockPos pos;
    private final ResourceLocation design;

    public WreckWokenEvent(ServerLevel level, BlockPos pos, ResourceLocation design) {
        this.level = level;
        this.pos = pos;
        this.design = design;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The wreck's middle; its chunk may not be loaded. */
    public BlockPos getPos() {
        return pos;
    }

    /** Which design it is, by its id in the {@code void_reclaimer:relic} registry. */
    public ResourceLocation getDesign() {
        return design;
    }
}
