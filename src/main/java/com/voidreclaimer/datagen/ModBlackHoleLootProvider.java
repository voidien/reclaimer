package com.voidreclaimer.datagen;

import com.voidreclaimer.api.blackhole.ExtractorYield;
import com.voidreclaimer.blackhole.BuiltinBlackHoles;
import com.voidreclaimer.registry.ModMaterials;
import java.util.function.BiConsumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;

/**
 * What a Matter Extractor's roll draws from each built-in black hole kind (black holes Phase 6): ores and ingots, rare finds and Void
 * Alloy, and Exotic Matter, which nothing else gives (`docs/design/plans.md`, "The Matter Extractor"), more of the rare ones the bigger the kind. One item a roll; the kind's file says how many rolls a minute.
 * The weights are the owner's answer on row {@code n1130a-bh6-loot} (2026-11-30): the recommended tables with more of our own materials
 * and fewer vanilla ores, every raw ore, ingot and redstone weight halved (rounded down) and Void Alloy's and Exotic Matter's doubled,
 * diamonds, emeralds and netherite scrap as they were. A datapack's table of the same name replaces one.
 */
public record ModBlackHoleLootProvider(HolderLookup.Provider registries) implements LootTableSubProvider {
    @Override
    public void generate(BiConsumer<ResourceKey<LootTable>, LootTable.Builder> output) {
        output.accept(ExtractorYield.defaultLootTable(BuiltinBlackHoles.SMALL.location()), oneOf(
                find(Items.RAW_IRON, 12, 1f, 3f),
                find(Items.RAW_COPPER, 12, 1f, 3f),
                find(Items.IRON_INGOT, 5, 1f, 2f),
                find(Items.RAW_GOLD, 6, 1f, 2f),
                find(Items.REDSTONE, 6, 2f, 4f),
                find(Items.DIAMOND, 3, 1f, 1f),
                find(ModMaterials.VOID_ALLOY.get(), 4, 1f, 1f),
                find(ModMaterials.EXOTIC_MATTER.get(), 4, 1f, 1f)));
        output.accept(ExtractorYield.defaultLootTable(BuiltinBlackHoles.MEDIUM.location()), oneOf(
                find(Items.RAW_IRON, 10, 2f, 4f),
                find(Items.RAW_COPPER, 7, 2f, 4f),
                find(Items.IRON_INGOT, 5, 1f, 3f),
                find(Items.RAW_GOLD, 7, 1f, 3f),
                find(Items.GOLD_INGOT, 5, 1f, 2f),
                find(Items.REDSTONE, 5, 3f, 6f),
                find(Items.DIAMOND, 6, 1f, 2f),
                find(Items.EMERALD, 4, 1f, 2f),
                find(ModMaterials.VOID_ALLOY.get(), 10, 1f, 1f),
                find(ModMaterials.EXOTIC_MATTER.get(), 10, 1f, 1f)));
        output.accept(ExtractorYield.defaultLootTable(BuiltinBlackHoles.LARGE.location()), oneOf(
                find(Items.RAW_IRON, 6, 3f, 6f),
                find(Items.RAW_GOLD, 7, 2f, 4f),
                find(Items.GOLD_INGOT, 5, 2f, 3f),
                find(Items.DIAMOND, 12, 1f, 2f),
                find(Items.EMERALD, 8, 1f, 3f),
                find(Items.NETHERITE_SCRAP, 4, 1f, 1f),
                find(ModMaterials.VOID_ALLOY.get(), 16, 1f, 2f),
                find(ModMaterials.EXOTIC_MATTER.get(), 20, 1f, 2f)));
    }

    private static LootTable.Builder oneOf(LootItem.Builder<?>... finds) {
        LootPool.Builder pool = LootPool.lootPool().setRolls(ConstantValue.exactly(1f));
        for (LootItem.Builder<?> find : finds) {
            pool.add(find);
        }
        return LootTable.lootTable().withPool(pool);
    }

    private static LootItem.Builder<?> find(ItemLike item, int weight, float least, float most) {
        LootItem.Builder<?> entry = LootItem.lootTableItem(item).setWeight(weight);
        return least == most && least == 1f ? entry
                : entry.apply(SetItemCountFunction.setCount(least == most ? ConstantValue.exactly(least) : UniformGenerator.between(least, most)));
    }
}
