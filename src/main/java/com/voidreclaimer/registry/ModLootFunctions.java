package com.voidreclaimer.registry;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.relic.RollSchematic;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The mod's loot functions. */
public final class ModLootFunctions {
    public static final DeferredRegister<LootItemFunctionType<?>> FUNCTIONS = DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, VoidReclaimer.MOD_ID);

    public static final Supplier<LootItemFunctionType<RollSchematic>> ROLL_SCHEMATIC = FUNCTIONS.register("roll_schematic", () -> new LootItemFunctionType<>(RollSchematic.CODEC));

    public static final Supplier<LootItemFunctionType<com.voidreclaimer.relic.RollArtifact>> ROLL_ARTIFACT = FUNCTIONS.register("roll_artifact", () -> new LootItemFunctionType<>(com.voidreclaimer.relic.RollArtifact.CODEC));

    public static final Supplier<LootItemFunctionType<com.voidreclaimer.blueprint.SetPackSchematic>> PACK_SCHEMATIC = FUNCTIONS.register("pack_schematic", () -> new LootItemFunctionType<>(com.voidreclaimer.blueprint.SetPackSchematic.CODEC));

    private ModLootFunctions() {}
}
