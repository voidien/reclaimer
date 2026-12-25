package com.voidreclaimer.registry;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.mojang.serialization.MapCodec;
import com.voidreclaimer.api.body.Casing;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.SizeClass;
import com.voidreclaimer.api.body.ToolModuleType;
import com.voidreclaimer.api.body.Trail;
import com.voidreclaimer.api.dust.DustKind;
import com.voidreclaimer.api.replicator.ReplicatorCategory;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.api.milestone.MilestoneCriterion;
import com.voidreclaimer.body.ToolModules;
import com.voidreclaimer.replicator.MilestoneCriteria;
import net.minecraft.core.Registry;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.NewRegistryEvent;
import net.neoforged.neoforge.registries.RegistryBuilder;

/** Creates the mod's own registries (keys in {@link VoidReclaimerRegistries}). */
public final class ModRegistries {
    public static final Registry<MapCodec<? extends MilestoneCriterion>> MILESTONE_CRITERION_TYPES =
            new RegistryBuilder<>(VoidReclaimerRegistries.MILESTONE_CRITERION_TYPE).create();

    public static final Registry<com.voidreclaimer.api.relic.RelicShape> RELIC_SHAPES =
            new RegistryBuilder<>(VoidReclaimerRegistries.RELIC_SHAPE).create();

    public static final Registry<ToolModuleType> TOOL_MODULE_TYPES =
            new RegistryBuilder<>(VoidReclaimerRegistries.TOOL_MODULE_TYPE).sync(true).create();

    public static final Registry<com.voidreclaimer.api.holo.HoloReadout<?>> HOLO_READOUTS =
            new RegistryBuilder<>(VoidReclaimerRegistries.HOLO_READOUT).create();

    public static final Registry<com.voidreclaimer.api.holo.HoloMode> HOLO_MODES =
            new RegistryBuilder<>(VoidReclaimerRegistries.HOLO_MODE).create();

    public static final Registry<com.voidreclaimer.api.weather.WeatherExposureType> WEATHER_EXPOSURE_TYPES =
            new RegistryBuilder<>(VoidReclaimerRegistries.WEATHER_EXPOSURE_TYPE).create();

    public static final Registry<com.voidreclaimer.api.weather.WeatherEffectType> WEATHER_EFFECT_TYPES =
            new RegistryBuilder<>(VoidReclaimerRegistries.WEATHER_EFFECT_TYPE).create();

    /** Synced: a client reads the synced discovery entries with it, and refuses a server whose types it lacks. */
    public static final Registry<com.voidreclaimer.api.discovery.DiscoveryType> DISCOVERY_TYPES =
            new RegistryBuilder<>(VoidReclaimerRegistries.DISCOVERY_TYPE).sync(true).create();

    public static final Registry<com.voidreclaimer.api.hint.HintCondition> HINT_CONDITIONS =
            new RegistryBuilder<>(VoidReclaimerRegistries.HINT_CONDITION).create();

    /** Not synced: the server reads and writes a block's settings, and a client is sent only what they show. */
    public static final Registry<com.voidreclaimer.api.control.ControlSetting<?>> CONTROL_SETTINGS =
            new RegistryBuilder<>(VoidReclaimerRegistries.CONTROL_SETTING).create();

    /** Not synced: the server takes a grid's census. */
    public static final Registry<com.voidreclaimer.api.control.GridJoin> GRID_JOINS =
            new RegistryBuilder<>(VoidReclaimerRegistries.GRID_JOIN).create();

    /** Not synced: the server keeps what programs draw and sends each change. */
    public static final Registry<com.voidreclaimer.api.display.DisplayTarget> DISPLAY_TARGETS =
            new RegistryBuilder<>(VoidReclaimerRegistries.DISPLAY_TARGET).create();

