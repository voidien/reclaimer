package com.voidreclaimer.datagen;

import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.relic.BuiltinRelics;
import java.util.function.BiConsumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;

/** What a wreck's lockers hold, by its size. */
public record ModRelicLootProvider(HolderLookup.Provider registries) implements LootTableSubProvider {
    @Override
    public void generate(BiConsumer<ResourceKey<LootTable>, LootTable.Builder> output) {
        output.accept(BuiltinRelics.SMALL_LOOT, stores(2f, 3f, 2f, 5f));
        output.accept(BuiltinRelics.MEDIUM_LOOT, stores(3f, 5f, 3f, 8f));
        output.accept(BuiltinRelics.LARGE_LOOT, stores(4f, 6f, 4f, 12f));
        output.accept(BuiltinRelics.HUGE_LOOT, stores(6f, 9f, 6f, 16f));
    }

    private static LootTable.Builder stores(float fewest, float most, float leastEach, float mostEach) {
        return LootTable.lootTable().withPool(LootPool.lootPool().setRolls(UniformGenerator.between(fewest, most))
                .add(goods(ModItems.RELIC_SCRAP.get(), 6, leastEach, mostEach))
                .add(goods(Items.IRON_INGOT, 3, 1f, 4f))
                .add(goods(Items.COPPER_INGOT, 3, 1f, 5f)));
    }

    private static LootPoolEntryContainer.Builder<?> goods(Item item, int weight, float least, float most) {
        return LootItem.lootTableItem(item).setWeight(weight).apply(SetItemCountFunction.setCount(UniformGenerator.between(least, most)));
    }
}
