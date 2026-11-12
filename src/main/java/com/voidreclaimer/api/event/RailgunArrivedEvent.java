package com.voidreclaimer.api.event;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;

/** A crate has arrived: caught, or down beside its Catcher as a Cargo Crate. */
public class RailgunArrivedEvent extends Event {
    private final ServerLevel level;
    private final Vec3 place;
    private final BlockPos catcher;
    private final boolean caught;
    private final UUID owner;

    public RailgunArrivedEvent(ServerLevel level, Vec3 place, BlockPos catcher, boolean caught, @Nullable UUID owner) {
        this.level = level;
        this.place = place;
        this.catcher = catcher.immutable();
        this.caught = caught;
        this.owner = owner;
    }

    public ServerLevel level() {
        return level;
    }

    public Vec3 place() {
        return place;
    }

    /**
     * The block the crate was sent to: its Catcher's place, in a ship's own blocks when the Catcher is on one, whether or not a Catcher
     * still stands there. {@link #place()} is where in the world the crate ended.
     */
    public BlockPos catcher() {
        return catcher;
    }

    public boolean caught() {
        return caught;
    }

    /** Whoever linked the railgun, if anyone. */
    @Nullable
    public UUID owner() {
        return owner;
    }
}
