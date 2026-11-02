package com.voidreclaimer.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/** Fired on the game bus (server side) when villagers finish a house around a Data Monolith, a repair included. */
public class VillageHouseBuiltEvent extends Event {
    private final ServerLevel level;
    private final BlockPos monolith;
    private final BlockPos house;
    private final ResourceLocation design;

    public VillageHouseBuiltEvent(ServerLevel level, BlockPos monolith, BlockPos house, ResourceLocation design) {
        this.level = level;
        this.monolith = monolith;
        this.house = house;
        this.design = design;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** Where the Monolith that called them stands. */
    public BlockPos getMonolith() {
        return monolith;
    }

    /** The house's corner. */
    public BlockPos getHouse() {
        return house;
    }

    public ResourceLocation getDesign() {
        return design;
    }
}
