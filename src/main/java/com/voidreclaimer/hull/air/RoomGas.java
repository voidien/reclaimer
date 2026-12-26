package com.voidreclaimer.hull.air;

import com.voidreclaimer.registry.ModFluids;
import com.voidreclaimer.registry.ModTags;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/** The two gases a room's air is made of (the owner's answer of 2026-12-25). A room keeps millibuckets of each and no fluid: any fluid of the gas's shared tag goes in, one of them comes out. */
public enum RoomGas {
    OXYGEN("oxygen", ModTags.C_OXYGEN),
    CARBON_DIOXIDE("carbon_dioxide", ModTags.C_CARBON_DIOXIDE);

    private final String id;
    private final TagKey<Fluid> tag;

    RoomGas(String id, TagKey<Fluid> tag) {
        this.id = id;
        this.tag = tag;
    }

    /** Its name in a save, a block state and a program. */
    public String id() {
        return id;
    }

    public Component title() {
        return Component.translatable("gas.void_reclaimer." + id);
    }

    public boolean is(FluidStack stack) {
        return stack.is(tag);
    }

    /** What comes out of a room as this gas: our own oxygen, and the first fluid its tag holds of the other, as we have none. Empty where no mod has one. */
    public Fluid fluid() {
        if (this == OXYGEN) {
            return ModFluids.OXYGEN_GAS.source().get();
        }
        return BuiltInRegistries.FLUID.getTag(tag).flatMap(all -> all.stream().map(Holder::value).filter(fluid -> fluid.isSource(fluid.defaultFluidState())).findFirst()).orElse(Fluids.EMPTY);
    }

    /** {@code amount} of it as a fluid, empty for none. */
    public FluidStack stack(int amount) {
        Fluid fluid = fluid();
        return amount <= 0 || fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, amount);
    }
}
