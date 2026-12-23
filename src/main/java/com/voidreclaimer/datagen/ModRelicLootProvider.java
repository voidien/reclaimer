package com.voidreclaimer.datagen;

import com.voidreclaimer.component.ComponentKinds;
import com.voidreclaimer.component.ComponentLoot;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.relic.ArtifactRolls;
import com.voidreclaimer.relic.BuiltinRelics;
import com.voidreclaimer.relic.Relics;
import com.voidreclaimer.relic.RollArtifact;
import com.voidreclaimer.relic.RollSchematic;
import java.util.function.BiConsumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.functions.SetComponentsFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;

/** What a wreck's lockers hold, by its size, and an ice cave's frozen-in cache. */
public record ModRelicLootProvider(HolderLookup.Provider registries) implements LootTableSubProvider {
    private static final float SHARD_ALLOY_CHANCE = 0.25f;
    /** One small wreck in four holds an artifact, one medium in two, and every large or huge one, as the owner chose. */
    private static final float ARTIFACT_IN_SMALL = 0.25f;
    private static final float ARTIFACT_IN_MEDIUM = 0.5f;
    /** One medium wreck in three holds a schematic, and every large or huge one, as the owner chose. */
    private static final float SCHEMATIC_IN_MEDIUM = 1f / 3f;
    /** The length a schematic reads a wreck's size as. */
    private static final int MEDIUM = 40;
    /** The chance a crawlspace's cache holds a schematic (the owner's "Richer", row n1208j-cache-loot, 2026-12-09). */
    private static final float SCHEMATIC_IN_CACHE = 0.4f;
    /** The chance an ice cave's cache also holds Void Alloy or a schematic (row n1209c-cache-loot; one in two, the owner's answer on n1209m-cave-cache-rare-chance). */
    private static final float RARE_IN_ICE_CACHE = 0.5f;
    private static final int LARGE = 70;
    private static final int HUGE = 130;

