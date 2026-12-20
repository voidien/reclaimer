package com.voidreclaimer.api.event;

import com.voidreclaimer.api.discovery.Discovery;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A discovery is about to start in a level, on the game bus and the server side, by its clock or by command. Cancel it and this run never
 * happens (its clock waits a new gap); {@link #setSpot} moves where it happens.
 */
public class DiscoveryStartEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final ResourceLocation id;
    private final Discovery entry;
    private Vec3 spot;

    public DiscoveryStartEvent(ServerLevel level, ResourceLocation id, Discovery entry, Vec3 spot) {
        this.level = level;
        this.id = id;
        this.entry = entry;
        this.spot = spot;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The entry's id in {@code void_reclaimer:discovery}. */
    public ResourceLocation getId() {
        return id;
    }

    public Discovery getEntry() {
        return entry;
    }

    /** Where it will happen. */
    public Vec3 getSpot() {
        return spot;
    }

    public void setSpot(Vec3 spot) {
        this.spot = spot;
    }
}
