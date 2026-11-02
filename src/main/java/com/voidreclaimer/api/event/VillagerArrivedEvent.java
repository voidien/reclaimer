package com.voidreclaimer.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.bus.api.Event;

/** Fired on the game bus (server side) when a survivor comes to a village around a Data Monolith, for an addon to dress or give a trade. */
public class VillagerArrivedEvent extends Event {
    private final ServerLevel level;
    private final BlockPos monolith;
    private final Villager villager;

    public VillagerArrivedEvent(ServerLevel level, BlockPos monolith, Villager villager) {
        this.level = level;
        this.monolith = monolith;
        this.villager = villager;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** Where the Monolith that called them stands. */
    public BlockPos getMonolith() {
        return monolith;
    }

    public Villager getVillager() {
        return villager;
    }
}
