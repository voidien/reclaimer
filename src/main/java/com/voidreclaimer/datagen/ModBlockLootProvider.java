package com.voidreclaimer.datagen;

import com.voidreclaimer.registry.ModBlocks;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;

/** Block drops when broken without the Salvage Tool (which refunds dust instead). */
public final class ModBlockLootProvider extends BlockLootSubProvider {
    public ModBlockLootProvider(HolderLookup.Provider registries) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
    }

    @Override
    protected void generate() {
        dropSelf(ModBlocks.SCAFFOLD.get());
        dropSelf(ModBlocks.AIRSHIP_ENVELOPE.get());
        dropSelf(ModBlocks.GONDOLA_HULL.get());
        dropSelf(ModBlocks.AIRSHIP_PROPELLER.get());
        dropSelf(ModBlocks.BIO_ENGINE.get());
        dropSelf(ModBlocks.ASHEN_SLAG.get());
        dropSelf(ModBlocks.PORTAL_FRAME.get());
        dropSelf(ModBlocks.CHEMICAL_THRUSTER.get());
        dropSelf(ModBlocks.ION_THRUSTER.get());
        dropSelf(ModBlocks.RCS_THRUSTER.get());
        dropSelf(ModBlocks.GYROSCOPE.get());
        dropSelf(ModBlocks.HELM.get());
        dropSelf(ModBlocks.STATION_CORE.get());
        dropSelf(ModBlocks.STATION_ANCHOR.get());
        dropSelf(ModBlocks.DOCKING_CLAMP.get());
        dropSelf(ModBlocks.ASTEROID_TUG.get());
        dropSelf(ModBlocks.GRAVITY_GENERATOR.get());
        dropSelf(ModBlocks.ARTIFICIAL_MASS.get());
        dropSelf(ModBlocks.UPLINK_SEAT.get());
        dropSelf(ModBlocks.RELAY.get());
        dropSelf(ModBlocks.CHARGING_PAD.get());
        dropSelf(ModBlocks.HEATER.get());
        dropSelf(ModBlocks.FABRICATOR.get());
        // Its dust goes with it (dust/DustTankBlockEntity, the held_dust component).
        add(ModBlocks.DUST_TANK.get(), block -> net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(applyExplosionCondition(block,
                net.minecraft.world.level.storage.loot.LootPool.lootPool().setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1))
                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(block)
                                .apply(net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction.copyComponents(
                                        net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction.Source.BLOCK_ENTITY)
                                        .include(com.voidreclaimer.registry.ModDataComponents.HELD_DUST.get()))))));
        ModBlocks.HULL.values().forEach(set -> {
            dropSelf(set.block().get());
            add(set.slab().get(), createSlabItemTable(set.slab().get()));
            dropSelf(set.stairs().get());
        });
        dropSelf(ModBlocks.VIEWPORT.get());
        dropSelf(ModBlocks.VIEWPORT_PANE.get());
        dropSelf(ModBlocks.DECK_GRATING.get());
        add(ModBlocks.DECK_GRATING_SLAB.get(), createSlabItemTable(ModBlocks.DECK_GRATING_SLAB.get()));
        dropSelf(ModBlocks.HULL_FRAME.get());
        dropSelf(ModBlocks.HULL_TRUSS.get());
        add(ModBlocks.HULL_DOOR.get(), createDoorTable(ModBlocks.HULL_DOOR.get()));
        dropSelf(ModBlocks.HULL_HATCH.get());
        dropSelf(ModBlocks.SLIDING_HATCH.get());
        dropSelf(ModBlocks.IRIS_HATCH.get());
        dropSelf(ModBlocks.HULL_LAMP.get());
        dropSelf(ModBlocks.WIRED_HULL_PLATE.get());
        dropSelf(ModBlocks.WIRED_CONDUIT.get());
        dropSelf(ModBlocks.HULL_BATTERY.get());
        dropSelf(ModBlocks.LIGHT_STRIP.get());
        dropSelf(ModBlocks.CARGO_RAILGUN.get());
        dropSelf(ModBlocks.RAILGUN_CATCHER.get());
        dropSelf(ModBlocks.DATA_MONOLITH.get());
        dropSelf(ModBlocks.MONOLITH_STONE.get());
        dropSelf(ModBlocks.SHIELD_PYLON.get());
        dropSelf(ModBlocks.PYLON_STONE.get());
        dropSelf(ModBlocks.PROBE_LAUNCHER.get());
        dropSelf(ModBlocks.RELIC_HULL.get());
        dropSelf(ModBlocks.RELIC_SEAT.get());
        dropSelf(ModBlocks.RELIC_CASING.get());
        dropSelf(ModBlocks.RELIC_ARRAY.get());
        dropSelf(ModBlocks.RELIC_LOCKER.get());
        dropSelf(ModBlocks.HOLO_PROJECTOR.get());
        dropSelf(ModBlocks.TERRAFORMING_SPIRE.get());
        dropSelf(ModBlocks.VESSEL_SENSOR.get());
        dropSelf(ModBlocks.TETHER_ANCHOR.get());
        dropSelf(ModBlocks.SKY_SENSOR.get());
        dropSelf(ModBlocks.SURVEY_SCANNER.get());
        dropSelf(ModBlocks.BACKUP_CORE.get());
        // Its tanks go with it (machine/ElectrolyzerBlockEntity, the tanks component).
        add(ModBlocks.ELECTROLYZER.get(), block -> net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(applyExplosionCondition(block,
                net.minecraft.world.level.storage.loot.LootPool.lootPool().setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1))
                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(block)
                                .apply(net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction.copyComponents(
                                        net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction.Source.BLOCK_ENTITY)
                                        .include(com.voidreclaimer.registry.ModDataComponents.TANKS.get()))))));
        dropSelf(ModBlocks.SPINNER.get());
        dropSelf(ModBlocks.CLOUD_SIPHON.get());
        dropSelf(ModBlocks.KINETIC_DRIVE_BASE.get());
        dropSelf(ModBlocks.LAUNCH_CONTROLLER.get());
        dropSelf(ModBlocks.PAYLOAD_CHAMBER.get());
        dropSelf(ModBlocks.MAGNETIC_BARREL_NOZZLE.get());
        dropSelf(ModBlocks.QUANTUM_RECEIVER.get());
        dropSelf(ModBlocks.SOLAR_TRACKER.get());
        dropSelf(ModBlocks.SOLAR_TRACKER_MK2.get());
        dropSelf(ModBlocks.STEAM_TURBINE.get());
        dropSelf(ModBlocks.SOLAR_PANEL.get());
        // What the Matter Harvester takes out whole; the Mechanical Drill grinds the block to dust instead.
        dropSelf(ModBlocks.ASTEROID_SILICATE.get());
        dropSelf(ModBlocks.ASTEROID_ICE.get());
        dropSelf(ModBlocks.ASTEROID_CARBON.get());
        dropSelf(ModBlocks.ASTEROID_METALLIC.get());
        // Only the Mining Laser gets these: other tools grind ore to dust (see Drilling).
        dropOther(ModBlocks.ASTEROID_IRON_ORE.get(), net.minecraft.world.item.Items.RAW_IRON);
        dropOther(ModBlocks.ASTEROID_COPPER_ORE.get(), net.minecraft.world.item.Items.RAW_COPPER);
        dropOther(ModBlocks.ASTEROID_ZINC_ORE.get(), net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("create:raw_zinc")));
        dropOther(ModBlocks.ASTEROID_GOLD_ORE.get(), net.minecraft.world.item.Items.RAW_GOLD);
        dropOther(ModBlocks.ASTEROID_COAL_ORE.get(), net.minecraft.world.item.Items.COAL);
        dropOther(ModBlocks.ASTEROID_LEAD_ORE.get(), net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("tfmg:raw_lead")));
        dropOther(ModBlocks.ASTEROID_NICKEL_ORE.get(), net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("tfmg:raw_nickel")));
        dropOther(ModBlocks.ASTEROID_LITHIUM_ORE.get(), net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("tfmg:raw_lithium")));
        dropOther(ModBlocks.ASTEROID_VOID_ALLOY_ORE.get(), com.voidreclaimer.registry.ModMaterials.VOID_ALLOY.get());
        // Four or five, as vanilla's redstone ore gives.
        add(ModBlocks.ASTEROID_REDSTONE_ORE.get(), net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(
                net.minecraft.world.level.storage.loot.LootPool.lootPool().setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1))
                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(net.minecraft.world.item.Items.REDSTONE)
                                .apply(net.minecraft.world.level.storage.loot.functions.SetItemCountFunction.setCount(
                                        net.minecraft.world.level.storage.loot.providers.number.UniformGenerator.between(4f, 5f))))));
        dropOther(ModBlocks.ASTEROID_QUARTZ_ORE.get(), net.minecraft.world.item.Items.QUARTZ);
        dropOther(ModBlocks.ASTEROID_PLATINUM_ORE.get(), net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("createpropulsion:raw_platinum")));
        // What the Harvester takes out whole: the real block. A drill grinds them to dust and drops nothing.
        ModBlocks.STONE_TYPES.forEach(stone -> dropOther(ModBlocks.ASTEROID_STONES.get(stone.name()).get(), net.minecraft.core.registries.BuiltInRegistries.ITEM.get(stone.drop())));
        dropSelf(ModBlocks.RICH_ASTEROID_SILICATE.get());
        dropSelf(ModBlocks.RICH_ASTEROID_ICE.get());
        dropSelf(ModBlocks.RICH_ASTEROID_CARBON.get());
        dropSelf(ModBlocks.RICH_ASTEROID_METALLIC.get());
        dropSelf(ModBlocks.DENSE_CORE.get());
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return ModBlocks.BLOCKS.getEntries().stream().map(holder -> (Block) holder.get()).toList();
    }
}
