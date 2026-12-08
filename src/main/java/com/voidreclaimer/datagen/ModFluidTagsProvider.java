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
        tag(ModTags.SPIRE_OXYGEN).addTag(ModTags.C_OXYGEN);
        tag(ModTags.COOLANT).add(ModFluids.COOLANT_FLUID.source().get()).addOptional(ResourceLocation.fromNamespaceAndPath("tfmg", "cooling_fluid"));
        tag(ModTags.GREENHOUSE_WATER).add(net.minecraft.world.level.material.Fluids.WATER, ModFluids.PURIFIED_WATER.source().get());
    }
}
