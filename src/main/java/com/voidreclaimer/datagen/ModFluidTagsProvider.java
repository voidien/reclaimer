package com.voidreclaimer.datagen;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModFluids;
import com.voidreclaimer.registry.ModTags;
import java.util.concurrent.CompletableFuture;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.FluidTagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public final class ModFluidTagsProvider extends FluidTagsProvider {
    public ModFluidTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries, @Nullable ExistingFileHelper helper) {
        super(output, registries, VoidReclaimer.MOD_ID, helper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(ModTags.SPIRE_WATER).add(ModFluids.PURIFIED_WATER.source().get());
        tag(ModTags.SPIRE_SLURRY).add(ModFluids.BIO_NUTRIENT_SLURRY.source().get());
        // Common gas tags (the Oxygen Calls page, 2026-11-19): ours, and TFMG's hydrogen when it is there.
        tag(ModTags.C_OXYGEN).add(ModFluids.OXYGEN_GAS.source().get());
        tag(ModTags.C_HYDROGEN).add(ModFluids.HYDROGEN_GAS.source().get()).addOptional(ResourceLocation.fromNamespaceAndPath("tfmg", "hydrogen"));
        tag(ModTags.C_CARBON_DIOXIDE).addOptional(ResourceLocation.fromNamespaceAndPath("tfmg", "carbon_dioxide"));
        // Each other fluid of ours under its own shared name (the owner's standing rule of 2026-12-07); our Liquid Silicon shares
        // c:liquid_silicon with TFMG's, so either works in both mods' recipes (row n1207b, round 2).
        for (ModFluids.Entry fluid : ModFluids.ALL) {
            if (fluid == ModFluids.OXYGEN_GAS || fluid == ModFluids.HYDROGEN_GAS) {
                continue;
            }
            var shared = tag(net.minecraft.tags.FluidTags.create(ResourceLocation.fromNamespaceAndPath("c", sharedName(fluid)))).add(fluid.source().get());
            if (fluid == ModFluids.LIQUID_SILICON) {
                shared.addOptional(ResourceLocation.fromNamespaceAndPath("tfmg", "liquid_silicon"));
            }
        }
        // Nebulite Propellant burns where a mod burns any fuel (propellant-c-fuel; the owner's answer n1207b-propellant-fuel): TFMG reads
        // c:fuel only in its Gas Lamp and Flarestack; its engines take their fuels from their own data, not from this tag.
        tag(net.minecraft.tags.FluidTags.create(ResourceLocation.fromNamespaceAndPath("c", "fuel"))).add(ModFluids.NEBULITE_PROPELLANT.source().get());
        tag(ModTags.SPIRE_OXYGEN).addTag(ModTags.C_OXYGEN);
        tag(ModTags.COOLANT).add(ModFluids.COOLANT_FLUID.source().get()).addOptional(ResourceLocation.fromNamespaceAndPath("tfmg", "cooling_fluid"));
        tag(ModTags.GREENHOUSE_WATER).add(net.minecraft.world.level.material.Fluids.WATER, ModFluids.PURIFIED_WATER.source().get());
    }

    /** A fluid's name in the shared {@code c:} tags and its bucket's: its id less a trailing "_gas" or "_fluid" (oxygen_gas is c:oxygen,
     * coolant_fluid c:coolant), as the two gas tags were named on 2026-11-19. */
    static String sharedName(ModFluids.Entry fluid) {
        String id = fluid.id();
        for (String suffix : new String[] {"_gas", "_fluid"}) {
            if (id.endsWith(suffix)) {
                return id.substring(0, id.length() - suffix.length());
            }
        }
        return id;
    }
}
