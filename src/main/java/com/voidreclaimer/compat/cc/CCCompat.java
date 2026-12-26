package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import java.util.List;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * CC: Tweaked integration (optional, like JEI). Every block of ours with state worth reading or an action worth taking
 * gets a generic peripheral here: a computer next to the block, or on a wired modem attached to it, can call its Lua
 * functions. Nothing in this package is loaded unless {@code computercraft} is installed: {@link #onCommonSetup} is the
 * only entry point and checks first, and the peripheral classes are only named inside {@link Sources}.
 */
public final class CCCompat {
    public static final String MOD_ID = "computercraft";

    private CCCompat() {}

    public static boolean isLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }

    /** Peripherals of plain blocks (no block entity), attached through CC's block capability. */
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        if (isLoaded()) {
            Sources.registerCapabilities(event);
        }
    }

    /**
     * Our turtle and pocket upgrade types, in CC's own registries of them ({@code computercraft/turtle_upgrade/*.json} and
     * {@code computercraft/pocket_upgrade/*.json} in our data name them).
     */
    public static void registerUpgradeTypes(RegisterEvent event) {
        if (isLoaded()) {
            Sources.registerUpgradeTypes(event);
        }
    }

    public static void onCommonSetup(FMLCommonSetupEvent event) {
        if (isLoaded()) {
            event.enqueueWork(Sources::register);
            com.voidreclaimer.display.HoloSceneTarget.Computers sides = new com.voidreclaimer.display.HoloSceneTarget.Computers() {
                @Override
                public java.util.Map<String, Object> sides(net.minecraft.server.MinecraftServer server, int id) {
                    return ComputerSides.of(server, id);
                }

                @Override
                public boolean sameBoot(int id, long boot) {
                    return ComputerBoots.sameBoot(id, boot);
                }
            };
            com.voidreclaimer.display.HoloSceneTarget.computers(sides);
            com.voidreclaimer.shipcam.ScreenDisplay.computers(sides);
        }
    }

    /** Kept apart so that the CC classes it names are only loaded when CC is present. */
    public static final class Sources {
        private Sources() {}

        /** Every generic source we register; tests check against it. */
        public static List<dan200.computercraft.api.lua.GenericSource> all() {
            return List.of(new MachinePeripheral(), new HullLinkPeripheral(), new AirVentPeripheral(), new StrappedTankPeripheral(), new DysonPeripheral(), new SpirePeripheral(), new ChargingPadPeripheral(), new HeaterPeripheral(), new FabricatorPeripheral(), new RailgunPeripheral(), new ProbeLauncherPeripheral(), new SpawnTravelPeripherals.BackupCore(), new ThrusterPeripheral(), new HelmPeripheral(), new StationPeripheral(), new StationAnchorPeripheral(), new DockingClampPeripheral(), new SolarWingPeripheral(), new HangarCradlePeripheral(), new RepairBayPeripheral(), new AsteroidTugPeripheral(), new MagClampPeripheral(), new UplinkSeatPeripheral(), new RelayPeripheral(), new GravityGeneratorPeripheral(), new ArtificialMassPeripheral(), new ShipLightPeripheral(), new AirlockPanelPeripheral(), new AlarmPanelPeripheral(), new HullCameraPeripheral(), new VideoScreenPeripheral(), new RegistryPlatePeripheral(), new WiredPlatePeripheral(), new HullBatteryPeripheral(), new CoverFramePeripheral(), new MarkingPeripheral(), new StenciledPlatePeripheral(), new CarvedBlockPeripheral(), new JumpDrivePeripheral(), new MonolithPeripheral(), new PylonPeripheral(), new HoloPeripheral(), new SolarTrackerPeripheral(), new SteamTurbinePeripheral(), new SolarPanelPeripheral(), new SwarmDishPeripheral(), new GreenhousePeripheral(), new PoweredPressPeripheral(), new RecyclerPeripheral(), new DustTankPeripheral(), new StorageLabelPeripheral(), new BlueprintPrinterPeripheral(), new MatterExtractorPeripheral(), new BlockLabelPeripheral(), new ControlSettingsPeripheral(), new CrewStationPeripheral(), new BunkPeripheral(), new TablePeripheral(), new IntakePeripheral(), new SuitRackPeripheral(), new ShelfPeripheral(), new WallScreenPeripheral());
        }

        static void registerCapabilities(RegisterCapabilitiesEvent event) {
            var capability = dan200.computercraft.api.peripheral.PeripheralCapability.get();
            event.registerBlock(capability, (level, pos, state, entity, side) -> new VesselSensorPeripheral(level, pos),
                    com.voidreclaimer.registry.ModBlocks.VESSEL_SENSOR.get());
            event.registerBlock(capability, (level, pos, state, entity, side) -> new SpawnTravelPeripherals.TetherAnchor(level, pos),
                    com.voidreclaimer.registry.ModBlocks.TETHER_ANCHOR.get());
            event.registerBlock(capability, (level, pos, state, entity, side) -> new SkySensorPeripheral(level, pos),
                    com.voidreclaimer.registry.ModBlocks.SKY_SENSOR.get());
            event.registerBlock(capability, (level, pos, state, entity, side) -> new StorageLinkCablePeripheral(level, pos),
                    com.voidreclaimer.registry.ModBlocks.STORAGE_LINK_CABLE.get());
            event.registerBlock(capability, (level, pos, state, entity, side) -> new SurveyScannerPeripheral(level, pos),
                    com.voidreclaimer.registry.ModBlocks.SURVEY_SCANNER.get());
            event.registerBlock(capability, (level, pos, state, entity, side) -> new SpawnTravelPeripherals.PortalFrame(level, pos),
                    com.voidreclaimer.registry.ModBlocks.PORTAL_FRAME.get());
            event.registerBlock(capability, (level, pos, state, entity, side) -> new DoorPeripheral(level, pos),
                    com.voidreclaimer.registry.ModBlocks.HULL_DOOR.get(), com.voidreclaimer.registry.ModBlocks.PRESSURE_DOOR.get(), com.voidreclaimer.registry.ModBlocks.HULL_HATCH.get());
            event.registerBlock(capability, (level, pos, state, entity, side) -> new WreckDoorPeripheral(level, pos),
                    com.voidreclaimer.registry.ModBlocks.WRECK_DOOR.get());
            event.registerBlock(capability, (level, pos, state, entity, side) -> new SlidingHatchPeripheral(level, pos),
                    com.voidreclaimer.registry.ModBlocks.SLIDING_HATCH.get(), com.voidreclaimer.registry.ModBlocks.BLAST_DOOR.get(),
                    com.voidreclaimer.registry.ModBlocks.HANGAR_DOOR.get());
            event.registerBlock(capability, (level, pos, state, entity, side) -> new IrisHatchPeripheral(level, pos),
                    com.voidreclaimer.registry.ModBlocks.IRIS_HATCH.get());
            // A data core and a log shard are disks to a disk drive (CC track, item 5): the logs the world has decoded of their kind, as files.
            event.registerItem(dan200.computercraft.api.media.MediaCapability.get(), (stack, context) -> ArchiveMedia.INSTANCE,
                    com.voidreclaimer.registry.ModItems.DATA_CORE.get(), com.voidreclaimer.registry.ModItems.DATA_SHARD.get());
            // A block with a registered Control Panel setting, for ControlSettingsPeripheral (control-cc-settings).
            ControlSettingsPeripheral.registerCapability(event);
        }

        static void registerUpgradeTypes(RegisterEvent event) {
            event.register(dan200.computercraft.api.turtle.ITurtleUpgrade.typeRegistry(), VoidReclaimer.id("ore_prospector"), () -> ProspectorTurtleUpgrade.TYPE);
            event.register(dan200.computercraft.api.turtle.ITurtleUpgrade.typeRegistry(), VoidReclaimer.id("fuelled_tool"), () -> FuelledToolUpgrade.TYPE);
            event.register(dan200.computercraft.api.turtle.ITurtleUpgrade.typeRegistry(), VoidReclaimer.id("salvage_tool"), () -> SalvageTurtleUpgrade.TYPE);
            event.register(dan200.computercraft.api.turtle.ITurtleUpgrade.typeRegistry(), VoidReclaimer.id("dust_collector"), () -> DustCollectorTurtleUpgrade.TYPE);
            event.register(dan200.computercraft.api.pocket.IPocketUpgrade.typeRegistry(), VoidReclaimer.id("cortex"), () -> CortexPocketUpgrade.TYPE);
        }

        static void register() {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(ListeningComputers.class);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(CCEventBridge.class);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(VesselSensorWatch.class);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(RelayModems.class);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(ComputerPlacers.class);
            dan200.computercraft.api.ForgeComputerCraftAPI.registerGenericCapability(ControlSettingsPeripheral.CAPABILITY);
            for (var source : all()) {
                dan200.computercraft.api.ComputerCraftAPI.registerGenericSource(source);
            }
            dan200.computercraft.api.ComputerCraftAPI.registerAPIFactory(ComputerBootWatch.factory());
            dan200.computercraft.api.ComputerCraftAPI.registerAPIFactory(DisplayApi.factory());
            dan200.computercraft.api.ComputerCraftAPI.registerAPIFactory(MarkingApi.factory());
            dan200.computercraft.api.ComputerCraftAPI.registerAPIFactory(SuitApi.factory());
            DisplayEvents.install();
            com.voidreclaimer.marks.ProgramHud.placers = ComputerPlacers::of;
            VoidReclaimer.LOGGER.info("CC: Tweaked found: registered {} peripheral sources", all().size());
        }
    }
}
