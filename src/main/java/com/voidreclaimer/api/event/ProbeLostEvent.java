package com.voidreclaimer.api.event;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;

/**
 * A probe has been lost to a black hole: its straight line from the launcher to its target crossed the edge, so the shot was paid for and
 * no flight started (black holes Phase 3). Told only, after {@link ProbeFiredEvent}; the payload is gone.
 */
public class ProbeLostEvent extends Event {
    private final ServerLevel level;
    private final BlockPos launcher;
    private final ItemStack payload;
    private final BlockPos target;
    private final Vec3 lostAt;
    private final Vec3 blackHole;
    private final UUID by;

    public ProbeLostEvent(ServerLevel level, BlockPos launcher, ItemStack payload, BlockPos target, Vec3 lostAt, Vec3 blackHole, @Nullable UUID by) {
        this.level = level;
        this.launcher = launcher;
        this.payload = payload;
        this.target = target;
        this.lostAt = lostAt;
        this.blackHole = blackHole;
        this.by = by;
    }

    public ServerLevel level() {
        return level;
    }

    /** The launcher's block. */
    public BlockPos launcher() {
        return launcher;
    }

    /** What it carried. A copy: the payload is gone. */
    public ItemStack payload() {
        return payload;
    }

    /** Where it was aimed. */
    public BlockPos target() {
        return target;
    }

    /** Where its line met the black hole's edge. */
    public Vec3 lostAt() {
        return lostAt;
    }

    /** The middle of the black hole that took it. */
    public Vec3 blackHole() {
        return blackHole;
    }

    /** Who fired it, or whoever placed the launcher for a computer's shot; null when nobody. */
    @Nullable
    public UUID by() {
        return by;
    }
}