    @Override
    public void generate(BiConsumer<ResourceKey<LootTable>, LootTable.Builder> output) {
        output.accept(BuiltinRelics.SMALL_LOOT, stores(ComponentLoot.SMALL, 2f, 3f, 2f, 5f));
        output.accept(BuiltinRelics.MEDIUM_LOOT, stores(ComponentLoot.MEDIUM, 3f, 5f, 3f, 8f));
        output.accept(BuiltinRelics.LARGE_LOOT, stores(ComponentLoot.LARGE, 4f, 6f, 4f, 12f));
        output.accept(BuiltinRelics.HUGE_LOOT, stores(ComponentLoot.HUGE, 6f, 9f, 6f, 16f));
        // An ice cave's frozen-in cache (ice-cave-cache): one locker's stores, as a medium wreck's, and now and then Void Alloy or a
        // schematic (cave-cache-loot, row n1209c-cache-loot).
        output.accept(com.voidreclaimer.asteroid.IceCaches.LOOT, stores(ComponentLoot.MEDIUM, 3f, 5f, 3f, 8f)
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f)).when(LootItemRandomChanceCondition.randomChance(RARE_IN_ICE_CACHE))
                        .add(LootItem.lootTableItem(com.voidreclaimer.registry.ModMaterials.VOID_ALLOY.get())
                                .apply(SetItemCountFunction.setCount(UniformGenerator.between(1f, 2f))))
                        .add(LootItem.lootTableItem(ModItems.SCHEMATIC.get()).apply(RollSchematic.of(Relics.SHIP, MEDIUM)))));
        output.accept(BuiltinRelics.SHIP_SHARDS, shards(Relics.SHIP));
        output.accept(BuiltinRelics.CACHE_LOOT, cache());
        // A locked room's cache is a crawlspace cache's worth, no more: one roll of that very table, so the two stay the same.
        output.accept(BuiltinRelics.LOCKED_ROOM_LOOT, LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f))
                .add(net.minecraft.world.level.storage.loot.entries.NestedLootTable.lootTableReference(BuiltinRelics.CACHE_LOOT))));
        output.accept(BuiltinRelics.MIND_SHARDS, shards(Relics.MIND));
        output.accept(BuiltinRelics.SHIP_MEDIUM_PRIZE, prize(1f, 3f, Relics.SHIP, MEDIUM, SCHEMATIC_IN_MEDIUM, ArtifactRolls.MEDIUM, ARTIFACT_IN_MEDIUM));
        output.accept(BuiltinRelics.MIND_MEDIUM_PRIZE, prize(1f, 3f, Relics.MIND, MEDIUM, SCHEMATIC_IN_MEDIUM, ArtifactRolls.MEDIUM, ARTIFACT_IN_MEDIUM));
        output.accept(BuiltinRelics.SHIP_LARGE_PRIZE, prize(2f, 5f, Relics.SHIP, LARGE, 1f, ArtifactRolls.LARGE, 1f));
        output.accept(BuiltinRelics.MIND_LARGE_PRIZE, prize(2f, 5f, Relics.MIND, LARGE, 1f, ArtifactRolls.LARGE, 1f));
        output.accept(BuiltinRelics.SHIP_HUGE_PRIZE, prize(4f, 8f, Relics.SHIP, HUGE, 1f, ArtifactRolls.HUGE, 1f));
        output.accept(BuiltinRelics.MIND_HUGE_PRIZE, prize(4f, 8f, Relics.MIND, HUGE, 1f, ArtifactRolls.HUGE, 1f));
        // dyson-ruins: what each piece was built from, never a finished payload, so a launch still takes the Assembly Rig's work.
        output.accept(BuiltinRelics.DYSON_SATELLITE_PRIZE, LootTable.lootTable()
                .withPool(part(com.voidreclaimer.registry.ModMaterials.HIGH_EFFICIENCY_SOLAR_CELL.get(), 1f, 1f, 2f))
                .withPool(part(com.voidreclaimer.registry.ModMaterials.CARBON_COMPOSITE_PLATE.get(), 0.5f, 1f, 1f))
                .withPool(part(com.voidreclaimer.registry.ModMaterials.HIGH_OUTPUT_SOLAR_SAIL.get(), 0.25f, 1f, 1f)));
        // swarm-derelicts: part of a payload's parts (2 cells, 2 plates and a frame go into one), never the payload itself.
        output.accept(BuiltinRelics.DERELICT_SATELLITE_LOOT, LootTable.lootTable()
                .withPool(part(com.voidreclaimer.registry.ModMaterials.HIGH_EFFICIENCY_SOLAR_CELL.get(), 1f, 1f, 1f))
                .withPool(part(com.voidreclaimer.registry.ModMaterials.CARBON_COMPOSITE_PLATE.get(), 1f, 1f, 1f))
                .withPool(part(com.voidreclaimer.registry.ModMaterials.ZERO_G_PRECISION_FRAME.get(), 0.25f, 1f, 1f)));
        output.accept(BuiltinRelics.DYSON_TRUSS_PRIZE, LootTable.lootTable()
                .withPool(part(com.voidreclaimer.registry.ModMaterials.MICRO_ALLOY_SHEET.get(), 1f, 1f, 2f))
                .withPool(part(com.voidreclaimer.registry.ModMaterials.THERMAL_SHIELDING_TILE.get(), 0.5f, 1f, 1f))
                .withPool(part(com.voidreclaimer.registry.ModMaterials.ZERO_G_PRECISION_FRAME.get(), 0.2f, 1f, 1f)));
        output.accept(BuiltinRelics.DYSON_SHELL_PRIZE, LootTable.lootTable()
                .withPool(part(com.voidreclaimer.registry.ModMaterials.THERMAL_SHIELDING_TILE.get(), 1f, 2f, 4f))
                .withPool(part(com.voidreclaimer.registry.ModMaterials.MICRO_ALLOY_SHEET.get(), 1f, 1f, 2f)));
    }

    /** A pool of {@code least} to {@code most} of {@code item}, given with {@code chance}. */
    private static LootPool.Builder part(Item item, float chance, float least, float most) {
        LootPool.Builder pool = LootPool.lootPool().setRolls(ConstantValue.exactly(1f))
                .add(LootItem.lootTableItem(item).apply(SetItemCountFunction.setCount(UniformGenerator.between(least, most))));
        return chance < 1f ? pool.when(LootItemRandomChanceCondition.randomChance(chance)) : pool;
    }

    /** A small wreck's prize: a piece of its memory, and now and then a little Void Alloy. */
    private static LootTable.Builder shards(ResourceLocation kind) {
        return LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f)).add(LootItem.lootTableItem(ModItems.DATA_SHARD.get())
                        .apply(SetItemCountFunction.setCount(UniformGenerator.between(1f, 2f)))
                        .apply(SetComponentsFunction.setComponent(ModDataComponents.RELIC_KIND.get(), kind))))
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f)).when(LootItemRandomChanceCondition.randomChance(SHARD_ALLOY_CHANCE))
                        .add(LootItem.lootTableItem(com.voidreclaimer.registry.ModMaterials.VOID_ALLOY.get())))
                .withPool(artifact(ArtifactRolls.SMALL, ARTIFACT_IN_SMALL));
    }

    /** A wreck's prize: Void Alloy, and sometimes a schematic of what its kind and size can hold. */
    private static LootTable.Builder prize(float least, float most, ResourceLocation kind, int length, float schematicChance, int wreck, float artifactChance) {
        return LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f))
                        .add(LootItem.lootTableItem(com.voidreclaimer.registry.ModMaterials.VOID_ALLOY.get()).apply(SetItemCountFunction.setCount(UniformGenerator.between(least, most)))))
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f)).when(LootItemRandomChanceCondition.randomChance(schematicChance))
                        .add(LootItem.lootTableItem(ModItems.SCHEMATIC.get()).apply(RollSchematic.of(kind, length))))
                .withPool(artifact(wreck, artifactChance));
    }

    /** A crawlspace's cache (row n1207c-crawlspaces; "Richer", row n1208j-cache-loot): 3 to 4 stacks of components, and a schematic 40% of the time. */
    private static LootTable.Builder cache() {
        return LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(UniformGenerator.between(3f, 4f))
                        .add(goods(com.voidreclaimer.registry.ModMaterials.PLATE.get(), 4, 1f, 3f))
                        .add(goods(com.voidreclaimer.registry.ModMaterials.CIRCUIT.get(), 3, 1f, 2f))
                        .add(goods(com.voidreclaimer.registry.ModMaterials.MOTOR.get(), 2, 1f, 1f))
                        .add(goods(com.voidreclaimer.registry.ModMaterials.POWER_CELL.get(), 1, 1f, 1f)))
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f)).when(LootItemRandomChanceCondition.randomChance(SCHEMATIC_IN_CACHE))
                        .add(LootItem.lootTableItem(ModItems.SCHEMATIC.get()).apply(RollSchematic.of(Relics.SHIP, MEDIUM))));
    }

    /** A part with a tier and traits, rolled when the locker is opened. */
    private static LootPool.Builder artifact(int wreck, float chance) {
        return LootPool.lootPool().setRolls(ConstantValue.exactly(1f)).when(LootItemRandomChanceCondition.randomChance(chance))
                .add(LootItem.lootTableItem(ModItems.RELIC_SCRAP.get()).apply(RollArtifact.of(wreck)));
    }

    /** A locker's stores: scrap and ingots, and the components a wreck of this rank holds ({@link ComponentLoot}). */
    private static LootTable.Builder stores(int rank, float fewest, float most, float leastEach, float mostEach) {
        LootPool.Builder pool = LootPool.lootPool().setRolls(UniformGenerator.between(fewest, most))
                .add(goods(ModItems.RELIC_SCRAP.get(), 6, leastEach, mostEach))
                .add(goods(Items.IRON_INGOT, 3, 1f, 4f))
                .add(goods(Items.COPPER_INGOT, 3, 1f, 5f));
        ComponentKinds.BUILTIN.forEach((id, kind) -> {
            if (ComponentLoot.appears(kind.tier(), rank)) {
                pool.add(goods(BuiltInRegistries.ITEM.get(kind.item()), ComponentLoot.weight(kind.tier(), rank), 1f, ComponentLoot.most(kind.tier())));
            }
        });
        return LootTable.lootTable().withPool(pool);
    }

    private static LootPoolEntryContainer.Builder<?> goods(Item item, int weight, float least, float most) {
        return LootItem.lootTableItem(item).setWeight(weight).apply(SetItemCountFunction.setCount(UniformGenerator.between(least, most)));
    }
}
