package com.voidreclaimer.registry;

import com.mojang.serialization.Codec;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.api.body.SectionStats;
import com.voidreclaimer.api.body.ToolModuleType;
import net.minecraft.resources.ResourceKey;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, VoidReclaimer.MOD_ID);

    /** The sectors of ruined Earth a Planetary Grid last read, one bit each (see {@code earth.SectorMap}). */
    public static final Supplier<DataComponentType<Integer>> PLANET_SECTORS = COMPONENTS.registerComponentType("planet_sectors",
            builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /**
     * What stands on the planet as a Planetary Grid last read it: towers at work, towers and raised Monoliths (see {@code earth.PlanetMarks},
     * UI 6.4). Synced but never saved: the server's lists are, and the grid reads them again within a second.
     */
    public static final Supplier<DataComponentType<com.voidreclaimer.earth.PlanetMarks>> PLANET_MARKS = COMPONENTS.registerComponentType("planet_marks",
            builder -> builder.networkSynchronized(com.voidreclaimer.earth.PlanetMarks.STREAM_CODEC));

    /** Nanite Swarm build distance in blocks. */
    public static final Supplier<DataComponentType<Integer>> NANITE_RANGE = COMPONENTS.registerComponentType("nanite_range",
            builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Body section stats; a default component on section items. */
    public static final Supplier<DataComponentType<SectionStats>> SECTION = COMPONENTS.registerComponentType("section",
            builder -> builder.persistent(SectionStats.CODEC).networkSynchronized(SectionStats.STREAM_CODEC));

    /**
     * A part that came with a new starter body, and which one: the player's starter issue number ({@code body.IssuedParts}). A wreck leaves
     * it out, and it fits only a body of the issue it came with. Saved before the number as an empty mark, which reads as issue 0.
     */
    public static final Supplier<DataComponentType<Integer>> ISSUED = COMPONENTS.registerComponentType("issued",
            builder -> builder.persistent(com.mojang.serialization.Codec.withAlternative(com.mojang.serialization.Codec.INT,
                            net.minecraft.util.Unit.CODEC.xmap(unit -> 0, number -> net.minecraft.util.Unit.INSTANCE)))
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    /**
     * A part a new starter shell was made with, for a body lost while the main body in the link can't be read ({@code link.Links}; the
     * owner's answer of 2026-12-03 on row n1121b-lost-unreadable-home): when that shell is lost, its wreck leaves the parts it is built
     * from out, as a flown drone body's does, and keeps all else. A scrap keeps them; whatever a wreck keeps loses the mark ({@code link.Wrecks}).
     */
    public static final Supplier<DataComponentType<net.minecraft.util.Unit>> STARTER_SHELL = COMPONENTS.registerComponentType("starter_shell",
            builder -> builder.persistent(net.minecraft.util.Unit.CODEC)
                    .networkSynchronized(net.minecraft.network.codec.StreamCodec.unit(net.minecraft.util.Unit.INSTANCE)));

    /**
     * The Orbital Computer, an upgrade the Replicator puts on a Gravimeter and saves on it (the owner's answer n1211b-orbq-form): a body
     * with any fitted module carrying it has the orbit readout ({@code blackhole.OrbitalComputer}), so a pack's recipe can put it on
     * another module. Its id is {@link com.voidreclaimer.api.blackhole.OrbitalComputerUpgrade#ID}.
     */
    public static final Supplier<DataComponentType<net.minecraft.util.Unit>> ORBITAL_COMPUTER = COMPONENTS.registerComponentType("orbital_computer",
            builder -> builder.persistent(net.minecraft.util.Unit.CODEC)
                    .networkSynchronized(net.minecraft.network.codec.StreamCodec.unit(net.minecraft.util.Unit.INSTANCE)));

    /**
     * The HUD Link fitted in a core module, the Link's own stack ({@link com.voidreclaimer.api.body.HudLink}; {@code body.HudLinks} fits it, takes
     * it off and moves it when the core is swapped). Its id is {@link com.voidreclaimer.api.body.HudLink#ID}.
     */
    public static final Supplier<DataComponentType<com.voidreclaimer.api.body.HudLink>> HUD_LINK = COMPONENTS.registerComponentType("hud_link",
            builder -> builder.persistent(com.voidreclaimer.api.body.HudLink.CODEC).networkSynchronized(com.voidreclaimer.api.body.HudLink.STREAM_CODEC));

    /** A body section's condition, 1 (new) to 0 (worn out); absent means new. See {@code body.Wear}. */
    public static final Supplier<DataComponentType<Float>> CONDITION = COMPONENTS.registerComponentType("condition",
            builder -> builder.persistent(Codec.floatRange(0f, 1f)).networkSynchronized(ByteBufCodecs.FLOAT));

    /** What makes a part from a wreck one of a kind. */
    public static final Supplier<DataComponentType<com.voidreclaimer.relic.Artifact>> ARTIFACT = COMPONENTS.registerComponentType("artifact",
            builder -> builder.persistent(com.voidreclaimer.relic.Artifact.CODEC).networkSynchronized(com.voidreclaimer.relic.Artifact.STREAM_CODEC));
    /**
     * The dust a Dust Tank's item held when it was broken, copied from the block entity by its loot table and put back when it is placed
     * ({@code dust/DustTankBlockEntity}). Kinds from a mod that is gone are kept, as in a body's reserve.
     */
    public static final Supplier<DataComponentType<com.voidreclaimer.dust.DustData>> HELD_DUST = COMPONENTS.registerComponentType("held_dust",
            builder -> builder.persistent(com.voidreclaimer.dust.DustData.CODEC).networkSynchronized(com.voidreclaimer.dust.DustData.STREAM_CODEC));
    /** The Railgun Catcher a Sensor Card has read. */
    public static final Supplier<DataComponentType<com.voidreclaimer.railgun.SensorLink>> SENSOR_LINK = COMPONENTS.registerComponentType("sensor_link",
            builder -> builder.persistent(com.voidreclaimer.railgun.SensorLink.CODEC).networkSynchronized(com.voidreclaimer.railgun.SensorLink.STREAM_CODEC));
    /** The Hull Camera a Feed Card is linked to: its id, and its name at link time for the tooltip ({@code shipcam/CameraLink}). */
    public static final Supplier<DataComponentType<com.voidreclaimer.shipcam.CameraLink>> CAMERA_LINK = COMPONENTS.registerComponentType("camera_link",
            builder -> builder.persistent(com.voidreclaimer.shipcam.CameraLink.CODEC).networkSynchronized(com.voidreclaimer.shipcam.CameraLink.STREAM_CODEC));
    /** The Cargo Railgun and Railgun Catcher a Cargo Relay item is for, as it noted them. */
    public static final Supplier<DataComponentType<com.voidreclaimer.railgun.CargoRelayLink>> CARGO_RELAY_LINK = COMPONENTS.registerComponentType("cargo_relay_link",
            builder -> builder.persistent(com.voidreclaimer.railgun.CargoRelayLink.CODEC).networkSynchronized(com.voidreclaimer.railgun.CargoRelayLink.STREAM_CODEC));
    /** The milestone a schematic gives when used. */
    public static final Supplier<DataComponentType<net.minecraft.resources.ResourceLocation>> SCHEMATIC = COMPONENTS.registerComponentType("schematic",
            builder -> builder.persistent(com.voidreclaimer.registry.ModCodecs.ID).networkSynchronized(net.minecraft.resources.ResourceLocation.STREAM_CODEC));
    /** Which kind of logs a Data Core or Data Shard holds: an open id, see {@code RelicDesign}. Nothing shows it until a log is decoded. */
    public static final Supplier<DataComponentType<net.minecraft.resources.ResourceLocation>> RELIC_KIND = COMPONENTS.registerComponentType("relic_kind",
            builder -> builder.persistent(com.voidreclaimer.registry.ModCodecs.ID).networkSynchronized(net.minecraft.resources.ResourceLocation.STREAM_CODEC));
    /** The chassis a Remote Shell item unfolds into; a default component, so a recipe can give another. */
    public static final Supplier<DataComponentType<net.minecraft.resources.ResourceLocation>> SHELL_BODY = COMPONENTS.registerComponentType("shell_body",
            builder -> builder.persistent(ModCodecs.ID).networkSynchronized(net.minecraft.resources.ResourceLocation.STREAM_CODEC));

    /** What a machine's tanks held, in its own order, kept on its item when it is broken and poured back when it is placed. */
    public static final Supplier<DataComponentType<java.util.List<net.neoforged.neoforge.fluids.FluidStack>>> TANKS = COMPONENTS.registerComponentType("tanks",
            builder -> builder.persistent(net.neoforged.neoforge.fluids.FluidStack.OPTIONAL_CODEC.listOf())
                    .networkSynchronized(net.neoforged.neoforge.fluids.FluidStack.OPTIONAL_STREAM_CODEC.apply(net.minecraft.network.codec.ByteBufCodecs.list())));

    /** How Running Lights blink; a default component, so a recipe can give another. */
    public static final Supplier<DataComponentType<com.voidreclaimer.api.body.LightPattern>> LIGHT_PATTERN = COMPONENTS.registerComponentType("light_pattern",
            builder -> builder.persistent(com.voidreclaimer.api.body.LightPattern.CODEC).networkSynchronized(com.voidreclaimer.api.body.LightPattern.STREAM_CODEC));

    /** A saved body design on a Body Blueprint. */
    public static final Supplier<DataComponentType<com.voidreclaimer.body.Blueprint>> BLUEPRINT = COMPONENTS.registerComponentType(
            "blueprint", builder -> builder.persistent(com.voidreclaimer.body.Blueprint.CODEC)
                    .networkSynchronized(com.voidreclaimer.body.Blueprint.STREAM_CODEC));

    /** Body module stats; a default component on module items. */
    /** A Helper Drone item's source and destination. */
    public static final Supplier<DataComponentType<com.voidreclaimer.helper.HelperLinks>> HELPER_LINKS = COMPONENTS.registerComponentType("helper_links",
            builder -> builder.persistent(com.voidreclaimer.helper.HelperLinks.CODEC).networkSynchronized(com.voidreclaimer.helper.HelperLinks.STREAM_CODEC));
    /** What makes a section a Runner; a default component, so a recipe or an addon's section can give another. */
    public static final Supplier<DataComponentType<com.voidreclaimer.api.body.RunnerStats>> RUNNER = COMPONENTS.registerComponentType("runner",
            builder -> builder.persistent(com.voidreclaimer.api.body.RunnerStats.CODEC).networkSynchronized(com.voidreclaimer.api.body.RunnerStats.STREAM_CODEC));
    /** What makes a section a short-range Uplink; a default component, so a recipe or an addon's section can give another range. */
    public static final Supplier<DataComponentType<com.voidreclaimer.api.body.UplinkStats>> UPLINK = COMPONENTS.registerComponentType("uplink",
            builder -> builder.persistent(com.voidreclaimer.api.body.UplinkStats.CODEC).networkSynchronized(com.voidreclaimer.api.body.UplinkStats.STREAM_CODEC));
    /** What makes a section a Waker; a default component, so a recipe or an addon's section can give another. */
    public static final Supplier<DataComponentType<com.voidreclaimer.api.body.WakerStats>> WAKER = COMPONENTS.registerComponentType("waker",
            builder -> builder.persistent(com.voidreclaimer.api.body.WakerStats.CODEC).networkSynchronized(com.voidreclaimer.api.body.WakerStats.STREAM_CODEC));
    /** A Runner's two filters. */
    public static final Supplier<DataComponentType<com.voidreclaimer.body.runner.RunnerFilters>> RUNNER_FILTERS = COMPONENTS.registerComponentType("runner_filters",
            builder -> builder.persistent(com.voidreclaimer.body.runner.RunnerFilters.CODEC).networkSynchronized(com.voidreclaimer.body.runner.RunnerFilters.STREAM_CODEC));
    /** Where a Runner's bot is and what it carries: the one place that stack is. Absent while the bot is in its cradle with empty hooks. */
    public static final Supplier<DataComponentType<com.voidreclaimer.body.runner.RunnerTrip>> RUNNER_TRIP = COMPONENTS.registerComponentType("runner_trip",
            builder -> builder.persistent(com.voidreclaimer.body.runner.RunnerTrip.CODEC).networkSynchronized(com.voidreclaimer.body.runner.RunnerTrip.STREAM_CODEC));
    /** What makes a section a Lifter; a default component, as {@link #RUNNER} is. */
    public static final Supplier<DataComponentType<com.voidreclaimer.api.body.LifterStats>> LIFTER = COMPONENTS.registerComponentType("lifter",
            builder -> builder.persistent(com.voidreclaimer.api.body.LifterStats.CODEC).networkSynchronized(com.voidreclaimer.api.body.LifterStats.STREAM_CODEC));
    /** The block a Lifter carries, whole: the one place it is while it is not in the world. Absent when it carries none. */
    public static final Supplier<DataComponentType<com.voidreclaimer.body.lifter.LifterLoad>> LIFTER_LOAD = COMPONENTS.registerComponentType("lifter_load",
            builder -> builder.persistent(com.voidreclaimer.body.lifter.LifterLoad.CODEC).networkSynchronized(com.voidreclaimer.body.lifter.LifterLoad.STREAM_CODEC));
    /** A Helper Drone item's battery as a share of full, 0 to 1. Absent means full. */
    public static final Supplier<DataComponentType<Float>> HELPER_BATTERY = COMPONENTS.registerComponentType("helper_battery",
            builder -> builder.persistent(com.mojang.serialization.Codec.floatRange(0f, 1f)).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.FLOAT));
    /** The dust in a Helper Drone item's tank, what a collector taken back still held (replay finding 78, 2026-11-26). Absent means none. */
    /**
     * The dust kind a stack of {@code void_reclaimer:dust} fluid carries (the owner's answer of 2026-12-21, row n1221c-dust-fluid-one): one
     * fluid, the kind on the stack. Bare ids are ours; an unknown kind is kept as saved.
     */
    public static final Supplier<DataComponentType<net.minecraft.resources.ResourceLocation>> DUST_KIND = COMPONENTS.registerComponentType("dust_kind",
            builder -> builder.persistent(com.voidreclaimer.registry.ModCodecs.ID).networkSynchronized(net.minecraft.resources.ResourceLocation.STREAM_CODEC));
    public static final Supplier<DataComponentType<com.voidreclaimer.dust.DustData>> HELPER_TANK = COMPONENTS.registerComponentType("helper_tank",
            builder -> builder.persistent(com.voidreclaimer.dust.DustData.CODEC).networkSynchronized(com.voidreclaimer.dust.DustData.STREAM_CODEC));
    /**
     * A Helper Drone item's cargo that can't be read (an item from a mod that has gone), as it was saved: the drone carries it again when
     * it is set down, and it reads again when its mod is back.
     */
    /**
     * The fluid a Helper Drone item's ferry had aboard when it was taken back (n1221d-ferry-fluid-drone), as the drone saved it, read or not:
     * the drone carries it again when it is set down.
     */
    public static final Supplier<DataComponentType<net.minecraft.world.item.component.CustomData>> HELPER_FLUID = COMPONENTS.registerComponentType(
            "helper_fluid", builder -> builder.persistent(net.minecraft.world.item.component.CustomData.CODEC)
                    .networkSynchronized(net.minecraft.world.item.component.CustomData.STREAM_CODEC));
    public static final Supplier<DataComponentType<net.minecraft.world.item.component.CustomData>> HELPER_CARGO = COMPONENTS.registerComponentType(
            "helper_cargo", builder -> builder.persistent(net.minecraft.world.item.component.CustomData.CODEC)
                    .networkSynchronized(net.minecraft.world.item.component.CustomData.STREAM_CODEC));
    /**
     * What a broken block kept as saved and could not read (items of a mod that has gone, L134), carried whole by the block's own item, each
     * list under the key the block saves it by: set down again, the block keeps them again, and they read again once their mod is back.
     * Absent means none. Written and read by {@link SavedStacks#carryUnread} and {@link SavedStacks#takeUnread}.
     */
    public static final Supplier<DataComponentType<net.minecraft.world.item.component.CustomData>> KEPT_UNREAD = COMPONENTS.registerComponentType(
            "kept_unread", builder -> builder.persistent(net.minecraft.world.item.component.CustomData.CODEC)
                    .networkSynchronized(net.minecraft.world.item.component.CustomData.STREAM_CODEC));
    public static final Supplier<DataComponentType<ModuleStats>> MODULE = COMPONENTS.registerComponentType("module",
            builder -> builder.persistent(ModuleStats.CODEC).networkSynchronized(ModuleStats.STREAM_CODEC));

    /**
     * What a tool module does: the id of an entry of {@code void_reclaimer:tool_module_type}. A key rather than the
     * entry itself, so items can name types registered after them.
     */
    public static final Supplier<DataComponentType<ResourceKey<ToolModuleType>>> TOOL_MODULE = COMPONENTS.registerComponentType(
            "tool_module", builder -> builder.persistent(ModCodecs.key(VoidReclaimerRegistries.TOOL_MODULE_TYPE))
                    .networkSynchronized(ResourceKey.streamCodec(VoidReclaimerRegistries.TOOL_MODULE_TYPE)));

    /** The pieces a Carved Block's item is made of, to set down again ({@code hull/Carving}). */
    public static final Supplier<DataComponentType<com.voidreclaimer.hull.Carving>> CARVING = COMPONENTS.registerComponentType("carving",
            builder -> builder.persistent(com.voidreclaimer.hull.Carving.CODEC).networkSynchronized(com.voidreclaimer.hull.Carving.STREAM_CODEC).cacheEncoding());

    /** How much a Plate Carver cuts at a click ({@code hull/CarveBrush}); absent is one piece. */
    public static final Supplier<DataComponentType<com.voidreclaimer.hull.CarveBrush>> CARVE_BRUSH = COMPONENTS.registerComponentType("carve_brush",
            builder -> builder.persistent(com.voidreclaimer.hull.CarveBrush.CODEC)
                    .networkSynchronized(net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs.enumCodec(com.voidreclaimer.hull.CarveBrush.class)));

    /** How many blocks wide the domes of a Dome Builder are ({@code hull/DomeShape#fits}); absent, or a width no dome has, is {@code DomeBuilderItem#WIDTH}. */
    public static final Supplier<DataComponentType<Integer>> DOME_WIDTH = COMPONENTS.registerComponentType("dome_width",
            builder -> builder.persistent(com.mojang.serialization.Codec.INT).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    /** The cut pieces a Plate Carver holds ({@code hull/CarverPieces}); absent is none. */
    public static final Supplier<DataComponentType<com.voidreclaimer.hull.CarverPieces>> CARVER_PIECES = COMPONENTS.registerComponentType("carver_pieces",
            builder -> builder.persistent(com.voidreclaimer.hull.CarverPieces.CODEC).networkSynchronized(com.voidreclaimer.hull.CarverPieces.STREAM_CODEC).cacheEncoding());

    /** The carved blocks a Plate Carver remembers and the one it stamps ({@code hull/CarvePatterns}; one alone, as first saved, is read too); absent is none. */
    public static final Supplier<DataComponentType<com.voidreclaimer.hull.CarvePatterns>> CARVE_PATTERN = COMPONENTS.registerComponentType("carve_pattern",
            builder -> builder.persistent(com.voidreclaimer.hull.CarvePatterns.CODEC).networkSynchronized(com.voidreclaimer.hull.CarvePatterns.STREAM_CODEC).cacheEncoding());

    private ModDataComponents() {}
}
