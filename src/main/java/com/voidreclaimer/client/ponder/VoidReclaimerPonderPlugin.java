package com.voidreclaimer.client.ponder;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModBlocks;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

/** Our Ponder scenes: hold W over an item to watch how it is used. A scene's words are in the lang provider, under {@code void_reclaimer.ponder}. */
public final class VoidReclaimerPonderPlugin implements PonderPlugin {
    @Override
    public String getModId() {
        return VoidReclaimer.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.addStoryBoard(ModBlocks.ELECTROLYZER.getId(), "electrolyzer", MachineScenes::electrolyzer);
        helper.addStoryBoard(ModBlocks.SPINNER.getId(), "spinner", MachineScenes::spinner);
        helper.addStoryBoard(ModBlocks.CLOUD_SIPHON.getId(), "cloud_siphon", MachineScenes::cloudSiphon);
        helper.addStoryBoard(ModBlocks.CHEMICAL_THRUSTER.getId(), "chemical_thruster", MachineScenes::chemicalThruster);
        helper.addStoryBoard(ModBlocks.HEATER.getId(), "heater", MachineScenes::heater);
        helper.addStoryBoard(ModBlocks.HEATER.getId(), "fan_line", MachineScenes::fanLine);
        helper.addStoryBoard(ModBlocks.SOLAR_TRACKER.getId(), "solar_tracker", MachineScenes::solarTracker);
        // One scene for both ends of the problem: a tracker that turns one way, and the wheels that need opposite ways.
        helper.addStoryBoard(ModBlocks.SOLAR_TRACKER.getId(), "crusher_line", MachineScenes::crusherLine);
        helper.addStoryBoard(com.simibubi.create.AllBlocks.CRUSHING_WHEEL.getId(), "crusher_line", MachineScenes::crusherLine);
        helper.addStoryBoard(ModBlocks.SOLAR_TRACKER_MK2.getId(), "solar_tracker_mk2", MachineScenes::solarTrackerMk2);
        // The cast of a Quartz Wafer (the owner's answer of 2026-11-26, t1126b-cast-scene): on the mould, the wafer and the Spout that casts it.
        helper.addStoryBoard(com.voidreclaimer.registry.ModMaterials.WAFER_MOULD.getId(), "wafer_cast", MachineScenes::waferCast);
        helper.addStoryBoard(com.voidreclaimer.registry.ModMaterials.QUARTZ_WAFER.getId(), "wafer_cast", MachineScenes::waferCast);
        helper.addStoryBoard(com.simibubi.create.AllBlocks.SPOUT.getId(), "wafer_cast", MachineScenes::waferCast);
        helper.addStoryBoard(ModBlocks.QUANTUM_RECEIVER.getId(), "quantum_receiver", MachineScenes::quantumReceiver);
        helper.addStoryBoard(ModBlocks.PROBE_LAUNCHER.getId(), "probe_launcher", MachineScenes::probeLauncher);
        helper.addStoryBoard(ModBlocks.RELAY.getId(), "relay", MachineScenes::relay);
        helper.addStoryBoard(ModBlocks.CHARGING_PAD.getId(), "charging_pad", MachineScenes::chargingPad);
        helper.addStoryBoard(ModBlocks.SOLAR_PANEL.getId(), "solar_panel", MachineScenes::solarPanel);
        helper.addStoryBoard(ModBlocks.SWARM_DISH.getId(), "swarm_dish", MachineScenes::swarmDish);
        helper.addStoryBoard(com.voidreclaimer.registry.ModItems.HELPER_DRONE.getId(), "helper_drone", MachineScenes::helperDrone);
        helper.addStoryBoard(ModBlocks.BACKUP_CORE.getId(), "backup_core", MachineScenes::backupCore);
        helper.addStoryBoard(ModBlocks.STEAM_TURBINE.getId(), "steam_turbine", MachineScenes::steamTurbine);
        helper.addStoryBoard(ModBlocks.UPLINK_SEAT.getId(), "uplink_seat", MachineScenes::uplinkSeat);
        // One scene for both ends: each is half of how the other works.
        helper.addStoryBoard(ModBlocks.CARGO_RAILGUN.getId(), "cargo_railgun", MachineScenes::cargoRailgun);
        helper.addStoryBoard(ModBlocks.RAILGUN_CATCHER.getId(), "cargo_railgun", MachineScenes::cargoRailgun);
        // One scene for the three ship parts on Forge Energy: what tells them apart is the point.
        helper.addStoryBoard(ModBlocks.ION_THRUSTER.getId(), "ship_parts", MachineScenes::shipParts);
        helper.addStoryBoard(ModBlocks.RCS_THRUSTER.getId(), "ship_parts", MachineScenes::shipParts);
        helper.addStoryBoard(ModBlocks.GYROSCOPE.getId(), "ship_parts", MachineScenes::shipParts);
        helper.addStoryBoard(ModBlocks.BIO_ENGINE.getId(), "bio_engine", MachineScenes::bioEngine);
        helper.addStoryBoard(ModBlocks.ARTIFICIAL_MASS.getId(), "artificial_mass", MachineScenes::artificialMass);
        helper.addStoryBoard(ModBlocks.AIRSHIP_PROPELLER.getId(), "airship_propeller", MachineScenes::airshipPropeller);
        // Basin mixing on the heated mixer rig, with our Heater under it, for the parts mixed that way.
        for (var part : java.util.List.of(com.voidreclaimer.registry.ModMaterials.CARBON_PASTE, com.voidreclaimer.registry.ModMaterials.SILICON_CARBIDE_SLURRY,
                com.voidreclaimer.registry.ModMaterials.DOPED_SILICON_INGOT)) {
            helper.addStoryBoard(part.getId(), "heater", MachineScenes::mixing);
        }
        // The assembly rig, which AssemblyRigGameTests runs for every Sequenced Assembly recipe of ours, for the parts it makes.
        for (var part : java.util.List.of(com.voidreclaimer.registry.ModMaterials.ZERO_G_PRECISION_FRAME, com.voidreclaimer.registry.ModMaterials.ATMOSPHERIC_CATALYST_CORE,
                com.voidreclaimer.registry.ModMaterials.DYSON_SHELL_TRUSS_MODULE, com.voidreclaimer.registry.ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD,
                com.voidreclaimer.registry.ModMaterials.HIGH_OUTPUT_SOLAR_SAIL)) {
            helper.addStoryBoard(part.getId(), "assembly", MachineScenes::assembly);
        }
        // The one-pass line the showcase's exhibit builds for the frame, which factory_run_assembly runs.
        helper.addStoryBoard(com.voidreclaimer.registry.ModMaterials.ZERO_G_PRECISION_FRAME.getId(), "assembly_line", MachineScenes::assemblyLine);
        // The whole belt line from a sheet to a payload, as the 11-23 playtest built it (n1123d-payload-line-blueprint).
        helper.addStoryBoard(com.voidreclaimer.registry.ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD.getId(), "payload_line", MachineScenes::payloadLine);
        // What catches the items at a belt's end, on the two Create items a player holds when asking: the Andesite Funnel and the Mechanical Belt (n1127a-belt-end-catch).
        helper.addStoryBoard(com.simibubi.create.AllBlocks.ANDESITE_FUNNEL.getId(), "belt_end", MachineScenes::beltEnd);
        helper.addStoryBoard(com.simibubi.create.AllItems.BELT_CONNECTOR.getId(), "belt_end", MachineScenes::beltEnd);
        // The truss line on its own belt, Frames from a second, and one pipe to its three Spouts, as the playtest ran it (n1123j-truss-scene).
        helper.addStoryBoard(com.voidreclaimer.registry.ModMaterials.DYSON_SHELL_TRUSS_MODULE.getId(), "truss_line", MachineScenes::trussLine);
        helper.addStoryBoard(ModBlocks.SHIELD_PYLON.getId(), "shield_pylon", MachineScenes::shieldPylon);
        helper.addStoryBoard(ModBlocks.HULL_BATTERY.getId(), "hull_battery", MachineScenes::hullBattery);
        helper.addStoryBoard(ModBlocks.IRIS_HATCH.getId(), "iris_hatch", MachineScenes::irisHatch);
        helper.addStoryBoard(ModBlocks.SLIDING_HATCH.getId(), "sliding_hatch", MachineScenes::slidingHatch);
        helper.addStoryBoard(ModBlocks.FABRICATOR.getId(), "fabricator", MachineScenes::fabricator);
        helper.addStoryBoard(ModBlocks.HELM.getId(), "helm", MachineScenes::helm);
        helper.addStoryBoard(ModBlocks.ASTEROID_TUG.getId(), "asteroid_tug", MachineScenes::asteroidTug);
        helper.addStoryBoard(ModBlocks.STATION_ANCHOR.getId(), "station_anchor", MachineScenes::stationAnchor);
        helper.addStoryBoard(ModBlocks.TERRAFORMING_SPIRE.getId(), "terraforming_spire", MachineScenes::terraformingSpire);
        helper.addStoryBoard(ModBlocks.LAUNCH_CONTROLLER.getId(), "launch_controller", MachineScenes::launchController);
        // What turns a controller (the owner's row t1126d-launch-power-scene): on the controller, and on the Mk II that gives the power.
        helper.addStoryBoard(ModBlocks.LAUNCH_CONTROLLER.getId(), "launch_power", MachineScenes::launchPower);
        helper.addStoryBoard(ModBlocks.SOLAR_TRACKER_MK2.getId(), "launch_power", MachineScenes::launchPower);
        helper.addStoryBoard(ModBlocks.DATA_MONOLITH.getId(), "data_monolith", MachineScenes::dataMonolith);
        // One scene for a station and its clamp: a clamp only works on one.
        helper.addStoryBoard(ModBlocks.STATION_CORE.getId(), "station", MachineScenes::station);
        helper.addStoryBoard(ModBlocks.DOCKING_CLAMP.getId(), "station", MachineScenes::station);
        helper.addStoryBoard(ModBlocks.HANGAR_CRADLE.getId(), "hangar_cradle", MachineScenes::hangarCradle);
        // What crosses to a docked vessel, on each of the three that hold one.
        helper.addStoryBoard(ModBlocks.DOCKING_CLAMP.getId(), "dock_fill", MachineScenes::dockFill);
        helper.addStoryBoard(ModBlocks.TUBES.get("docking_collar").getId(), "dock_fill", MachineScenes::dockFill);
        helper.addStoryBoard(ModBlocks.HANGAR_CRADLE.getId(), "dock_fill", MachineScenes::dockFill);
        helper.addStoryBoard(ModBlocks.MAG_CLAMP.getId(), "mag_clamp", MachineScenes::magClamp);
        helper.addStoryBoard(ModBlocks.REPAIR_BAY.getId(), "repair_bay", MachineScenes::repairBay);
        helper.addStoryBoard(ModBlocks.REPAIR_BAY_FRAME.getId(), "repair_bay", MachineScenes::repairBay);
        helper.addStoryBoard(ModBlocks.JUMP_DRIVE.getId(), "jump_drive", MachineScenes::jumpDrive);
        helper.addStoryBoard(ModBlocks.MATTER_EXTRACTOR.getId(), "matter_extractor", MachineScenes::matterExtractor);
        helper.addStoryBoard(ModBlocks.GRAVITY_GENERATOR.getId(), "gravity_generator", MachineScenes::gravityGenerator);
        helper.addStoryBoard(ModBlocks.HOLO_PROJECTOR.getId(), "holo_projector", MachineScenes::holoProjector);
        // The ship cameras' three pieces in one scene (cam-help): each needs the others to show anything.
        helper.addStoryBoard(ModBlocks.HULL_CAMERA.getId(), "camera_feed", MachineScenes::cameraFeed);
        helper.addStoryBoard(ModBlocks.VIDEO_SCREEN.getId(), "camera_feed", MachineScenes::cameraFeed);
        helper.addStoryBoard(com.voidreclaimer.registry.ModItems.FEED_CARD.getId(), "camera_feed", MachineScenes::cameraFeed);
        helper.addStoryBoard(ModBlocks.BLUEPRINT_PRINTER.getId(), "blueprint_printer", MachineScenes::blueprintPrinter);
    }
}
