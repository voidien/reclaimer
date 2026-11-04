package com.voidreclaimer.registry;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.replicator.ReplicatorRecipe;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRecipeTypes {
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, VoidReclaimer.MOD_ID);

    public static final Supplier<RecipeType<ReplicatorRecipe>> REPLICATOR = RECIPE_TYPES.register("replicator",
            () -> RecipeType.simple(VoidReclaimer.id("replicator")));

    public static final Supplier<RecipeType<com.voidreclaimer.machine.FreezingRecipe>> FREEZING = RECIPE_TYPES.register("freezing",
            () -> RecipeType.simple(VoidReclaimer.id("freezing")));

    /** The Fabricator's own recipes: items, dust and energy in, each with its own time. */
    public static final Supplier<RecipeType<com.voidreclaimer.fabricator.FabricatingRecipe>> FABRICATING = RECIPE_TYPES.register("fabricating",
            () -> RecipeType.simple(VoidReclaimer.id("fabricating")));

    private ModRecipeTypes() {}
}
