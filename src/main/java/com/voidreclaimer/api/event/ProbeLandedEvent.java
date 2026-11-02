package com.voidreclaimer.api.event;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;

/** A probe has opened and put its payload out, as a shell, a block or an item. */
public class ProbeLandedEvent extends Event {
    private final ServerLevel level;
    private final BlockPos pos;
    private final ItemStack payload;
    private final UUID owner;

    public ProbeLandedEvent(ServerLevel level, BlockPos pos, ItemStack payload, @Nullable UUID owner) {
        this.level = level;
        this.pos = pos;
        this.payload = payload;
        this.owner = owner;
    }

    public ServerLevel level() {
        return level;
    }

    public BlockPos pos() {
        return pos;
    }

    /** What it carried. A copy: the payload is already out. */
    public ItemStack payload() {
        return payload;
    }

    @Nullable
    public UUID owner() {
        return owner;
    }
}
