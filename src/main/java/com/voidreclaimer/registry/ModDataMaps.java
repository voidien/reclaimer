package com.voidreclaimer.registry;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.ship.ThrusterFuel;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/** The mod's data maps: per-entry values on vanilla registries, in {@code data/<ns>/data_maps/}. */
public final class ModDataMaps {
    /** What each fluid is worth in a Chemical Thruster. Server side only: the thruster runs on the server. */
    public static final DataMapType<Fluid, ThrusterFuel> THRUSTER_FUEL =
            DataMapType.builder(VoidReclaimer.id("thruster_fuel"), Registries.FLUID, ThrusterFuel.CODEC).build();

    /** What each fluid is worth in a Bio Engine. Server side only, like the thruster's. */
    public static final DataMapType<Fluid, ThrusterFuel> BIO_ENGINE_FUEL =
            DataMapType.builder(VoidReclaimer.id("bio_engine_fuel"), Registries.FLUID, ThrusterFuel.CODEC).build();

    private ModDataMaps() {}

    /** What an item breaks down into, for what no recipe makes: the blocks of a wreck, and scrap. Clients are sent it, for the Recycler's JEI page. */
    public static final DataMapType<net.minecraft.world.item.Item, com.voidreclaimer.replicator.DustCost> SALVAGE_VALUE =
            DataMapType.builder(VoidReclaimer.id("salvage_value"), Registries.ITEM, com.voidreclaimer.replicator.DustCost.CODEC)
                    .synced(com.voidreclaimer.replicator.DustCost.CODEC, false).build();

    /** The water an item melts to in a Steam Turbine, in mB: only listed items go into its ice slot. */
    public static final DataMapType<net.minecraft.world.item.Item, Integer> STEAM_WATER =
            DataMapType.builder(VoidReclaimer.id("steam_water"), Registries.ITEM, net.minecraft.util.ExtraCodecs.POSITIVE_INT).build();

    /**
     * The dust a block gives when it is ground: its kind and how much (n1201a-x-pack-ore-dust). Ours are all here, from each asteroid
     * block's own kind; a pack adds its ore and rock. The block tags decide whether a block is ground; one ground with no entry gives no
     * dust. Server side only: drilling is the server's.
     */
    public static final DataMapType<net.minecraft.world.level.block.Block, com.voidreclaimer.api.dust.RockDust> ROCK_DUST =
            DataMapType.builder(com.voidreclaimer.api.dust.RockDust.MAP_ID, Registries.BLOCK, com.voidreclaimer.api.dust.RockDust.CODEC).build();

    /**
     * The readout kind that reads a block (a {@code void_reclaimer:holo_readout} id; a bare id is ours), for the Control Panel's rows and
     * the Create Display Link source (control/BlockReadouts). Ours: every machine of {@code #void_reclaimer:display_machines}. An id no
     * kind has is kept and reads as no entry. Server side only: readouts are made on the server.
     */
    public static final DataMapType<net.minecraft.world.level.block.Block, net.minecraft.resources.ResourceLocation> READOUT =
            DataMapType.builder(com.voidreclaimer.api.holo.HoloReadout.BLOCK_MAP_ID, Registries.BLOCK, ModCodecs.ID).build();

    public static void register(RegisterDataMapTypesEvent event) {
        event.register(ROCK_DUST);
        event.register(READOUT);
        event.register(SALVAGE_VALUE);
        event.register(STEAM_WATER);
        event.register(THRUSTER_FUEL);
        event.register(BIO_ENGINE_FUEL);
    }
}
