package com.voidreclaimer.machine;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.behaviour.spouting.BlockSpoutingBehaviour;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModBlocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/** Hooks the machines into Create: stress values, the freezing fan type, spout casting, and the item and fluid handlers. */
public final class MachineSetup {
    public static final DeferredRegister<FanProcessingType> FAN_TYPES = DeferredRegister.create(CreateRegistries.FAN_PROCESSING_TYPE, VoidReclaimer.MOD_ID);

    public static final DeferredHolder<FanProcessingType, FreezingFanType> FREEZING = FAN_TYPES.register("freezing", FreezingFanType::new);

    private MachineSetup() {}

    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            BlockStressValues.IMPACTS.register(ModBlocks.PROBE_LAUNCHER.get(), () -> Config.PROBE_STRESS.get());
            BlockStressValues.IMPACTS.register(ModBlocks.ELECTROLYZER.get(), () -> Config.ELECTROLYZER_STRESS.get());
            BlockStressValues.IMPACTS.register(ModBlocks.SPINNER.get(), () -> Config.SPINNER_STRESS.get());
            BlockStressValues.IMPACTS.register(ModBlocks.CLOUD_SIPHON.get(), () -> Config.SIPHON_STRESS.get());
            BlockStressValues.IMPACTS.register(ModBlocks.CHEMICAL_THRUSTER.get(), () -> Config.THRUSTER_STRESS.get());
            BlockStressValues.IMPACTS.register(ModBlocks.AIRSHIP_PROPELLER.get(), () -> Config.AIRSHIP_PROPELLER_STRESS.get());
            BlockStressValues.IMPACTS.register(ModBlocks.BIO_ENGINE.get(), () -> Config.THRUSTER_STRESS.get());
            BlockStressValues.IMPACTS.register(ModBlocks.KINETIC_DRIVE_BASE.get(), () -> Config.MASS_DRIVER_STRESS.get());
            BlockStressValues.IMPACTS.register(ModBlocks.LAUNCH_CONTROLLER.get(), () -> Config.MASS_DRIVER_STRESS.get());
            BlockStressValues.IMPACTS.register(ModBlocks.TERRAFORMING_SPIRE.get(), () -> Config.SPIRE_STRESS.get());
            BlockStressValues.IMPACTS.register(ModBlocks.SHIELD_PYLON.get(), () -> Config.PYLON_STRESS.get());
            // Per RPM, for tooltips; the Receiver's real output scales with the trusses launched (QuantumReceiverBlockEntity).
            BlockStressValues.CAPACITIES.register(ModBlocks.QUANTUM_RECEIVER.get(), () -> Config.RECEIVER_MAX_STRESS.get() / Config.RECEIVER_RPM.get());
            // Per RPM, for tooltips; the Tracker's real output scales with the light (SolarTrackerBlockEntity).
            BlockStressValues.CAPACITIES.register(ModBlocks.SOLAR_TRACKER.get(), () -> Config.SOLAR_TRACKER_STRESS.get() / Config.SOLAR_TRACKER_RPM.get());
            BlockStressValues.CAPACITIES.register(ModBlocks.STEAM_TURBINE.get(), () -> Config.STEAM_TURBINE_STRESS.get() / Config.STEAM_TURBINE_RPM.get());
            BlockStressValues.CAPACITIES.register(ModBlocks.SOLAR_TRACKER_MK2.get(), () -> Config.SOLAR_TRACKER_MK2_STRESS.get() / Config.SOLAR_TRACKER_MK2_RPM.get());
            BlockSpoutingBehaviour.BY_BLOCK.register(AllBlocks.DEPOT.get(), new SpoutCasting());
            // A Storage Label and a Marking go with the block their back is on, and hold nothing else to them, on a contraption that takes either along.
            com.simibubi.create.api.contraption.BlockMovementChecks.registerAttachedCheck((state, level, pos, side) ->
                    !state.is(ModBlocks.STORAGE_LABEL.get()) && !state.is(ModBlocks.MARKING.get()) ? com.simibubi.create.api.contraption.BlockMovementChecks.CheckResult.PASS
                            : com.simibubi.create.api.contraption.BlockMovementChecks.CheckResult.of(side == state.getValue(com.voidreclaimer.fabricator.StorageLabelBlock.FACING).getOpposite()));
            // A Suit Rack's two halves ride together, glued or not, as a door's do.
            com.simibubi.create.api.contraption.BlockMovementChecks.registerAttachedCheck((state, level, pos, side) ->
                    state.is(ModBlocks.SUIT_RACK.get()) && com.voidreclaimer.hull.SuitRackBlock.holdsTo(state, side) ? com.simibubi.create.api.contraption.BlockMovementChecks.CheckResult.SUCCESS
                            : com.simibubi.create.api.contraption.BlockMovementChecks.CheckResult.PASS);
        });
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(com.voidreclaimer.api.dust.DustSources.BLOCK, com.voidreclaimer.registry.ModBlockEntities.DUST_TANK.get(),
                (entity, side) -> entity.dustSource());
        // Dust as a fluid both ways (the owner's answer of 2026-12-21, row n1221c-dust-fluid-blocks); the tank keeps saving dust.
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.AIR_VENT.get(), (entity, side) -> entity.handler(side));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.STRAPPED_FUEL_TANK.get(), (entity, side) -> entity.handler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.DUST_TANK.get(),
                (entity, side) -> new com.voidreclaimer.dust.DustFluidHandler(entity.dustSource(), com.voidreclaimer.dust.DustTankBlockEntity.capacity(), true));
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> new com.voidreclaimer.dust.DustBucketItem.Container(stack),
                com.voidreclaimer.registry.ModItems.DUST_BUCKET.get());
        // In only, and at once into the held vessel's own tanks (station/DockFill). A collar takes a pipe at its box, the one block Create looks at.
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.DOCKING_CLAMP.get(), (entity, side) -> entity.fluids());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.DOCKING_COLLAR.get(), (entity, side) -> entity.fluids());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.HANGAR_CRADLE.get(), (entity, side) -> entity.fluids());
        // Power the same way (station/DockCharge).
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.DOCKING_CLAMP.get(), (entity, side) -> entity.energy(side));
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.DOCKING_COLLAR.get(), (entity, side) -> entity.energy(side));
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.HANGAR_CRADLE.get(), (entity, side) -> entity.energy(side));
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.STATION_ANCHOR.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.VESSEL_SENSOR.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.MAG_CLAMP.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.PROBE_LAUNCHER.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.PROBE_LAUNCHER.get(),
                (entity, side) -> new net.neoforged.neoforge.items.wrapper.CombinedInvWrapper(entity.payload(), entity.casings()));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.RELIC_LOCKER.get(),
                (entity, side) -> new net.neoforged.neoforge.items.wrapper.InvWrapper(entity));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.STOWAGE.get(),
                (entity, side) -> new net.neoforged.neoforge.items.wrapper.InvWrapper(entity));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.DATA_MONOLITH.get(),
                (entity, side) -> entity.output());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.DATA_MONOLITH.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.SHIELD_PYLON.get(),
                (entity, side) -> entity.input());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.SHIELD_PYLON.get(),
                (entity, side) -> entity.slurry());
        // No fluid handler on a stone: Create's pump only looks for one at a block entity, so a pipe has to reach the pylon's own block, down a tunnel.
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, entity, side) -> {
            var pylon = com.voidreclaimer.shield.Pylons.at(level, pos);
            return pylon == null ? null : pylon.input();
        }, ModBlocks.PYLON_STONE.get());
        // The Monolith's own block ends up buried in its base, so any stone of its shape stands in for it.
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, entity, side) -> {
            var monolith = com.voidreclaimer.monolith.Monoliths.at(level, pos);
            return monolith == null ? null : monolith.output();
        }, ModBlocks.MONOLITH_STONE.get());
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, entity, side) -> {
            var monolith = com.voidreclaimer.monolith.Monoliths.at(level, pos);
            return monolith == null ? null : monolith.energy();
        }, ModBlocks.MONOLITH_STONE.get());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.SPIRE.get(),
                (entity, side) -> entity.fluids());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.SPIRE.get(),
                (entity, side) -> entity.items());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.ELECTROLYZER.get(),
                (entity, side) -> entity.fluids());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.GREENHOUSE.get(),
                (entity, side) -> entity.fluids());
        var press = com.voidreclaimer.registry.ModBlockEntities.POWERED_PRESS.get();
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, press, (entity, side) -> entity.items());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, press, (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, press, (entity, side) -> entity.fluids());
        var recycler = com.voidreclaimer.registry.ModBlockEntities.RECYCLER.get();
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, recycler, (entity, side) -> entity.items());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, recycler, (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, recycler, (entity, side) -> entity.fluids());
        // No DustSources.BLOCK for either: a drone told by hand would take it for a Dust Tank to bring dust to, never a place to fetch from or bring items to.
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.SPINNER.get(),
                (entity, side) -> entity.items());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.CLOUD_SIPHON.get(),
                (entity, side) -> entity.items());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.CLOUD_SIPHON.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.CHEMICAL_THRUSTER.get(),
                (entity, side) -> entity.fluids());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.BIO_ENGINE.get(),
                (entity, side) -> entity.fluids());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.ION_THRUSTER.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.RCS_THRUSTER.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.GYROSCOPE.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.HELM.get(),
                (entity, side) -> entity.power());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.BUNK.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.RELAY.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.GRAVITY_GENERATOR.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.ARTIFICIAL_MASS.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.SHIP_LIGHT.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.WIRED_PLATE.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.HULL_BATTERY.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.JUMP_DRIVE.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.MATTER_EXTRACTOR.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.MATTER_EXTRACTOR.get(),
                (entity, side) -> entity.items());
        event.registerBlockEntity(com.voidreclaimer.api.dust.DustSources.BLOCK, com.voidreclaimer.registry.ModBlockEntities.MATTER_EXTRACTOR.get(),
                (entity, side) -> entity.dustSource());
        // Out only (the same answer): its dust can be pumped away, and nothing pumped in.
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.MATTER_EXTRACTOR.get(),
                (entity, side) -> new com.voidreclaimer.dust.DustFluidHandler(entity.dustSource(), com.voidreclaimer.dust.DustTankBlockEntity.capacity(), false));
        for (var end : java.util.List.of(com.voidreclaimer.registry.ModBlockEntities.CARGO_RAILGUN.get(), com.voidreclaimer.registry.ModBlockEntities.RAILGUN_CATCHER.get())) {
            event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, end, (entity, side) -> entity.energy());
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, end, (entity, side) -> entity.items());
        }
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.CHARGING_PAD.get(),
                (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.BLUEPRINT_PRINTER.get(), (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.HEATER.get(), (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.SOLAR_PANEL.get(), (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.SOLAR_WING.get(), (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.SWARM_DISH.get(), (entity, side) -> entity.energy());
        // Forge Energy into a Shield Pylon carries part of its stress (swarm-shield-power).
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.SHIELD_PYLON.get(), (entity, side) -> entity.swarmInput());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.HEATER.get(), (entity, side) -> entity.fuel());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.FABRICATOR.get(), (entity, side) -> entity.takeOnly());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.FABRICATOR.get(), (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.voidreclaimer.registry.ModBlockEntities.REPAIR_BAY.get(), (entity, side) -> entity.energy());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.PAYLOAD_CHAMBER.get(),
                (entity, side) -> entity.items());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.LAUNCH_CONTROLLER.get(),
                (entity, side) -> entity.items());
        // The pad passes payloads on to its controller (n1123d-controller-belt-input): its own blocks, and the ring's while a complex
        // is assembled round them. The ring is whatever #void_reclaimer:launch_frame names, a pack's blocks too, and tags are not
        // loaded yet here, so every block is asked: LaunchComplex.intake reads the tag first and says no at once for any block
        // that is no frame, and for a frame block on no assembled pad. A block with a handler of its own keeps it when that
        // was registered first.
        for (net.minecraft.world.level.block.Block block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            event.registerBlock(Capabilities.ItemHandler.BLOCK,
                    (level, pos, state, entity, side) -> com.voidreclaimer.launch.LaunchComplex.intake(level, pos, state), block);
        }
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.STEAM_TURBINE.get(), (entity, side) -> entity.insertOnly());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.STATION_ANCHOR.get(), (entity, side) -> entity.chest());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, com.voidreclaimer.registry.ModBlockEntities.STATION_CORE.get(),
                (entity, side) -> entity.chest());
    }
}
