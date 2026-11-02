package com.voidreclaimer.datagen;

import com.voidreclaimer.monolith.Tributes;
import com.voidreclaimer.registry.ModMaterials;
import java.util.function.BiConsumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;

/** What villages give: food and farm goods, and for one that trusts you, Void Alloy now and then. */
public record ModTributeLootProvider(HolderLookup.Provider registries) implements LootTableSubProvider {
    private static final float ALLOY_CHANCE = 0.25f;
    private static final float SHARD_CHANCE = 0.25f;

    @Override
    public void generate(BiConsumer<ResourceKey<LootTable>, LootTable.Builder> output) {
        output.accept(Tributes.VILLAGE, LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f))
                .add(goods(Items.WHEAT, 4, 3f, 6f))
                .add(goods(Items.CARROT, 4, 3f, 6f))
                .add(goods(Items.POTATO, 4, 3f, 6f))
                .add(goods(Items.BEETROOT, 3, 2f, 5f))
                .add(goods(Items.BREAD, 3, 1f, 3f))
                .add(goods(Items.APPLE, 2, 1f, 3f))
                .add(goods(Items.WHITE_WOOL, 1, 1f, 2f))));
        output.accept(Tributes.TRUSTED, LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f))
                .when(LootItemRandomChanceCondition.randomChance(ALLOY_CHANCE))
                .add(LootItem.lootTableItem(ModMaterials.VOID_ALLOY.get())))
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f)).when(LootItemRandomChanceCondition.randomChance(SHARD_CHANCE))
                        .add(LootItem.lootTableItem(com.voidreclaimer.registry.ModItems.DATA_SHARD.get())
                                .apply(net.minecraft.world.level.storage.loot.functions.SetComponentsFunction.setComponent(com.voidreclaimer.registry.ModDataComponents.RELIC_KIND.get(), com.voidreclaimer.relic.Relics.VILLAGE)))));
    }

    private static LootItem.Builder<?> goods(Item item, int weight, float least, float most) {
        return LootItem.lootTableItem(item).setWeight(weight).apply(SetItemCountFunction.setCount(UniformGenerator.between(least, most)));
    }
}
