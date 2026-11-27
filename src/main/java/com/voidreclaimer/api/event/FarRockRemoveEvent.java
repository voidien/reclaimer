package com.voidreclaimer.api.event;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A vessel of nothing but asteroid rock has drifted more than {@code asteroids.farRockGone} blocks past the top or bottom of its level and
 * is about to be removed, on the game bus and the server side. Cancel it and the vessel stays; it is asked again about every five seconds
 * while it is loaded that far out.
 */
public final class FarRockRemoveEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final UUID ship;
    private final Vec3 position;
    private final int blocks;

    public FarRockRemoveEvent(ServerLevel level, UUID ship, Vec3 position, int blocks) {
        this.level = level;
        this.ship = ship;
        this.position = position;
        this.blocks = blocks;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The vessel's id, as Sable keeps it. */
    public UUID getShip() {
        return ship;
    }

    /** The vessel's middle in the world. */
    public Vec3 getPosition() {
        return position;
    }

    /** How many blocks of rock it has. */
    public int getBlocks() {
        return blocks;
    }
}
