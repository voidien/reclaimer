package com.voidreclaimer.datagen;

import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModMaterials;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.HolderLookup;
import net.minecraft.advancements.critereon.StatePropertiesPredicate;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.predicates.InvertedLootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

/**
 * Block drops when broken without the Salvage Tool (which refunds dust instead). Every block of ours with a block entity keeps its name
 * through breaking and placing (the owner's answer {@code cp-names-kept}, 2026-12-03): its drop copies {@code minecraft:custom_name} from
 * the block entity, which keeps the name of the item it was placed from in its components (or, for a block that owns its name, the
 * Station Core, Station Anchor and Backup Core, gives it back from {@code collectImplicitComponents}). {@link #generate} refuses a block
 * entity's block whose table does not.
 */
public final class ModBlockLootProvider extends BlockLootSubProvider {
    /** The blocks given a table that copies {@code minecraft:custom_name}: every block of ours with a block entity must be one. */
    private final Set<Block> keepingNames = new HashSet<>();

    public ModBlockLootProvider(HolderLookup.Provider registries) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
    }

    @Override
    protected void generate() {
        dropSelf(ModBlocks.SCAFFOLD.get());
        dropSelf(ModBlocks.AIRSHIP_ENVELOPE.get());
        // A block that wears drops itself whole or worn, and damaged or failing a plate by its share of one (wearing, below).
        wearing(ModBlocks.GONDOLA_HULL.get(), 0f);
        dropSelf(ModBlocks.AIRSHIP_PROPELLER.get());
        dropSelf(ModBlocks.BIO_ENGINE.get());
        dropSelf(ModBlocks.ASHEN_SLAG.get());
        dropSelf(ModBlocks.PORTAL_FRAME.get());
        dropSelf(ModBlocks.CHEMICAL_THRUSTER.get());
        dropSelf(ModBlocks.ION_THRUSTER.get());
        dropSelf(ModBlocks.RCS_THRUSTER.get());
        dropSelf(ModBlocks.GYROSCOPE.get());
        dropSelf(ModBlocks.HELM.get());
        dropSelf(ModBlocks.CREW_STATION.get());
        dropSelfCarryingUnread(ModBlocks.STATION_CORE.get());
        dropSelfCarryingUnread(ModBlocks.STATION_ANCHOR.get());
        dropSelf(ModBlocks.DOCKING_CLAMP.get());
        dropSelf(ModBlocks.HANGAR_CRADLE.get());
        dropSelf(ModBlocks.REPAIR_BAY.get());
        dropSelf(ModBlocks.REPAIR_BAY_FRAME.get());
        dropSelf(ModBlocks.MAG_CLAMP.get());
        dropSelf(ModBlocks.ASTEROID_TUG.get());
        dropSelf(ModBlocks.GRAVITY_GENERATOR.get());
        dropSelf(ModBlocks.ARTIFICIAL_MASS.get());
        dropSelfCarryingUnread(ModBlocks.UPLINK_SEAT.get());
        dropSelfCarryingUnread(ModBlocks.RELAY.get());
        dropSelf(ModBlocks.CHARGING_PAD.get());
        dropSelfCarryingUnread(ModBlocks.BLUEPRINT_PRINTER.get());
        dropSelfCarryingUnread(ModBlocks.HEATER.get());
        dropSelf(ModBlocks.FABRICATOR.get());
        dropSelf(ModBlocks.STORAGE_LINK_CABLE.get());
        dropSelfCarryingUnread(ModBlocks.STORAGE_LABEL.get());
        // Not its dust: broken, the tank lets that out where it stood (dust/DustSpills). Copied here too, an explosion or a drill, which make
        // the loot before the block goes, would give it twice.
        dropSelf(ModBlocks.DUST_TANK.get());
        // Each grade and paint: a quarter of a plate a block (eight from two plates, four from an iron sheet, or from hull plating with a
        // dye, alloy or ingots); a slab half that (two cut from a block); stairs the same (one cut from a block).
        ModBlocks.HULL.values().forEach(set -> {
            wearing(set.block().get(), 0.25f);
            wearingSlab(set.slab().get(), 0.125f);
            wearing(set.stairs().get(), 0.25f);
            // Any other shape is one plate: its item is the plate's. So is one with markings painted into it.
            wearing(set.shaped().get(), 0.25f);
            wearing(set.stenciled().get(), 0.25f);
        });
        // A Carved Block's item carries its pieces (hull/CarvedBlockEntity), those it can't read too.
        add(ModBlocks.CARVED_BLOCK.get(), block -> LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f))
                .add(LootItem.lootTableItem(block).apply(keepingName(block, CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                        .include(com.voidreclaimer.registry.ModDataComponents.CARVING.get()).include(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()))))
                .when(net.minecraft.world.level.storage.loot.predicates.ExplosionCondition.survivesExplosion()
                        .or(com.voidreclaimer.registry.KeepsUnreadCondition.keepsUnread()))));
        // A Cover Frame is one plate of its grade; its cover drops as it goes (hull/CoverFrame).
        ModBlocks.COVER_FRAMES.values().forEach(set -> {
            wearingCarryingUnread(set.block().get(), 0.25f);
            wearingCarryingUnread(set.shaped().get(), 0.25f);
        });
        // A viewport four from one hull plating and glass; a pane sixteen from six viewports.
        wearing(ModBlocks.VIEWPORT.get(), 0.0625f);
        wearing(ModBlocks.VIEWPORT_SHAPED.get(), 0.0625f);
        wearing(ModBlocks.VIEWPORT_PANE.get(), 0.0234375f);
        // A block of a dome is one viewport.
        dropOther(ModBlocks.DOME_GLASS.get(), ModBlocks.VIEWPORT.get());
        // Grating eight from a plate, or two cut from a hull plating; its slab two cut from one.
        wearing(ModBlocks.DECK_GRATING.get(), 0.125f);
        wearingSlab(ModBlocks.DECK_GRATING_SLAB.get(), 0.0625f);
        // A frame six from three hull plating; a truss two cut from a frame.
        wearing(ModBlocks.HULL_FRAME.get(), 0.125f);
        wearing(ModBlocks.HULL_TRUSS.get(), 0.0625f);
        trim(ModBlocks.BRASS_TRIM_STRIP.get());
        trim(ModBlocks.COPPER_TRIM_STRIP.get());
        dropSelf(ModBlocks.MARKING.get());
        trim(ModBlocks.DECK_RAILING.get());
        dropSelf(ModBlocks.HULL_RUNGS.get());
        dropSelf(ModBlocks.ANTENNA_MAST.get());
        dropSelf(ModBlocks.LANDING_LEG.get());
        dropSelf(ModBlocks.RADIATOR_PANEL.get());
        dropSelf(ModBlocks.PORTHOLE.get());
        dropSelf(ModBlocks.BRIDGE_CONSOLE.get());
        dropSelf(ModBlocks.GRAB_RAIL.get());
        dropSelf(ModBlocks.CABLE_TRAY.get());
        dropSelf(ModBlocks.ANTENNA_DISH.get());
        dropSelf(ModBlocks.CONTAINER_LATCH.get());
        dropSelf(ModBlocks.CARGO_NET.get());
        dropSelfCarryingUnread(ModBlocks.CARGO_CRATE.get());
        dropSelf(ModBlocks.DOCK_STRUT.get());
        dropSelf(ModBlocks.TOOL_RACK.get());
        dropSelfCarryingUnread(ModBlocks.PARTS_SHELF.get());
        dropSelf(ModBlocks.CABLE_REEL.get());
        dropSelf(ModBlocks.BUNK.get());
        dropSelfCarryingUnread(ModBlocks.CREW_LOCKER.get());
        dropSelf(ModBlocks.GALLEY_COUNTER.get());
        dropSelfCarryingUnread(ModBlocks.TABLE.get());
        dropSelfCarryingUnread(ModBlocks.WALL_SHELF.get());
        dropSelfCarryingUnread(ModBlocks.TOOL_HOOKS.get());
        dropSelf(ModBlocks.STOOL.get());
        dropSelf(ModBlocks.WALL_SCREEN.get());
        dropSelf(ModBlocks.FLOATING_CLUTTER.get());
        dropSelf(ModBlocks.PLANT_TRAY.get());
        // The lower half is the item, and carries what of its set can't be read.
        selfCarryingUnread(ModBlocks.SUIT_RACK.get(), LootItemBlockStatePropertyCondition.hasBlockStateProperties(ModBlocks.SUIT_RACK.get())
                .setProperties(StatePropertiesPredicate.Builder.properties().hasProperty(com.voidreclaimer.hull.SuitRackBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)));
        dropSelf(ModBlocks.POSTER.get());
        dropSelfCarryingUnread(ModBlocks.MEDICINE_CABINET.get());
        dropSelf(ModBlocks.ENGINE_HOUSING.get());
        dropSelf(ModBlocks.ENGINE_BELL.get());
        dropSelf(ModBlocks.STRAPPED_FUEL_TANK.get());
        dropSelf(ModBlocks.INTAKE.get());
        ModBlocks.TUBES.values().forEach(block -> {
            if (block.get() instanceof EntityBlock) {
                dropSelf(block.get());
            } else {
                dropOther(block.get(), block.get().asItem());
            }
        });
        dropSelf(ModBlocks.HULL_VENT.get());
        dropSelf(ModBlocks.HULL_GRILLE.get());
        dropSelf(ModBlocks.REGISTRY_PLATE.get());
        dropSelf(ModBlocks.HULL_PIPE.get());
        add(ModBlocks.HULL_DOOR.get(), createDoorTable(ModBlocks.HULL_DOOR.get()));
        dropSelf(ModBlocks.HULL_HATCH.get());
        dropSelf(ModBlocks.SLIDING_HATCH.get());
        dropSelf(ModBlocks.BLAST_DOOR.get());
        dropSelf(ModBlocks.HANGAR_DOOR.get());
        dropSelf(ModBlocks.AIRLOCK_PANEL.get());
        dropSelf(ModBlocks.AIR_VENT.get());
        dropSelf(ModBlocks.HULL_LINK.get());
        add(ModBlocks.PRESSURE_DOOR.get(), createDoorTable(ModBlocks.PRESSURE_DOOR.get()));
        dropSelf(ModBlocks.IRIS_HATCH.get());
        dropSelf(ModBlocks.HULL_LAMP.get());
        dropSelf(ModBlocks.HULL_LAMP_SHAPED.get());
        dropSelf(ModBlocks.WIRED_HULL_PLATE.get());
        dropSelf(ModBlocks.WIRED_HULL_PLATE_SHAPED.get());
        dropSelf(ModBlocks.WIRED_CONDUIT.get());
        dropSelf(ModBlocks.HULL_BATTERY.get());
        dropSelf(ModBlocks.JUMP_DRIVE.get());
        dropSelfCarryingUnread(ModBlocks.MATTER_EXTRACTOR.get());
        dropSelf(ModBlocks.LIGHT_STRIP.get());
        dropSelf(ModBlocks.NAV_LIGHT.get());
        dropSelf(ModBlocks.ALARM_LIGHT.get());
        dropSelf(ModBlocks.ALARM_PANEL.get());
        dropSelf(ModBlocks.HULL_CAMERA.get());
        dropSelf(ModBlocks.VIDEO_SCREEN.get());
        dropSelf(ModBlocks.CARGO_RAILGUN.get());
        dropSelf(ModBlocks.RAILGUN_CATCHER.get());
        dropSelfCarryingUnread(ModBlocks.DATA_MONOLITH.get());
        dropSelf(ModBlocks.MONOLITH_STONE.get());
        dropSelf(ModBlocks.SHIELD_PYLON.get());
        dropSelf(ModBlocks.PYLON_STONE.get());
        dropSelfCarryingUnread(ModBlocks.PROBE_LAUNCHER.get());
        dropSelf(ModBlocks.RELIC_HULL.get());
        dropSelf(ModBlocks.RELIC_SEAT.get());
        dropSelf(ModBlocks.RELIC_CASING.get());
        dropSelf(ModBlocks.RELIC_ARRAY.get());
        // Heavy parts give rare components and now and then an artifact part (row n1207c-heavy-gives); the amounts are placeholders.
        add(ModBlocks.ENGINE_ASSEMBLY.get(), heavyPart(ModMaterials.POWER_CELL.get(), 2f, 3f, ModMaterials.SUPERCONDUCTOR.get(), 0.25f));
        add(ModBlocks.REACTOR_HOUSING.get(), heavyPart(ModMaterials.SUPERCONDUCTOR.get(), 1f, 2f, ModMaterials.POWER_CELL.get(), 0.5f));
        add(ModBlocks.CARGO_CRANE.get(), heavyPart(ModMaterials.MOTOR.get(), 2f, 4f, ModMaterials.POWER_CELL.get(), 0.5f));
        // Story props are worth one scrap and nothing else (docs/design/relics.md, "Clues, not labels").
        dropOther(ModBlocks.RELIC_SMASHED_INSTRUMENTS.get(), com.voidreclaimer.registry.ModItems.RELIC_SCRAP.get());
        dropOther(ModBlocks.RELIC_POD_CRADLE.get(), com.voidreclaimer.registry.ModItems.RELIC_SCRAP.get());
        dropOther(ModBlocks.RELIC_CARGO_RACK.get(), com.voidreclaimer.registry.ModItems.RELIC_SCRAP.get());
        dropOther(ModBlocks.RELIC_CROSSED_CHART.get(), com.voidreclaimer.registry.ModItems.RELIC_SCRAP.get());
        dropSelf(ModBlocks.WRECK_NAV_LIGHT.get());
        dropSelf(ModBlocks.WRECK_EMERGENCY_LIGHT.get());
        dropSelf(ModBlocks.WRECK_SPARKS.get());
        dropSelfCarryingUnread(ModBlocks.RELIC_LOCKER.get());
        dropSelf(ModBlocks.HOLO_PROJECTOR.get());
        dropSelfCarryingUnread(ModBlocks.TERRAFORMING_SPIRE.get());
        dropSelf(ModBlocks.VESSEL_SENSOR.get());
        dropSelf(ModBlocks.TETHER_ANCHOR.get());
        dropSelf(ModBlocks.SKY_SENSOR.get());
        dropSelf(ModBlocks.SURVEY_SCANNER.get());
        dropSelf(ModBlocks.BACKUP_CORE.get());
        // Its tanks go with it (machine/ElectrolyzerBlockEntity, the tanks component).
        keepingNames.add(ModBlocks.ELECTROLYZER.get());
        add(ModBlocks.ELECTROLYZER.get(), block -> net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(applyExplosionCondition(block,
                net.minecraft.world.level.storage.loot.LootPool.lootPool().setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1))
                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(block)
                                .apply(net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction.copyComponents(
                                        net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction.Source.BLOCK_ENTITY)
                                        .include(com.voidreclaimer.registry.ModDataComponents.TANKS.get()).include(DataComponents.CUSTOM_NAME))))));
        // Its tanks go with it, as the Electrolyzer's do (machine/GreenhouseBlockEntity).
        keepingNames.add(ModBlocks.GREENHOUSE.get());
        add(ModBlocks.GREENHOUSE.get(), block -> net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(applyExplosionCondition(block,
                net.minecraft.world.level.storage.loot.LootPool.lootPool().setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1))
                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(block)
                                .apply(net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction.copyComponents(
                                        net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction.Source.BLOCK_ENTITY)
                                        .include(com.voidreclaimer.registry.ModDataComponents.TANKS.get()).include(DataComponents.CUSTOM_NAME))))));
        dropSelfCarryingUnread(ModBlocks.SPINNER.get());
        // Its dust goes with it too (machine/press/PoweredPressBlockEntity).
        keepingNames.add(ModBlocks.POWERED_PRESS.get());
        add(ModBlocks.POWERED_PRESS.get(), block -> net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(applyExplosionCondition(block,
                net.minecraft.world.level.storage.loot.LootPool.lootPool().setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1))
                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(block)
                                .apply(net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction.copyComponents(
                                        net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction.Source.BLOCK_ENTITY)
                                        .include(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get())
                                        .include(com.voidreclaimer.registry.ModDataComponents.HELD_DUST.get()).include(DataComponents.CUSTOM_NAME))))));
        // The Recycler's dust goes with it as the press's does (recycler/RecyclerBlockEntity).
        keepingNames.add(ModBlocks.RECYCLER.get());
        add(ModBlocks.RECYCLER.get(), block -> net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(applyExplosionCondition(block,
                net.minecraft.world.level.storage.loot.LootPool.lootPool().setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1))
                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(block)
                                .apply(net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction.copyComponents(
                                        net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction.Source.BLOCK_ENTITY)
                                        .include(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get())
                                        .include(com.voidreclaimer.registry.ModDataComponents.HELD_DUST.get()).include(DataComponents.CUSTOM_NAME))))));
        dropSelfCarryingUnread(ModBlocks.CLOUD_SIPHON.get());
        dropSelf(ModBlocks.KINETIC_DRIVE_BASE.get());
        dropSelfCarryingUnread(ModBlocks.LAUNCH_CONTROLLER.get());
        dropSelfCarryingUnread(ModBlocks.PAYLOAD_CHAMBER.get());
        dropSelf(ModBlocks.MAGNETIC_BARREL_NOZZLE.get());
        dropSelf(ModBlocks.QUANTUM_RECEIVER.get());
        dropSelf(ModBlocks.SOLAR_TRACKER.get());
        dropSelf(ModBlocks.SOLAR_TRACKER_MK2.get());
        dropSelfCarryingUnread(ModBlocks.STEAM_TURBINE.get());
        dropSelf(ModBlocks.SOLAR_PANEL.get());
        dropSelf(ModBlocks.SOLAR_WING.get());
        dropSelf(ModBlocks.SWARM_DISH.get());
        // What the Matter Harvester takes out whole; the Mechanical Drill grinds the block to dust instead.
        dropSelf(ModBlocks.ASTEROID_SILICATE.get());
        dropSelf(ModBlocks.ASTEROID_ICE.get());
        dropSelf(ModBlocks.ASTEROID_CARBON.get());
        dropSelf(ModBlocks.ASTEROID_METALLIC.get());
        dropSelf(ModBlocks.CRYSTAL_SILICATE.get());
        dropSelf(ModBlocks.CRYSTAL_ICE.get());
        dropSelf(ModBlocks.CRYSTAL_CARBON.get());
        dropSelf(ModBlocks.CRYSTAL_METALLIC.get());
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
        for (Block block : getKnownBlocks()) {
            // One that drops nothing (a wreck's door) has no name to keep, nor one made of a placed plate, which has forgotten its item's.
            boolean drops = !block.getLootTable().equals(net.minecraft.world.level.storage.loot.BuiltInLootTables.EMPTY) && !(block instanceof com.voidreclaimer.hull.StenciledPlateBlock);
            if (drops && block instanceof EntityBlock && !block.asItem().equals(net.minecraft.world.item.Items.AIR) && !keepingNames.contains(block)) {
                throw new IllegalStateException(block + " has a block entity, but its drop does not keep its name: give it a table through"
                        + " dropSelf, dropSelfCarryingUnread or keepingName (cp-names-kept)");
            }
        }
    }

    /** Drops itself; a block with a block entity keeps its name ({@link #keepingName}). */
    @Override
    public void dropSelf(Block block) {
        if (block instanceof EntityBlock) {
            add(block, self -> LootTable.lootTable().withPool(applyExplosionCondition(self, LootPool.lootPool().setRolls(ConstantValue.exactly(1f))
                    .add(LootItem.lootTableItem(self).apply(keepingName(self, CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)))))));
        } else {
            super.dropSelf(block);
        }
    }

    /** {@code copy} with the block entity's {@code minecraft:custom_name} included, {@code block} noted as keeping its name. */
    private CopyComponentsFunction.Builder keepingName(Block block, CopyComponentsFunction.Builder copy) {
        keepingNames.add(block);
        return copy.include(DataComponents.CUSTOM_NAME);
    }

    /**
     * The drops of a block that wears (block wear PR 5a, the owner's answers of 2026-11-18: {@code n1117k-wear-free-repair}, and asked
     * after it, "a 1-in-4 chance of a plate"): whole or worn it drops itself; damaged or failing it drops no block, and one plate by the
     * chance {@code plates}, its share of a plate by its cheapest recipe ({@code WornDropsTest} works each one out again from the recipes).
     * Breaking a worn block and placing it again is then no free repair, and a plate's worth is never more than the block held. A block
     * made with no plate (the gondola hull) drops nothing damaged or failing.
     */
    private void wearing(Block block, float plates) {
        LootTable.Builder table = LootTable.lootTable().withPool(applyExplosionCondition(block, LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1f)).add(LootItem.lootTableItem(block)).when(stages(block, BlockWearStage.WHOLE, BlockWearStage.WORN))));
        if (plates > 0f) {
            table.withPool(plate(block, plates, null));
        }
        add(block, table);
    }

    /**
     * {@link #wearing} for a block that keeps items it can't read ({@code registry/KeepsUnread}): its own item carries them, so one that keeps
     * any drops itself whatever its wear, and blown up too (L134).
     */
    private void wearingCarryingUnread(Block block, float plates) {
        add(block, LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f))
                        .add(LootItem.lootTableItem(block).apply(keepingName(block, CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                .include(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()))))
                        .when(stages(block, BlockWearStage.WHOLE, BlockWearStage.WORN).and(net.minecraft.world.level.storage.loot.predicates.ExplosionCondition.survivesExplosion())
                                .or(com.voidreclaimer.registry.KeepsUnreadCondition.keepsUnread())))
                .withPool(plate(block, plates, InvertedLootItemCondition.invert(com.voidreclaimer.registry.KeepsUnreadCondition.keepsUnread()))));
    }

    /** {@link #wearing} for a slab: a double slab drops two whole or worn, and has twice a half's chance of a plate damaged or failing. */
    private void wearingSlab(SlabBlock block, float plates) {
        var isDouble = LootItemBlockStatePropertyCondition.hasBlockStateProperties(block)
                .setProperties(StatePropertiesPredicate.Builder.properties().hasProperty(SlabBlock.TYPE, SlabType.DOUBLE));
        add(block, LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f))
                        .add(applyExplosionDecay(block, LootItem.lootTableItem(block).apply(SetItemCountFunction.setCount(ConstantValue.exactly(2f)).when(isDouble))))
                        .when(stages(block, BlockWearStage.WHOLE, BlockWearStage.WORN)))
                .withPool(plate(block, plates, InvertedLootItemCondition.invert(isDouble)))
                .withPool(plate(block, Math.min(1f, 2f * plates), isDouble)));
    }

    /** A strip for every line of a trim. */
    private void trim(com.voidreclaimer.hull.TrimBlock block) {
        var strips = LootItem.lootTableItem(block).apply(SetItemCountFunction.setCount(ConstantValue.exactly(0f)));
        for (com.voidreclaimer.hull.TrimLine line : com.voidreclaimer.hull.TrimLine.values()) {
            strips.apply(SetItemCountFunction.setCount(ConstantValue.exactly(1f), true).when(LootItemBlockStatePropertyCondition.hasBlockStateProperties(block)
                    .setProperties(StatePropertiesPredicate.Builder.properties().hasProperty(line.property(), true))));
        }
        add(block, LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f)).add(applyExplosionDecay(block, strips))));
    }

    /** One plate by the chance {@code chance}, from a damaged or failing {@code block}, when {@code also} holds too (null: always). */
    private LootPool.Builder plate(Block block, float chance, @javax.annotation.Nullable LootItemCondition.Builder also) {
        LootPool.Builder pool = LootPool.lootPool().setRolls(ConstantValue.exactly(1f)).add(LootItem.lootTableItem(ModMaterials.PLATE.get()))
                .when(stages(block, BlockWearStage.DAMAGED, BlockWearStage.FAILING)).when(LootItemRandomChanceCondition.randomChance(chance));
        if (also != null) {
            pool.when(also);
        }
        return applyExplosionCondition(block, pool);
    }

    /** Drops itself, carrying what the block kept and could not read (the {@code kept_unread} component, L134), and its name. */
    private void dropSelfCarryingUnread(Block block) {
        selfCarryingUnread(block);
    }

    /** As {@link #dropSelfCarryingUnread}, where all of {@code only} are met. */
    private void selfCarryingUnread(Block block, LootItemCondition.Builder... only) {
        keepingNames.add(block);
        var pool = net.minecraft.world.level.storage.loot.LootPool.lootPool().setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1))
                .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(block)
                        .apply(net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction.copyComponents(
                                net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction.Source.BLOCK_ENTITY)
                                .include(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()).include(DataComponents.CUSTOM_NAME)));
        for (LootItemCondition.Builder condition : only) {
            pool.when(condition);
        }
        // Blown up, it drops by the explosion's chance unless it keeps a stack it can't read: only its item carries those (L134).
        pool.when(net.minecraft.world.level.storage.loot.predicates.ExplosionCondition.survivesExplosion()
                .or(com.voidreclaimer.registry.KeepsUnreadCondition.keepsUnread()));
        add(block, net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(pool));
    }

    /** {@code block} at stage {@code one} or {@code other}. */
    private static LootItemCondition.Builder stages(Block block, int one, int other) {
        return LootItemBlockStatePropertyCondition.hasBlockStateProperties(block)
                .setProperties(StatePropertiesPredicate.Builder.properties().hasProperty(BlockWearStage.STAGE, one))
                .or(LootItemBlockStatePropertyCondition.hasBlockStateProperties(block)
                        .setProperties(StatePropertiesPredicate.Builder.properties().hasProperty(BlockWearStage.STAGE, other)));
    }

    /** The chance a heavy part holds an artifact part, a placeholder. */
    private static final float HEAVY_PART_ARTIFACT_CHANCE = 0.1f;

    /**
     * A heavy part's drop: {@code least} to {@code most} of {@code main}, a {@code chance} of one {@code extra}, and now and then an artifact
     * part, rolled as a medium wreck's. Nothing of the block itself: what is cut free is what it held.
     */
    private static LootTable.Builder heavyPart(net.minecraft.world.item.Item main, float least, float most, net.minecraft.world.item.Item extra, float chance) {
        return LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f)).add(LootItem.lootTableItem(main)
                        .apply(SetItemCountFunction.setCount(net.minecraft.world.level.storage.loot.providers.number.UniformGenerator.between(least, most)))))
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f)).when(LootItemRandomChanceCondition.randomChance(chance))
                        .add(LootItem.lootTableItem(extra)))
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f)).when(LootItemRandomChanceCondition.randomChance(HEAVY_PART_ARTIFACT_CHANCE))
                        .add(LootItem.lootTableItem(com.voidreclaimer.registry.ModItems.RELIC_SCRAP.get())
                                .apply(com.voidreclaimer.relic.RollArtifact.of(com.voidreclaimer.relic.ArtifactRolls.MEDIUM))));
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return ModBlocks.BLOCKS.getEntries().stream().map(holder -> (Block) holder.get()).toList();
    }
}
