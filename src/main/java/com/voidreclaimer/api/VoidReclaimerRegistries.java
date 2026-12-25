package com.voidreclaimer.api;

import com.voidreclaimer.VoidReclaimer;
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
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

/**
 * Keys of every Void Reclaimer registry. Datapack registries are loaded from
 * {@code data/<namespace>/void_reclaimer/<registry>/<name>.json}; code registries are filled with
 * {@code DeferredRegister.create(key, modId)}.
 */
public final class VoidReclaimerRegistries {
    /** Synced datapack registry: what dust clouds are made of. */
    public static final ResourceKey<Registry<DustKind>> DUST_KIND = key("dust_kind");
    /** Synced datapack registry: kinds of component (plates, motors, circuits), each with an item tag of what counts as one. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.component.ComponentKind>> COMPONENT_KIND = key("component_kind");
    /** Synced datapack registry: progression milestones that unlock Replicator recipes. */
    public static final ResourceKey<Registry<Milestone>> MILESTONE = key("milestone");
    /** Synced datapack registry: Replicator screen tabs. */
    public static final ResourceKey<Registry<ReplicatorCategory>> REPLICATOR_CATEGORY = key("replicator_category");
    /** Synced datapack registry: body casing materials. */
    public static final ResourceKey<Registry<Casing>> CASING = key("casing");
    /** Synced datapack registry: what a Marking can show. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.hull.MarkingDesign>> MARKING = key("marking");
    /** Synced datapack registry: thruster trail styles. */
    public static final ResourceKey<Registry<Trail>> TRAIL = key("trail");
    /** Synced datapack registry: body size classes (scale and rank). */
    public static final ResourceKey<Registry<SizeClass>> SIZE_CLASS = key("size_class");
    /** Synced datapack registry: body layouts (sockets) named by core sections. */
    public static final ResourceKey<Registry<Chassis>> CHASSIS = key("chassis");
    /** Datapack registry (server only): the veins that run through asteroid rock. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.asteroid.AsteroidVein>> ASTEROID_VEIN = key("asteroid_vein");
    /** Datapack registry (server only): what a Terraforming Spire pulse turns ruined ground into. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.terraform.TerraformProfile>> TERRAFORM_PROFILE = key("terraform_profile");
    /** Datapack registry (server only): the small houses villagers build. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.monolith.HouseDesign>> HOUSE_DESIGN = key("house_design");
    /** Words for unnamed stations: a server-only datapack registry. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.station.StationNameWords>> STATION_NAME_WORDS = key("station_name_words");
    /** Names for vessels their builder has not named: a server-only datapack registry. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.station.VesselNameWords>> VESSEL_NAME_WORDS = key("vessel_name_words");
    /** Kinds of wreck: a server-only datapack registry. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.relic.RelicDesign>> RELIC = key("relic");
    /** Kinds of signal a wreck's beacon sends: a synced datapack registry. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.relic.RelicSignal>> RELIC_SIGNAL = key("relic_signal");
    /** What an artifact can have: a server-only datapack registry. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.relic.ArtifactTrait>> ARTIFACT_TRAIT = key("artifact_trait");
    /** Ways of building a wreck from hull parts. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.relic.RelicShape>> RELIC_SHAPE = key("relic_shape");
    /** Synced datapack registry: what a Data Monolith is raised from. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.monolith.MonolithShape>> MONOLITH_SHAPE = key("monolith_shape");
    /** Synced datapack registry: kinds of black hole, by size, pull and bands. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.blackhole.BlackHoleKind>> BLACK_HOLE_KIND = key("black_hole_kind");
    /** Synced datapack registry: kinds of bad weather. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.weather.SpaceWeather>> SPACE_WEATHER = key("space_weather");
    /** Synced datapack registry: what happens now and then in deep space (a comet, a notice), each with its type's own fields. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.discovery.Discovery>> DISCOVERY = key("discovery");
    /** Synced datapack registry: one-time hint cards, each shown to a player once. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.hint.Hint>> HINT = key("hint");
    /** Synced datapack registry: the Codex's pages, one per system, shown once their milestone is reached. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.codex.CodexEntry>> CODEX = key("codex");
    /** Synced datapack registry: the headings the Codex's Systems list groups its pages under. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.codex.CodexCategory>> CODEX_CATEGORY = key("codex_category");
    /** Code registry: what brings a hint up, and what means it is done. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.hint.HintCondition>> HINT_CONDITION = key("hint_condition");
    /** Code registry: what shelters a body from weather. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.weather.WeatherExposureType>> WEATHER_EXPOSURE_TYPE = key("weather_exposure_type");
    /** Code registry: what weather does to a body. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.weather.WeatherEffectType>> WEATHER_EFFECT_TYPE = key("weather_effect_type");
    /** Code registry, synced: the kinds of discovery, each holding the codec of an entry's own fields. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.discovery.DiscoveryType>> DISCOVERY_TYPE = key("discovery_type");
    /** Code registry: what tool modules do. */
    public static final ResourceKey<Registry<ToolModuleType>> TOOL_MODULE_TYPE = key("tool_module_type");
    /** Code registry: what a Holo Projector can show as a readout. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.holo.HoloReadout<?>>> HOLO_READOUT = key("holo_readout");
    /** Code registry: what a Holo Projector can show (text, a readout, a globe, ...), the server's half of each. */
    public static final ResourceKey<Registry<com.voidreclaimer.api.holo.HoloMode>> HOLO_MODE = key("holo_mode");
    /**
     * Code registry: the settings a Control Panel row can change on a block ({@code api.control.ControlSetting}), each for the block
     * entities of one class. Not synced: the server reads and writes them, and a row is sent what they show.
     */
    public static final ResourceKey<Registry<com.voidreclaimer.api.control.ControlSetting<?>>> CONTROL_SETTING = key("control_setting");
    /**
     * Code registry: joins across a gap that a world-standing station's grid follows ({@code api.control.GridJoin}), such as Create's chain
     * conveyors. Not synced: the server takes the grid's census.
     */
    public static final ResourceKey<Registry<com.voidreclaimer.api.control.GridJoin>> GRID_JOIN = key("grid_join");
    /**
     * Code registry: the kinds of display a CC program draws on through the {@code display} global ({@code api.display.DisplayTarget}), the
     * built-in {@code world} first. Not synced: the server keeps each scene and sends its changes.
     */
    public static final ResourceKey<Registry<com.voidreclaimer.api.display.DisplayTarget>> DISPLAY_TARGET = key("display_target");
    /** Code registry: the codecs of milestone criterion types, by the {@code type} name used in JSON. */
    public static final ResourceKey<Registry<MapCodec<? extends MilestoneCriterion>>> MILESTONE_CRITERION_TYPE =
            key("milestone_criterion_type");

    private VoidReclaimerRegistries() {}

    private static <T> ResourceKey<Registry<T>> key(String name) {
        return ResourceKey.createRegistryKey(VoidReclaimer.id(name));
    }
}
