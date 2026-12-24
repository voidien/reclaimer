package com.voidreclaimer.registry;

import com.voidreclaimer.VoidReclaimer;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, VoidReclaimer.MOD_ID);

    public static final Supplier<CreativeModeTab> MAIN = CREATIVE_MODE_TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.void_reclaimer"))
            .icon(() -> ModItems.DUST_SENSOR.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(ModItems.DUST_SENSOR.get());
                output.accept(ModItems.SCAFFOLD.get());
                output.accept(ModItems.AIRSHIP_ENVELOPE.get());
                output.accept(ModItems.GONDOLA_HULL.get());
                output.accept(ModItems.AIRSHIP_PROPELLER.get());
                output.accept(ModItems.BIO_ENGINE.get());
                output.accept(ModItems.SALVAGE_TOOL.get());
                output.accept(ModItems.NANITE_SWARM.get());
                output.accept(ModItems.BODY_BLUEPRINT.get());
                output.accept(ModItems.VESSEL_SENSOR.get());
                output.accept(ModItems.TETHER_ANCHOR.get());
                output.accept(ModItems.SKY_SENSOR.get());
                output.accept(ModItems.SURVEY_SCANNER.get());
                output.accept(ModItems.BACKUP_CORE.get());
                // Sections, by chassis, then modules.
                for (var item : ModItems.ITEMS.getEntries()) {
                    if (item.get() instanceof com.voidreclaimer.body.part.SectionItem) {
                        output.accept(item.get());
                    }
                }
                output.accept(ModItems.CORE_MK1.get());
                output.accept(ModItems.CORE_MK2.get());
                output.accept(ModItems.CORE_MK3.get());
                output.accept(ModItems.CORE_MK4.get());
                output.accept(ModItems.SOLAR_CORE_MK1.get());
                output.accept(ModItems.SOLAR_CORE_MK2.get());
                output.accept(ModItems.SOLAR_CORE_MK3.get());
                output.accept(ModItems.SOLAR_CORE_MK4.get());
                output.accept(ModItems.HUD_LINK.get());
                output.accept(ModItems.HUD_LINK_MK2.get());
                output.accept(ModItems.THRUSTER_MK1.get());
                output.accept(ModItems.ION_DRIVE.get());
                output.accept(ModItems.LIGHT_ION_DRIVE.get());
                output.accept(ModItems.RCS_JETS.get());
                output.accept(ModItems.THRUSTER_MK2.get());
                output.accept(ModItems.STORAGE_MK1.get());
                output.accept(ModItems.STORAGE_MK2.get());
                output.accept(ModItems.DUST_COMPRESSOR_MK1.get());
                output.accept(ModItems.DUST_COMPRESSOR_MK2.get());
                output.accept(ModItems.DUST_COMPRESSOR_MK3.get());
                output.accept(ModItems.HULL_PLATING_MK1.get());
                output.accept(ModItems.HULL_PLATING_MK2.get());
                output.accept(ModItems.HULL_PLATING_MK3.get());
                output.accept(ModItems.AFTERBURNER.get());
                output.accept(ModItems.LANDING_MODULE.get());
                output.accept(ModItems.MAG_BOOTS.get());
                output.accept(ModItems.COMPACT_GYRO.get());
                output.accept(ModItems.UPLINK_MODULE.get());
                output.accept(ModItems.STORM_SCANNER.get());
                output.accept(ModItems.SIGNAL_MAPPER.get());
                output.accept(ModItems.WRECK_FINDER.get());
                output.accept(ModItems.ORE_PROSPECTOR.get());
                output.accept(ModItems.CORTEX.get());
                output.accept(ModItems.RELIC_SCANNER.get());
                output.accept(ModItems.RUNAWAY_THRUSTER.get());
                output.accept(ModItems.ARK_CELL.get());
                output.accept(ModItems.CARGO_HOLD.get());
                output.accept(ModItems.CUTTING_TORCH.get());
                output.accept(ModItems.MINDS_EYE.get());
                output.accept(ModItems.SWARM_UPLINK.get());
                output.accept(ModItems.SEED_VAULT.get());
                output.accept(ModItems.REPAIR_ARM.get());
                output.accept(ModItems.TRACTOR_BEAM.get());
                output.accept(ModItems.MINING_LASER.get());
                output.accept(ModItems.DEFLECTOR.get());
                output.accept(ModItems.GYRO_STABILISER.get());
                output.accept(ModItems.ION_SHIELDING.get());
                output.accept(ModItems.TOXIC_AIR_FILTER.get());
                output.accept(ModItems.ION_SHIELD_UPGRADE.get());
                output.accept(ModItems.FILTER_CARTRIDGE.get());
                output.accept(ModItems.BRASS_TRIM.get());
                output.accept(ModItems.COGWHEEL_CROWN.get());
                output.accept(ModItems.RUNNING_LIGHTS.get());
                output.accept(ModItems.ELECTROLYZER.get());
                output.accept(ModItems.SPINNER.get());
                output.accept(ModItems.CLOUD_SIPHON.get());
                output.accept(ModItems.KINETIC_DRIVE_BASE.get());
                output.accept(ModItems.PAYLOAD_CHAMBER.get());
                output.accept(ModItems.MAGNETIC_BARREL_NOZZLE.get());
                output.accept(ModItems.QUANTUM_RECEIVER.get());
                output.accept(ModItems.SOLAR_TRACKER.get());
                output.accept(ModItems.SOLAR_TRACKER_MK2.get());
                output.accept(ModItems.STEAM_TURBINE.get());
                output.accept(ModItems.SOLAR_PANEL.get());
                output.accept(ModItems.SWARM_DISH.get());
                output.accept(ModItems.GREENHOUSE.get());
                output.accept(ModItems.MECHANICAL_DRILL.get());
                output.accept(ModItems.MATTER_HARVESTER.get());
                output.accept(ModItems.ASTEROID_SILICATE.get());
                output.accept(ModItems.ASTEROID_ICE.get());
                output.accept(ModItems.CRYSTAL_SILICATE.get());
                output.accept(ModItems.CRYSTAL_ICE.get());
                output.accept(ModItems.CRYSTAL_CARBON.get());
                output.accept(ModItems.CRYSTAL_METALLIC.get());
                output.accept(ModItems.ASHEN_SLAG.get());
                output.accept(ModItems.PORTAL_FRAME.get());
                output.accept(ModItems.PORTAL_IGNITER.get());
                output.accept(ModItems.PLANETARY_GRID.get());
                output.accept(ModItems.TERRAFORMING_SPIRE.get());
                output.accept(ModItems.CHEMICAL_THRUSTER.get());
                output.accept(ModItems.ION_THRUSTER.get());
                output.accept(ModItems.HELM.get());
                output.accept(ModItems.CREW_STATION.get());
                output.accept(ModItems.STATION_CORE.get());
                output.accept(ModItems.STATION_ANCHOR.get());
                output.accept(ModItems.DOCKING_CLAMP.get());
                output.accept(ModItems.HANGAR_CRADLE.get());
                output.accept(ModItems.REPAIR_BAY.get());
                output.accept(ModItems.REPAIR_BAY_FRAME.get());
                output.accept(ModItems.ASTEROID_TUG.get());
                output.accept(ModItems.MAG_CLAMP.get());
                output.accept(ModItems.GRAVITY_GENERATOR.get());
                output.accept(ModItems.ARTIFICIAL_MASS.get());
                output.accept(ModItems.UPLINK_SEAT.get());
                output.accept(ModItems.RELAY.get());
                output.accept(ModItems.CHARGING_PAD.get());
                output.accept(ModItems.HEATER.get());
                output.accept(ModItems.FABRICATOR.get());
                output.accept(ModItems.STORAGE_LINK_CABLE.get());
                output.accept(ModItems.STORAGE_LABEL.get());
                output.accept(ModItems.DUST_TANK.get());
                output.accept(ModItems.BLUEPRINT_PRINTER.get());
                output.accept(ModItems.CARGO_RAILGUN.get());
                output.accept(ModItems.RAILGUN_CATCHER.get());
                output.accept(ModItems.SENSOR_CARD.get());
                output.accept(ModItems.CARGO_RELAY.get());
                output.accept(ModItems.PROBE_LAUNCHER.get());
                output.accept(ModItems.PROBE_CASING.get());
                output.accept(ModItems.SURVEY_PROBE.get());
                output.accept(ModItems.LAUNCHER_COIL.get());
                output.accept(ModItems.RELIC_HULL.get());
                output.accept(ModItems.RELIC_SEAT.get());
                output.accept(ModItems.RELIC_CASING.get());
                output.accept(ModItems.RELIC_ARRAY.get());
                output.accept(ModItems.ENGINE_ASSEMBLY.get());
                output.accept(ModItems.REACTOR_HOUSING.get());
                output.accept(ModItems.CARGO_CRANE.get());
                output.accept(ModItems.RELIC_SMASHED_INSTRUMENTS.get());
                output.accept(ModItems.RELIC_POD_CRADLE.get());
                output.accept(ModItems.RELIC_CARGO_RACK.get());
                output.accept(ModItems.RELIC_CROSSED_CHART.get());
                output.accept(ModItems.WRECK_NAV_LIGHT.get());
                output.accept(ModItems.WRECK_EMERGENCY_LIGHT.get());
                output.accept(ModItems.WRECK_SPARKS.get());
                output.accept(ModItems.WRECK_DOOR.get());
                output.accept(ModItems.RELIC_LOCKER.get());
                output.accept(ModItems.DATA_CORE.get());
                output.accept(ModItems.DATA_SHARD.get());
                output.accept(ModItems.RELIC_SCRAP.get());
                output.accept(ModItems.SCHEMATIC.get());
                output.accept(ModItems.DATA_MONOLITH.get());
                output.accept(ModItems.MONOLITH_STONE.get());
                output.accept(ModItems.SHIELD_PYLON.get());
                output.accept(ModItems.PYLON_STONE.get());
                output.accept(ModItems.SHIELD_CELL.get());
                output.accept(ModItems.DRONE_SHELL.get());
                output.accept(ModItems.DIVER_SHELL.get());
                output.accept(ModItems.MECH_SHELL.get());
                output.accept(ModItems.COLOSSUS_SHELL.get());
                output.accept(ModItems.HOLO_PROJECTOR.get());
                output.accept(ModItems.ASTEROID_CARBON.get());
                output.accept(ModItems.ASTEROID_METALLIC.get());
                output.accept(ModItems.ASTEROID_IRON_ORE.get());
                output.accept(ModItems.ASTEROID_COPPER_ORE.get());
                output.accept(ModItems.ASTEROID_ZINC_ORE.get());
                output.accept(ModItems.ASTEROID_GOLD_ORE.get());
                output.accept(ModItems.ASTEROID_COAL_ORE.get());
                output.accept(ModItems.ASTEROID_LEAD_ORE.get());
                output.accept(ModItems.ASTEROID_NICKEL_ORE.get());
                output.accept(ModItems.ASTEROID_LITHIUM_ORE.get());
                output.accept(ModItems.ASTEROID_VOID_ALLOY_ORE.get());
                output.accept(ModItems.ASTEROID_REDSTONE_ORE.get());
                output.accept(ModItems.ASTEROID_QUARTZ_ORE.get());
                output.accept(ModItems.ASTEROID_PLATINUM_ORE.get());
                ModItems.ASTEROID_STONES.values().forEach(item -> output.accept(item.get()));
                ModItems.HULL.values().forEach(item -> output.accept(item.get()));
                ModItems.COVER_FRAMES.values().forEach(item -> output.accept(item.get()));
                output.accept(ModItems.PLATE_CARVER.get());
                output.accept(ModItems.VIEWPORT.get());
                output.accept(ModItems.VIEWPORT_PANE.get());
                output.accept(ModItems.DECK_GRATING.get());
                output.accept(ModItems.DECK_GRATING_SLAB.get());
                output.accept(ModItems.DECK_RAILING.get());
                output.accept(ModItems.HULL_RUNGS.get());
                output.accept(ModItems.HULL_FRAME.get());
                output.accept(ModItems.HULL_TRUSS.get());
                output.accept(ModItems.BRASS_TRIM_STRIP.get());
                output.accept(ModItems.COPPER_TRIM_STRIP.get());
                output.accept(ModItems.ENGINE_HOUSING.get());
                output.accept(ModItems.HULL_VENT.get());
                output.accept(ModItems.HULL_GRILLE.get());
                output.accept(ModItems.REGISTRY_PLATE.get());
                output.accept(ModItems.HULL_PIPE.get());
                output.accept(ModItems.ANTENNA_MAST.get());
                output.accept(ModItems.LANDING_LEG.get());
                output.accept(ModItems.RADIATOR_PANEL.get());
                output.accept(ModItems.PORTHOLE.get());
                output.accept(ModItems.BRIDGE_CONSOLE.get());
                output.accept(ModItems.HULL_DOOR.get());
                output.accept(ModItems.HULL_HATCH.get());
                output.accept(ModItems.SLIDING_HATCH.get());
                output.accept(ModItems.IRIS_HATCH.get());
                output.accept(ModItems.HULL_LAMP.get());
                output.accept(ModItems.WIRED_HULL_PLATE.get());
                output.accept(ModItems.WIRED_CONDUIT.get());
                output.accept(ModItems.HULL_BATTERY.get());
                output.accept(ModItems.JUMP_DRIVE.get());
                output.accept(ModItems.MATTER_EXTRACTOR.get());
                output.accept(ModItems.LIGHT_STRIP.get());
                output.accept(ModItems.NAV_LIGHT.get());
                output.accept(ModItems.HULL_CAMERA.get());
                output.accept(ModItems.VIDEO_SCREEN.get());
                output.accept(ModItems.FEED_CARD.get());
                output.accept(ModItems.RICH_ASTEROID_SILICATE.get());
                output.accept(ModItems.RICH_ASTEROID_ICE.get());
                output.accept(ModItems.RICH_ASTEROID_CARBON.get());
                output.accept(ModItems.RICH_ASTEROID_METALLIC.get());
                output.accept(ModItems.DENSE_CORE.get());
                for (var material : ModMaterials.ALL) {
                    output.accept(material.item().get());
                }
                for (var fluid : ModFluids.ALL) {
                    output.accept(fluid.bucket().get());
                }
                // A bucket of every kind of dust there is, a pack's too.
                parameters.holders().lookup(com.voidreclaimer.api.VoidReclaimerRegistries.DUST_KIND).ifPresent(kinds ->
                        kinds.listElementIds().forEach(kind -> output.accept(com.voidreclaimer.dust.DustBucketItem.of(kind.location()))));
            })
            .build());

    private ModCreativeTabs() {}
}