    private ModRegistries() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(ModRegistries::onNewRegistries);
        modBus.addListener(ModRegistries::onNewDatapackRegistries);
        MilestoneCriteria.TYPES.register(modBus);
        ToolModules.TYPES.register(modBus);
        com.voidreclaimer.relic.BuiltinRelics.SHAPES.register(modBus);
        ModLootFunctions.FUNCTIONS.register(modBus);
        ModLootConditions.CONDITIONS.register(modBus);
        com.voidreclaimer.display.ReadoutKinds.KINDS.register(modBus);
        com.voidreclaimer.display.HoloModes.MODES.register(modBus);
        com.voidreclaimer.weather.BuiltinWeather.EXPOSURES.register(modBus);
        com.voidreclaimer.weather.BuiltinWeather.EFFECTS.register(modBus);
        com.voidreclaimer.hint.HintConditions.CONDITIONS.register(modBus);
        com.voidreclaimer.discovery.BuiltinDiscoveryTypes.TYPES.register(modBus);
        com.voidreclaimer.control.ControlSettings.SETTINGS.register(modBus);
        com.voidreclaimer.control.GridJoins.JOINS.register(modBus);
        com.voidreclaimer.marks.display.DisplayTargets.TARGETS.register(modBus);
    }

    private static void onNewRegistries(NewRegistryEvent event) {
        event.register(MILESTONE_CRITERION_TYPES);
        event.register(HOLO_READOUTS);
        event.register(HOLO_MODES);
        event.register(TOOL_MODULE_TYPES);
        event.register(RELIC_SHAPES);
        event.register(WEATHER_EXPOSURE_TYPES);
        event.register(WEATHER_EFFECT_TYPES);
        event.register(HINT_CONDITIONS);
        event.register(DISCOVERY_TYPES);
        event.register(CONTROL_SETTINGS);
        event.register(GRID_JOINS);
        event.register(DISPLAY_TARGETS);
    }

    private static void onNewDatapackRegistries(DataPackRegistryEvent.NewRegistry event) {
        // Synced: the client needs them for the HUD, cloud generation and screens.
        event.dataPackRegistry(VoidReclaimerRegistries.DUST_KIND, DustKind.CODEC, DustKind.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.COMPONENT_KIND, com.voidreclaimer.api.component.ComponentKind.CODEC,
                com.voidreclaimer.api.component.ComponentKind.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.MILESTONE, Milestone.CODEC, Milestone.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.REPLICATOR_CATEGORY, ReplicatorCategory.CODEC, ReplicatorCategory.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.CASING, Casing.CODEC, Casing.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.MARKING, com.voidreclaimer.api.hull.MarkingDesign.CODEC, com.voidreclaimer.api.hull.MarkingDesign.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.TRAIL, Trail.CODEC, Trail.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.SIZE_CLASS, SizeClass.CODEC, SizeClass.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.CHASSIS, Chassis.CODEC, Chassis.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.SPACE_WEATHER, com.voidreclaimer.api.weather.SpaceWeather.CODEC, com.voidreclaimer.api.weather.SpaceWeather.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.DISCOVERY, com.voidreclaimer.api.discovery.Discovery.CODEC, com.voidreclaimer.api.discovery.Discovery.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.BLACK_HOLE_KIND, com.voidreclaimer.api.blackhole.BlackHoleKind.CODEC,
                com.voidreclaimer.api.blackhole.BlackHoleKind.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.HINT, com.voidreclaimer.api.hint.Hint.CODEC, com.voidreclaimer.api.hint.Hint.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.RELIC_SIGNAL, com.voidreclaimer.api.relic.RelicSignal.CODEC,
                com.voidreclaimer.api.relic.RelicSignal.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.CODEX, com.voidreclaimer.api.codex.CodexEntry.CODEC,
                com.voidreclaimer.api.codex.CodexEntry.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.CODEX_CATEGORY, com.voidreclaimer.api.codex.CodexCategory.CODEC,
                com.voidreclaimer.api.codex.CodexCategory.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.MONOLITH_SHAPE, com.voidreclaimer.api.monolith.MonolithShape.CODEC, com.voidreclaimer.api.monolith.MonolithShape.CODEC);
        // Server only: villagers build on the server, and a client only ever sees the blocks.
        event.dataPackRegistry(VoidReclaimerRegistries.HOUSE_DESIGN, com.voidreclaimer.api.monolith.HouseDesign.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.STATION_NAME_WORDS, com.voidreclaimer.api.station.StationNameWords.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.VESSEL_NAME_WORDS, com.voidreclaimer.api.station.VesselNameWords.CODEC);
        // Server only: chunks are made on the server, and a client only ever sees the blocks.
        event.dataPackRegistry(VoidReclaimerRegistries.RELIC, com.voidreclaimer.api.relic.RelicDesign.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.ARTIFACT_TRAIT, com.voidreclaimer.api.relic.ArtifactTrait.CODEC);
        event.dataPackRegistry(VoidReclaimerRegistries.ASTEROID_VEIN, com.voidreclaimer.api.asteroid.AsteroidVein.CODEC);
        // Server only: the pulse runs on the server, so this one is not synced.
        event.dataPackRegistry(VoidReclaimerRegistries.TERRAFORM_PROFILE, com.voidreclaimer.api.terraform.TerraformProfile.CODEC);
    }
}
