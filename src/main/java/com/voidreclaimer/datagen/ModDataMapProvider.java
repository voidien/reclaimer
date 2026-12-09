package com.voidreclaimer.datagen;

import com.voidreclaimer.api.ship.ThrusterFuel;
import com.voidreclaimer.registry.ModDataMaps;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.registry.ModFluids;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.data.DataMapProvider;

/** The built-in data map entries. */
public final class ModDataMapProvider extends DataMapProvider {
    public ModDataMapProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    private static void tfmg(Builder<ThrusterFuel, Fluid> fuels, String id, ThrusterFuel fuel) {
        fuels.add(ResourceKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("tfmg", id)), fuel, false);
    }

    private static net.minecraft.core.Holder<net.minecraft.world.level.block.Block> readout(
            java.util.function.Supplier<? extends net.minecraft.world.level.block.Block> block) {
        return block.get().builtInRegistryHolder();
    }

    @Override
    protected void gather() {
        var fuels = builder(ModDataMaps.THRUSTER_FUEL)
                .add(BuiltInRegistries.FLUID.wrapAsHolder(ModFluids.NEBULITE_PROPELLANT.source().get()), new ThrusterFuel(1f, 2f), false);
        // The Factory Must Grow (a required mod): weaker and thirstier than our propellant, which stays the reward for its chain.
        tfmg(fuels, "kerosene", new ThrusterFuel(0.8f, 3f));
        tfmg(fuels, "lpg", new ThrusterFuel(0.7f, 3f));
        tfmg(fuels, "gasoline", new ThrusterFuel(0.6f, 3f));
        tfmg(fuels, "diesel", new ThrusterFuel(0.5f, 3f));
        builder(ModDataMaps.SALVAGE_VALUE)
                .add(ModItems.RELIC_HULL, DustCost.of(2f, 1f, 0f, 0f), false)
                .add(ModItems.RELIC_SEAT, DustCost.of(0f, 0f, 0f, 2f), false)
                .add(ModItems.RELIC_CASING, DustCost.of(0f, 1f, 0f, 2f), false)
                .add(ModItems.RELIC_ARRAY, DustCost.of(1f, 2f, 0f, 0f), false)
                .add(ModItems.RELIC_SMASHED_INSTRUMENTS, DustCost.of(3f, 0f, 0f, 1f), false)
                .add(ModItems.RELIC_POD_CRADLE, DustCost.of(3f, 0f, 0f, 1f), false)
                .add(ModItems.RELIC_CARGO_RACK, DustCost.of(3f, 0f, 0f, 1f), false)
                .add(ModItems.RELIC_CROSSED_CHART, DustCost.of(3f, 0f, 0f, 1f), false)
                .add(ModItems.WRECK_NAV_LIGHT, DustCost.of(1f, 1f, 0f, 0f), false)
                .add(ModItems.WRECK_EMERGENCY_LIGHT, DustCost.of(1f, 1f, 0f, 0f), false)
                .add(ModItems.WRECK_SPARKS, DustCost.of(1f, 1f, 0f, 0f), false)
                .add(ModItems.RELIC_LOCKER, DustCost.of(4f, 0f, 0f, 1f), false)
                .add(ModItems.RELIC_SCRAP, DustCost.of(3f, 0f, 0f, 1f), false);
        // What a Steam Turbine melts (the owner's answers of 2026-11-08): our shards and the ice and snow asteroids hold. Placeholder amounts;
        // Blue Ice is left out, as no tank of a sensible size takes 81 buckets at once. Packed Ice is the water of the four shards a Basin
        // packs it from, not nine Ice blocks: at 9,000 the Basin, and a fan freezing a bucket of water, made water from nothing (balance
        // pass 2026-11-21, Running page row n1121b-packed-ice-water; SteamWaterTest).
        builder(ModDataMaps.STEAM_WATER)
                .add(com.voidreclaimer.registry.ModMaterials.RAW_ICE_SHARDS, 250, false)
                .add(net.minecraft.world.item.Items.ICE.builtInRegistryHolder(), 1000, false)
                .add(net.minecraft.world.item.Items.PACKED_ICE.builtInRegistryHolder(), 1000, false)
                .add(net.minecraft.world.item.Items.SNOW_BLOCK.builtInRegistryHolder(), 500, false)
                .add(net.minecraft.world.item.Items.SNOWBALL.builtInRegistryHolder(), 125, false);
        // Every asteroid block grinds to its own kind at the usual yield, as it did when the kind was read from the block (n1201a-x-pack-ore-dust).
        var rocks = builder(ModDataMaps.ROCK_DUST);
        for (net.minecraft.world.level.block.Block block : BuiltInRegistries.BLOCK) {
            if (block instanceof com.voidreclaimer.asteroid.AsteroidBlock rock) {
                rocks.add(block.builtInRegistryHolder(), new com.voidreclaimer.api.dust.RockDust(rock.dustKind(), rock.dustYield()), false);
            }
        }
        // The readout kind of each machine a Display Link reads (#void_reclaimer:display_machines), the kinds its source tried in turn.
        // Clock, cloud, Dyson, player and wear read no one block and are never mapped.
        builder(ModDataMaps.READOUT)
                .add(readout(com.voidreclaimer.registry.ModBlocks.HELM), com.voidreclaimer.VoidReclaimer.id("helm"), false)
                .add(readout(com.voidreclaimer.registry.ModBlocks.CHEMICAL_THRUSTER), com.voidreclaimer.VoidReclaimer.id("thruster"), false)
                .add(readout(com.voidreclaimer.registry.ModBlocks.ION_THRUSTER), com.voidreclaimer.VoidReclaimer.id("thruster"), false)
                .add(readout(com.voidreclaimer.registry.ModBlocks.CLOUD_SIPHON), com.voidreclaimer.VoidReclaimer.id("siphon"), false)
                .add(readout(com.voidreclaimer.registry.ModBlocks.ELECTROLYZER), com.voidreclaimer.VoidReclaimer.id("electrolyzer"), false)
                .add(readout(com.voidreclaimer.registry.ModBlocks.SPINNER), com.voidreclaimer.VoidReclaimer.id("spinner"), false)
                .add(readout(com.voidreclaimer.registry.ModBlocks.LAUNCH_CONTROLLER), com.voidreclaimer.VoidReclaimer.id("launch_complex"), false)
                .add(readout(com.voidreclaimer.registry.ModBlocks.TERRAFORMING_SPIRE), com.voidreclaimer.VoidReclaimer.id("spire"), false)
                .add(readout(com.voidreclaimer.registry.ModBlocks.BACKUP_CORE), com.voidreclaimer.VoidReclaimer.id("backup_core"), false)
                // Blocks a far screen or a Control Panel row reads (#void_reclaimer:far_screens), each with its own kind.
                .add(readout(com.voidreclaimer.registry.ModBlocks.GRAVITY_GENERATOR), com.voidreclaimer.VoidReclaimer.id("gravity_generator"), false)
                .add(readout(com.voidreclaimer.registry.ModBlocks.ARTIFICIAL_MASS), com.voidreclaimer.VoidReclaimer.id("artificial_mass"), false)
                .add(readout(com.voidreclaimer.registry.ModBlocks.STATION_ANCHOR), com.voidreclaimer.VoidReclaimer.id("station_anchor"), false)
                .add(readout(com.voidreclaimer.registry.ModBlocks.STATION_CORE), com.voidreclaimer.VoidReclaimer.id("station_core"), false)
                .add(readout(com.voidreclaimer.registry.ModBlocks.FABRICATOR), com.voidreclaimer.VoidReclaimer.id("fabricator"), false)
                .add(readout(com.voidreclaimer.registry.ModBlocks.PROBE_LAUNCHER), com.voidreclaimer.VoidReclaimer.id("probe_launcher"), false)
                .add(readout(com.voidreclaimer.registry.ModBlocks.DATA_MONOLITH), com.voidreclaimer.VoidReclaimer.id("data_monolith"), false);
        builder(ModDataMaps.BIO_ENGINE_FUEL)
                .add(BuiltInRegistries.FLUID.wrapAsHolder(ModFluids.PURIFIED_WATER.source().get()), new ThrusterFuel(0.6f, 3f), false)
                .add(BuiltInRegistries.FLUID.wrapAsHolder(ModFluids.BIO_NUTRIENT_SLURRY.source().get()), new ThrusterFuel(1f, 2f), false);
    }
}
