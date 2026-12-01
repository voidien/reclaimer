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
                rocks.add(block.builtInRegistryHolder(), com.voidreclaimer.api.dust.RockDust.of(rock.dustKind()), false);
            }
        }
        builder(ModDataMaps.BIO_ENGINE_FUEL)
                .add(BuiltInRegistries.FLUID.wrapAsHolder(ModFluids.PURIFIED_WATER.source().get()), new ThrusterFuel(0.6f, 3f), false)
                .add(BuiltInRegistries.FLUID.wrapAsHolder(ModFluids.BIO_NUTRIENT_SLURRY.source().get()), new ThrusterFuel(1f, 2f), false);
    }
}
