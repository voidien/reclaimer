package com.voidreclaimer.registry;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.core.BackupCoreBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, VoidReclaimer.MOD_ID);

    public static final Supplier<BlockEntityType<BackupCoreBlockEntity>> BACKUP_CORE = BLOCK_ENTITIES.register("backup_core",
            () -> BlockEntityType.Builder.of(BackupCoreBlockEntity::new, ModBlocks.BACKUP_CORE.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.display.HoloProjectorBlockEntity>> HOLO_PROJECTOR = BLOCK_ENTITIES.register("holo_projector",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.display.HoloProjectorBlockEntity::new, ModBlocks.HOLO_PROJECTOR.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.machine.ElectrolyzerBlockEntity>> ELECTROLYZER = BLOCK_ENTITIES.register("electrolyzer",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.machine.ElectrolyzerBlockEntity::new, ModBlocks.ELECTROLYZER.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.machine.SpinnerBlockEntity>> SPINNER = BLOCK_ENTITIES.register("spinner",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.machine.SpinnerBlockEntity::new, ModBlocks.SPINNER.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.machine.CloudSiphonBlockEntity>> CLOUD_SIPHON = BLOCK_ENTITIES.register("cloud_siphon",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.machine.CloudSiphonBlockEntity::new, ModBlocks.CLOUD_SIPHON.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.machine.MassDriverBaseBlockEntity>> MASS_DRIVER_BASE = BLOCK_ENTITIES.register("kinetic_drive_base",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.machine.MassDriverBaseBlockEntity::new, ModBlocks.KINETIC_DRIVE_BASE.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.machine.PayloadChamberBlockEntity>> PAYLOAD_CHAMBER = BLOCK_ENTITIES.register("payload_chamber",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.machine.PayloadChamberBlockEntity::new, ModBlocks.PAYLOAD_CHAMBER.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.launch.LaunchControllerBlockEntity>> LAUNCH_CONTROLLER = BLOCK_ENTITIES.register("launch_controller",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.launch.LaunchControllerBlockEntity::new, ModBlocks.LAUNCH_CONTROLLER.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.machine.QuantumReceiverBlockEntity>> QUANTUM_RECEIVER = BLOCK_ENTITIES.register("quantum_receiver",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.machine.QuantumReceiverBlockEntity::new, ModBlocks.QUANTUM_RECEIVER.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.machine.SolarTrackerBlockEntity>> SOLAR_TRACKER = BLOCK_ENTITIES.register("solar_tracker",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.machine.SolarTrackerBlockEntity::new, ModBlocks.SOLAR_TRACKER.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.machine.SolarWingBlockEntity>> SOLAR_WING = BLOCK_ENTITIES.register("folded_solar_wing",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.machine.SolarWingBlockEntity::new, ModBlocks.SOLAR_WING.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.machine.SolarPanelBlockEntity>> SOLAR_PANEL = BLOCK_ENTITIES.register("solar_panel",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.machine.SolarPanelBlockEntity::new, ModBlocks.SOLAR_PANEL.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.dyson.SwarmDishBlockEntity>> SWARM_DISH = BLOCK_ENTITIES.register("swarm_dish",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.dyson.SwarmDishBlockEntity::new, ModBlocks.SWARM_DISH.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.machine.press.PoweredPressBlockEntity>> POWERED_PRESS = BLOCK_ENTITIES.register("powered_press",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.machine.press.PoweredPressBlockEntity::new, ModBlocks.POWERED_PRESS.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.recycler.RecyclerBlockEntity>> RECYCLER = BLOCK_ENTITIES.register("recycler",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.recycler.RecyclerBlockEntity::new, ModBlocks.RECYCLER.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.machine.GreenhouseBlockEntity>> GREENHOUSE = BLOCK_ENTITIES.register("greenhouse",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.machine.GreenhouseBlockEntity::new, ModBlocks.GREENHOUSE.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.machine.SteamTurbineBlockEntity>> STEAM_TURBINE = BLOCK_ENTITIES.register("steam_turbine",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.machine.SteamTurbineBlockEntity::new, ModBlocks.STEAM_TURBINE.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.machine.SolarTrackerMk2BlockEntity>> SOLAR_TRACKER_MK2 = BLOCK_ENTITIES.register("solar_tracker_mk2",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.machine.SolarTrackerMk2BlockEntity::new, ModBlocks.SOLAR_TRACKER_MK2.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.terraform.SpireBlockEntity>> SPIRE = BLOCK_ENTITIES.register("terraforming_spire",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.terraform.SpireBlockEntity::new, ModBlocks.TERRAFORMING_SPIRE.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.ship.ChemicalThrusterBlockEntity>> CHEMICAL_THRUSTER = BLOCK_ENTITIES.register("chemical_thruster",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.ship.ChemicalThrusterBlockEntity::new, ModBlocks.CHEMICAL_THRUSTER.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.ship.IonThrusterBlockEntity>> ION_THRUSTER = BLOCK_ENTITIES.register("ion_thruster",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.ship.IonThrusterBlockEntity::new, ModBlocks.ION_THRUSTER.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.ship.GyroscopeBlockEntity>> GYROSCOPE = BLOCK_ENTITIES.register("gyroscope",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.ship.GyroscopeBlockEntity::new, ModBlocks.GYROSCOPE.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.ship.BioEngineBlockEntity>> BIO_ENGINE = BLOCK_ENTITIES.register("bio_engine",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.ship.BioEngineBlockEntity::new, ModBlocks.BIO_ENGINE.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.ship.AirshipPropellerBlockEntity>> AIRSHIP_PROPELLER = BLOCK_ENTITIES.register("airship_propeller",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.ship.AirshipPropellerBlockEntity::new, ModBlocks.AIRSHIP_PROPELLER.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.ship.RcsThrusterBlockEntity>> RCS_THRUSTER = BLOCK_ENTITIES.register("rcs_thruster",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.ship.RcsThrusterBlockEntity::new, ModBlocks.RCS_THRUSTER.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.ship.HelmBlockEntity>> HELM = BLOCK_ENTITIES.register("helm",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.ship.HelmBlockEntity::new, ModBlocks.HELM.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.station.StationCoreBlockEntity>> STATION_CORE = BLOCK_ENTITIES.register("station_core",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.station.StationCoreBlockEntity::new, ModBlocks.STATION_CORE.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.station.StationAnchorBlockEntity>> STATION_ANCHOR = BLOCK_ENTITIES.register("station_anchor",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.station.StationAnchorBlockEntity::new, ModBlocks.STATION_ANCHOR.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.station.RepairBayBlockEntity>> REPAIR_BAY = BLOCK_ENTITIES.register("repair_bay",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.station.RepairBayBlockEntity::new, ModBlocks.REPAIR_BAY.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.station.DockingCollarBlockEntity>> DOCKING_COLLAR = BLOCK_ENTITIES.register("docking_collar",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.station.DockingCollarBlockEntity::new, ModBlocks.TUBES.get("docking_collar").get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.station.DockingClampBlockEntity>> DOCKING_CLAMP = BLOCK_ENTITIES.register("docking_clamp",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.station.DockingClampBlockEntity::new, ModBlocks.DOCKING_CLAMP.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.station.HangarCradleBlockEntity>> HANGAR_CRADLE = BLOCK_ENTITIES.register("hangar_cradle",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.station.HangarCradleBlockEntity::new, ModBlocks.HANGAR_CRADLE.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.asteroid.AsteroidTugBlockEntity>> ASTEROID_TUG = BLOCK_ENTITIES.register("asteroid_tug",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.asteroid.AsteroidTugBlockEntity::new, ModBlocks.ASTEROID_TUG.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.ship.MagClampBlockEntity>> MAG_CLAMP = BLOCK_ENTITIES.register("mag_clamp",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.ship.MagClampBlockEntity::new, ModBlocks.MAG_CLAMP.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.ship.CrewStationBlockEntity>> CREW_STATION = BLOCK_ENTITIES.register("crew_station",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.ship.CrewStationBlockEntity::new, ModBlocks.CREW_STATION.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.link.UplinkSeatBlockEntity>> UPLINK_SEAT = BLOCK_ENTITIES.register("uplink_seat",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.link.UplinkSeatBlockEntity::new, ModBlocks.UPLINK_SEAT.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.SlidingHatchBlockEntity>> SLIDING_HATCH = BLOCK_ENTITIES.register("sliding_hatch",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.SlidingHatchBlockEntity::new, ModBlocks.SLIDING_HATCH.get(), ModBlocks.BLAST_DOOR.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.HangarDoorBlockEntity>> HANGAR_DOOR = BLOCK_ENTITIES.register("hangar_door",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.HangarDoorBlockEntity::new, ModBlocks.HANGAR_DOOR.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.AirlockPanelBlockEntity>> AIRLOCK_PANEL = BLOCK_ENTITIES.register("airlock_panel",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.AirlockPanelBlockEntity::new, ModBlocks.AIRLOCK_PANEL.get()).build(null));
    /** An Air Vent and its share of its room's air. */
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.air.AirVentBlockEntity>> AIR_VENT = BLOCK_ENTITIES.register("air_vent",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.air.AirVentBlockEntity::new, ModBlocks.AIR_VENT.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.AlarmPanelBlockEntity>> ALARM_PANEL = BLOCK_ENTITIES.register("alarm_panel",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.AlarmPanelBlockEntity::new, ModBlocks.ALARM_PANEL.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.HullLinkBlockEntity>> HULL_LINK = BLOCK_ENTITIES.register("hull_link",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.HullLinkBlockEntity::new, ModBlocks.HULL_LINK.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.IrisHatchBlockEntity>> IRIS_HATCH = BLOCK_ENTITIES.register("iris_hatch",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.IrisHatchBlockEntity::new, ModBlocks.IRIS_HATCH.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.ShipLightBlockEntity>> SHIP_LIGHT = BLOCK_ENTITIES.register("ship_light",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.ShipLightBlockEntity::new, ModBlocks.HULL_LAMP.get(), ModBlocks.HULL_LAMP_SHAPED.get(), ModBlocks.LIGHT_STRIP.get(), ModBlocks.NAV_LIGHT.get(), ModBlocks.ALARM_LIGHT.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.fabricator.StorageLabelBlockEntity>> STORAGE_LABEL = BLOCK_ENTITIES.register("storage_label",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.fabricator.StorageLabelBlockEntity::new, ModBlocks.STORAGE_LABEL.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.shipcam.HullCameraBlockEntity>> HULL_CAMERA = BLOCK_ENTITIES.register("hull_camera",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.shipcam.HullCameraBlockEntity::new, ModBlocks.HULL_CAMERA.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.ship.identity.RegistryPlateBlockEntity>> REGISTRY_PLATE = BLOCK_ENTITIES.register("registry_plate",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.ship.identity.RegistryPlateBlockEntity::new, ModBlocks.REGISTRY_PLATE.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.shipcam.VideoScreenBlockEntity>> VIDEO_SCREEN = BLOCK_ENTITIES.register("video_screen",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.shipcam.VideoScreenBlockEntity::new, ModBlocks.VIDEO_SCREEN.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.WiredPlateBlockEntity>> WIRED_PLATE = BLOCK_ENTITIES.register("wired_plate",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.WiredPlateBlockEntity::new, ModBlocks.WIRED_HULL_PLATE.get(), ModBlocks.WIRED_HULL_PLATE_SHAPED.get(), ModBlocks.WIRED_CONDUIT.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.CarvedBlockEntity>> CARVED_BLOCK = BLOCK_ENTITIES.register("carved_block",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.CarvedBlockEntity::new, ModBlocks.CARVED_BLOCK.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.DomeBlockEntity>> DOME_GLASS = BLOCK_ENTITIES.register("dome_glass",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.DomeBlockEntity::new, ModBlocks.DOME_GLASS.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.MarkingBlockEntity>> MARKING = BLOCK_ENTITIES.register("marking",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.MarkingBlockEntity::new, ModBlocks.MARKING.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.StenciledPlateBlockEntity>> STENCILED_PLATE = BLOCK_ENTITIES.register("stenciled_plate",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.StenciledPlateBlockEntity::new, ModBlocks.HULL.values().stream()
                    .map(set -> set.stenciled().get()).toArray(net.minecraft.world.level.block.Block[]::new)).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.CoverFrameBlockEntity>> COVER_FRAME = BLOCK_ENTITIES.register("cover_frame",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.CoverFrameBlockEntity::new, ModBlocks.COVER_FRAMES.values().stream()
                    .flatMap(set -> java.util.stream.Stream.of(set.block().get(), set.shaped().get())).toArray(net.minecraft.world.level.block.Block[]::new)).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.EngineBellBlockEntity>> ENGINE_BELL = BLOCK_ENTITIES.register("engine_bell",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.EngineBellBlockEntity::new, ModBlocks.ENGINE_BELL.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.StrappedTankBlockEntity>> STRAPPED_FUEL_TANK = BLOCK_ENTITIES.register("strapped_fuel_tank",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.StrappedTankBlockEntity::new, ModBlocks.STRAPPED_FUEL_TANK.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.HullBatteryBlockEntity>> HULL_BATTERY = BLOCK_ENTITIES.register("hull_battery",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.HullBatteryBlockEntity::new, ModBlocks.HULL_BATTERY.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.ship.jump.JumpDriveBlockEntity>> JUMP_DRIVE = BLOCK_ENTITIES.register("jump_drive",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.ship.jump.JumpDriveBlockEntity::new, ModBlocks.JUMP_DRIVE.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.blackhole.MatterExtractorBlockEntity>> MATTER_EXTRACTOR = BLOCK_ENTITIES.register("matter_extractor",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.blackhole.MatterExtractorBlockEntity::new, ModBlocks.MATTER_EXTRACTOR.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.asteroid.DenseCoreBlockEntity>> DENSE_CORE = BLOCK_ENTITIES.register("dense_core",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.asteroid.DenseCoreBlockEntity::new, ModBlocks.DENSE_CORE.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.station.GravityGeneratorBlockEntity>> GRAVITY_GENERATOR = BLOCK_ENTITIES.register("gravity_generator",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.station.GravityGeneratorBlockEntity::new, ModBlocks.GRAVITY_GENERATOR.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.station.ArtificialMassBlockEntity>> ARTIFICIAL_MASS = BLOCK_ENTITIES.register("artificial_mass",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.station.ArtificialMassBlockEntity::new, ModBlocks.ARTIFICIAL_MASS.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.link.RelayBlockEntity>> RELAY = BLOCK_ENTITIES.register("relay",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.link.RelayBlockEntity::new, ModBlocks.RELAY.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.station.VesselSensorBlockEntity>> VESSEL_SENSOR = BLOCK_ENTITIES.register("vessel_sensor",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.station.VesselSensorBlockEntity::new, ModBlocks.VESSEL_SENSOR.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.machine.HeaterBlockEntity>> HEATER = BLOCK_ENTITIES.register("heater",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.machine.HeaterBlockEntity::new, ModBlocks.HEATER.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.fabricator.FabricatorBlockEntity>> FABRICATOR = BLOCK_ENTITIES.register("fabricator",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.fabricator.FabricatorBlockEntity::new, ModBlocks.FABRICATOR.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.dust.DustTankBlockEntity>> DUST_TANK = BLOCK_ENTITIES.register("dust_tank",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.dust.DustTankBlockEntity::new, ModBlocks.DUST_TANK.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.blueprint.BlueprintPrinterBlockEntity>> BLUEPRINT_PRINTER = BLOCK_ENTITIES.register("blueprint_printer",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.blueprint.BlueprintPrinterBlockEntity::new, ModBlocks.BLUEPRINT_PRINTER.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.helper.ChargingPadBlockEntity>> CHARGING_PAD = BLOCK_ENTITIES.register("charging_pad",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.helper.ChargingPadBlockEntity::new, ModBlocks.CHARGING_PAD.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.railgun.CargoRailgunBlockEntity>> CARGO_RAILGUN = BLOCK_ENTITIES.register("cargo_railgun",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.railgun.CargoRailgunBlockEntity::new, ModBlocks.CARGO_RAILGUN.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.railgun.RailgunCatcherBlockEntity>> RAILGUN_CATCHER = BLOCK_ENTITIES.register("railgun_catcher",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.railgun.RailgunCatcherBlockEntity::new, ModBlocks.RAILGUN_CATCHER.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.probe.ProbeLauncherBlockEntity>> PROBE_LAUNCHER = BLOCK_ENTITIES.register("probe_launcher",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.probe.ProbeLauncherBlockEntity::new, ModBlocks.PROBE_LAUNCHER.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.relic.RelicLockerBlockEntity>> RELIC_LOCKER = BLOCK_ENTITIES.register("relic_locker",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.relic.RelicLockerBlockEntity::new, ModBlocks.RELIC_LOCKER.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.relic.WreckDoorBlockEntity>> WRECK_DOOR = BLOCK_ENTITIES.register("wreck_door",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.relic.WreckDoorBlockEntity::new, ModBlocks.WRECK_DOOR.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.relic.RelicCoreBlockEntity>> RELIC_CORE = BLOCK_ENTITIES.register("relic_core",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.relic.RelicCoreBlockEntity::new, ModBlocks.RELIC_CORE.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.monolith.MonolithBlockEntity>> DATA_MONOLITH = BLOCK_ENTITIES.register("data_monolith",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.monolith.MonolithBlockEntity::new, ModBlocks.DATA_MONOLITH.get()).build(null));

    public static final Supplier<BlockEntityType<com.voidreclaimer.shield.PylonBlockEntity>> SHIELD_PYLON = BLOCK_ENTITIES.register("shield_pylon",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.shield.PylonBlockEntity::new, ModBlocks.SHIELD_PYLON.get()).build(null));
    /** Which kind of dust a poured pool is. */
    public static final Supplier<BlockEntityType<com.voidreclaimer.dust.DustPoolBlockEntity>> DUST_POOL = BLOCK_ENTITIES.register("dust",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.dust.DustPoolBlockEntity::new, ModBlocks.DUST_POOL.get()).build(null));
    /** What an Intake scooped at its last look. */
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.IntakeBlockEntity>> INTAKE = BLOCK_ENTITIES.register("intake",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.IntakeBlockEntity::new, ModBlocks.INTAKE.get()).build(null));
    /** The item on a table. */
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.ShelfBlockEntity>> SHELF = BLOCK_ENTITIES.register("shelf",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.ShelfBlockEntity::new, ModBlocks.WALL_SHELF.get(), ModBlocks.TOOL_HOOKS.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.TableBlockEntity>> TABLE = BLOCK_ENTITIES.register("table",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.TableBlockEntity::new, ModBlocks.TABLE.get()).build(null));
    /** What a Crew Locker, a Medicine Cabinet, a Parts Shelf or a Cargo Crate holds. */
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.StowageBlockEntity>> STOWAGE = BLOCK_ENTITIES.register("stowage",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.StowageBlockEntity::new, ModBlocks.CREW_LOCKER.get(), ModBlocks.MEDICINE_CABINET.get(),
                    ModBlocks.PARTS_SHELF.get(), ModBlocks.CARGO_CRATE.get()).build(null));
    /** Of both halves: the head does the work. */
    public static final Supplier<BlockEntityType<com.voidreclaimer.ship.BunkBlockEntity>> BUNK = BLOCK_ENTITIES.register("bunk",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.ship.BunkBlockEntity::new, ModBlocks.BUNK.get()).build(null));
    /** Of a rack's lower half: the upper one has none. */
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.SuitRackBlockEntity>> SUIT_RACK = BLOCK_ENTITIES.register("suit_rack",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.SuitRackBlockEntity::new, ModBlocks.SUIT_RACK.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.shipcam.WallScreenBlockEntity>> WALL_SCREEN = BLOCK_ENTITIES.register("wall_screen",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.shipcam.WallScreenBlockEntity::new, ModBlocks.WALL_SCREEN.get()).build(null));
    public static final Supplier<BlockEntityType<com.voidreclaimer.hull.FloatingClutterBlockEntity>> FLOATING_CLUTTER = BLOCK_ENTITIES.register("floating_clutter",
            () -> BlockEntityType.Builder.of(com.voidreclaimer.hull.FloatingClutterBlockEntity::new, ModBlocks.FLOATING_CLUTTER.get()).build(null));

    private ModBlockEntities() {}
}
