package com.voidreclaimer.registry;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.AsteroidBlock;
import com.voidreclaimer.core.BackupCoreBlock;
import com.voidreclaimer.dust.DustKinds;
import net.minecraft.resources.ResourceLocation;
import com.voidreclaimer.tether.TetherAnchorBlock;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(VoidReclaimer.MOD_ID);

    /** Blocks the Salvage Tool can dismantle for a dust refund: things the AI built, never natural rock. */
    /** Blocks no crash breaks. */
    public static final TagKey<Block> CRASH_PROOF = BlockTags.create(VoidReclaimer.id("crash_proof"));
    /** Blocks that close a room whatever their shape ({@code hull/AirlockRoom}): a dome's glass. A door of ours stays a way out. */
    public static final TagKey<Block> AIRTIGHT = BlockTags.create(VoidReclaimer.id("airtight"));
    /** Blocks that never close a room, though they fill a face, are in {@link #AIRTIGHT} or are a door of ours. Empty by default. */
    public static final TagKey<Block> NEVER_AIRTIGHT = BlockTags.create(VoidReclaimer.id("never_airtight"));
    /** The blocks that take a Thunderstorm's strikes harmlessly, on the ground or aboard a ship (earth/Lightning): vanilla's Lightning Rod. */
    public static final TagKey<Block> LIGHTNING_RODS = BlockTags.create(VoidReclaimer.id("lightning_rods"));
    /** Machines whose screens open from afar, over the network (far machine screens, the Antenna page's `ar1116-screens-which`). */
    public static final TagKey<Block> FAR_SCREENS = BlockTags.create(VoidReclaimer.id("far_screens"));
    /**
     * Block entities the Control Panel never lists as a row of a grid ({@code control/GridCensus}): the many small carriers a hull is made
     * of, our wired plates and conduit, our ship lights, Create's shafts and cogwheels, so they never take a row a machine needs. Every
     * other block entity takes one (the owner's answer {@code cp-row-filter}); a datapack adds any block to hide it.
     */
    public static final TagKey<Block> CONTROL_PANEL_HIDDEN = BlockTags.create(VoidReclaimer.id("control_panel_hidden"));
    /**
     * Blocks a world-standing station's grid follows past its own blocks ({@code control/CarrierWalk}, Grid part 2a, the owner's answer
     * {@code n1203g-cp2-joins-scope}): carriers joined on a face, and the blocks they touch on a face join the grid. Our cables, conduit and
     * Hull Battery, and, optionally, Create's belts, chutes, funnels and depots; a datapack adds any block. A ship's grid is its plot,
     * which already holds everything touching, so the tag changes nothing there.
     */
    public static final TagKey<Block> GRID_CARRIERS = BlockTags.create(VoidReclaimer.id("grid_carriers"));
    /**
     * Blocks whose name no rename changes ({@code control/BlockNames.rename}: the Control tab, CC's {@code setLabel}, a station's
     * {@code setName}, the Backup Core's screen): for a mod's block that a rename's round trip through its components could harm (the
     * owner's answer {@code cp-rename-guard}). Empty by default; a datapack adds a block.
     */
    public static final TagKey<Block> CONTROL_PANEL_NO_RENAME = BlockTags.create(VoidReclaimer.id("control_panel_no_rename"));
    /** Ground a Monolith's villagers dig away to build a house. Anything else in the way, they build around. */
    public static final TagKey<Block> VILLAGE_CLEARS = BlockTags.create(VoidReclaimer.id("village_clears"));
    public static final TagKey<Block> SALVAGEABLE = BlockTags.create(VoidReclaimer.id("salvageable"));
    /** Heavy parts in wrecks: only a tool that cuts heavy parts (the Heavy Salvage Tool) breaks one ({@code salvage/HeavySalvage}). */
    public static final TagKey<Block> HEAVY_SALVAGE = BlockTags.create(VoidReclaimer.id("heavy_salvage"));
    /** What a wreck tells its story with (smashed instruments, empty pod cradles, cargo racks, a crossed-out chart): designs and palettes ask this tag. */
    public static final TagKey<Block> RELIC_PROPS = BlockTags.create(VoidReclaimer.id("relic_props"));
    /**
     * Blocks an empty-handed right-click near a Nanite Swarm ghost always uses, never printing on them ({@code nanite/GhostPrint}): for a
     * block the rule gets wrong, one whose use the rule can't see. Wins over {@link #PRINTED_NEAR_GHOSTS}. Empty by default.
     */
    public static final TagKey<Block> USED_NEAR_GHOSTS = BlockTags.create(VoidReclaimer.id("used_near_ghosts"));
    /**
     * Blocks a right-click near a Nanite Swarm ghost always prints on, never using them, whatever use, block entity or menu they have
     * ({@code nanite/GhostPrint}). By default the hull plates with painted sides.
     */
    public static final TagKey<Block> PRINTED_NEAR_GHOSTS = BlockTags.create(VoidReclaimer.id("printed_near_ghosts"));
    /**
     * Blocks a right-click does something to only with the right item in hand, so an empty hand on one is free for the Waker ({@code nanite/GhostPrint}).
     * By default our glass, domes, cover frames, markings and plates with painted sides, which take a dye or a cover.
     */
    public static final TagKey<Block> USED_WITH_ITEMS_ONLY = BlockTags.create(VoidReclaimer.id("used_with_items_only"));
    /**
     * Blocks a Create Display Link can read as a "Device readout" (name, stored energy and tank), through {@code compat.create.DeviceDisplaySource}.
     * Ours with a Forge Energy buffer or a tank are in it by default; a pack or an addon adds any mod's block that has one.
     */
    public static final TagKey<Block> DISPLAY_READABLE = BlockTags.create(VoidReclaimer.id("display_readable"));
    /**
     * Blocks a Create Display Link can read as a "Machine readout" (the Helm's state, a machine's progress), through
     * {@code compat.create.MachineDisplaySource}. Ours that a Holo Projector has a readout for are in it by default; a block of a pack or an
     * addon in it says "No reading", since the source reads only our own machines.
     */
    public static final TagKey<Block> DISPLAY_MACHINES = BlockTags.create(VoidReclaimer.id("display_machines"));

    /** Cheap, light silicate build block; the first thing the AI can build in the void. */
    /** Our airship cloth. Aeronautics goes by the tag {@code aeronautics:envelope}: that is what holds its gas and weighs next to nothing. */
    public static final DeferredBlock<Block> AIRSHIP_ENVELOPE = BLOCKS.registerSimpleBlock("airship_envelope",
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(0.8f).sound(SoundType.WOOL));
    /** A light hull for what hangs under an envelope: light through the tag {@code sable:light}. */
    public static final DeferredBlock<Block> GONDOLA_HULL = BLOCKS.<Block>registerBlock("gondola_hull", com.voidreclaimer.blockwear.WearingBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5f, 3.0f).sound(SoundType.WOOD));
    public static final DeferredBlock<com.voidreclaimer.ship.AirshipPropellerBlock> AIRSHIP_PROPELLER = BLOCKS.registerBlock("airship_propeller",
            com.voidreclaimer.ship.AirshipPropellerBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 3.0f).noOcclusion().sound(SoundType.COPPER));
    public static final DeferredBlock<com.voidreclaimer.ship.BioEngineBlock> BIO_ENGINE = BLOCKS.registerBlock("bio_engine",
            com.voidreclaimer.ship.BioEngineBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(3.0f, 6.0f).sound(SoundType.COPPER));
    public static final DeferredBlock<Block> SCAFFOLD = BLOCKS.registerSimpleBlock("scaffold",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(0.8f).sound(SoundType.COPPER_GRATE));

    /** The burnt, glassy crust that covers ruined Earth. Terraforming turns it back into soil. */
    public static final DeferredBlock<Block> ASHEN_SLAG = BLOCKS.registerSimpleBlock("ashen_slag",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.2f).sound(SoundType.BASALT));

    /** Frame of the Atmospheric Portal: build a flat rectangle of these and light it with a Portal Igniter. */
    public static final DeferredBlock<Block> PORTAL_FRAME = BLOCKS.registerSimpleBlock("portal_frame",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(3.0f, 8.0f).sound(SoundType.COPPER).requiresCorrectToolForDrops());

    /** The pane inside a lit frame. Not an item. */
    public static final DeferredBlock<com.voidreclaimer.earth.AtmosphericPortalBlock> ATMOSPHERIC_PORTAL = BLOCKS.registerBlock("atmospheric_portal",
            com.voidreclaimer.earth.AtmosphericPortalBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).noCollission().noOcclusion().strength(-1.0f)
                    .sound(SoundType.GLASS).lightLevel(state -> 11).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).noLootTable());

    /** Every piece of a station tube, for the one weight they share on a ship. */
    public static final TagKey<Block> TUBE_PIECES = BlockTags.create(VoidReclaimer.id("tube_pieces"));
    /** Blocks that may form an Atmospheric Portal's frame: the Portal Frame by default. */
    public static final TagKey<Block> PORTAL_FRAMES = BlockTags.create(VoidReclaimer.id("portal_frame"));
    /** Blocks that may form a Spire tower's frame. */
    public static final TagKey<Block> SPIRE_FRAME = BlockTags.create(VoidReclaimer.id("spire_frame"));
    /** Blocks a Matter Extractor's casing is made of (black holes Phase 6): the launch frame blocks by default, as a Spire's tower. */
    public static final TagKey<Block> MATTER_EXTRACTOR_FRAME = BlockTags.create(VoidReclaimer.id("matter_extractor_frame"));
    /** Rotation sources that can charge a Shield Pylon: the Quantum Receiver (the owner's answer of 2026-11-02). A pack can add others. */
    public static final TagKey<Block> PYLON_DRIVERS = BlockTags.create(VoidReclaimer.id("pylon_drivers"));
    /** The controller of a Spire tower: fires the Genesis Pulse that rewrites ruined ground around it. */
    public static final DeferredBlock<com.voidreclaimer.terraform.SpireBlock> TERRAFORMING_SPIRE = BLOCKS.registerBlock("terraforming_spire",
            com.voidreclaimer.terraform.SpireBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).strength(3.0f, 8.0f).sound(SoundType.COPPER).lightLevel(state -> 8).noOcclusion());
    /** The invisible blocks that fill a Spire tower's column while it stands. */
    public static final DeferredBlock<com.voidreclaimer.terraform.SpireColumnBlock> SPIRE_COLUMN =
            BLOCKS.registerBlock("spire_column", com.voidreclaimer.terraform.SpireColumnBlock::new,
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(2.0f, 6.0f).sound(SoundType.METAL).noOcclusion().noLootTable()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    /** Pushes a block ship: burns fuel, needs a shaft, redstone is the throttle. Its stress impact is in {@code MachineSetup}. */
    public static final DeferredBlock<com.voidreclaimer.ship.ChemicalThrusterBlock> CHEMICAL_THRUSTER = BLOCKS.registerBlock("chemical_thruster",
            com.voidreclaimer.ship.ChemicalThrusterBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3.0f, 6.0f).sound(SoundType.COPPER).noOcclusion());

    /** Pushes a block ship on Forge Energy: weak but needs no fuel or shaft; redstone is the throttle. */
    public static final DeferredBlock<com.voidreclaimer.ship.IonThrusterBlock> ION_THRUSTER = BLOCKS.registerBlock("ion_thruster",
            com.voidreclaimer.ship.IonThrusterBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(3.0f, 6.0f).sound(SoundType.COPPER).lightLevel(state -> 3).noOcclusion());

    /** The Reaction Wheel Gyroscope placed: it turns a ship for Forge Energy, with no thrust. Its item is a material, {@code ModMaterials.REACTION_WHEEL_GYROSCOPE}. */
    public static final DeferredBlock<com.voidreclaimer.ship.GyroscopeBlock> GYROSCOPE = BLOCKS.registerBlock("reaction_wheel_gyroscope",
            com.voidreclaimer.ship.GyroscopeBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(2.0f, 6.0f).sound(SoundType.COPPER).noOcclusion());

    /** The RCS Thruster placed: a small Forge Energy jet for fine rotation. Its item is a material, {@code ModMaterials.RCS_THRUSTER}. */
    public static final DeferredBlock<com.voidreclaimer.ship.RcsThrusterBlock> RCS_THRUSTER = BLOCKS.registerBlock("rcs_thruster",
            com.voidreclaimer.ship.RcsThrusterBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(2.0f, 6.0f).sound(SoundType.COPPER).noOcclusion());

    /** The pilot's chair: sit to fly the ship it is built into. GeckoLib model. */
    public static final DeferredBlock<com.voidreclaimer.ship.HelmBlock> HELM = BLOCKS.registerBlock("helm",
            com.voidreclaimer.ship.HelmBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_GREEN).strength(2.5f, 6.0f).sound(SoundType.COPPER).noOcclusion());

    /** A second chair for the bridge: its sitter sees what the pilot sees, and can be handed the controls. */
    public static final DeferredBlock<com.voidreclaimer.ship.CrewStationBlock> CREW_STATION = BLOCKS.registerBlock("crew_station",
            com.voidreclaimer.ship.CrewStationBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_GREEN).strength(2.5f, 6.0f).sound(SoundType.COPPER).noOcclusion());

    /** The chair's upper half: nothing to see or hit, only something for a click to find. No item: a Helm makes its own. */
    public static final DeferredBlock<com.voidreclaimer.ship.HelmTopBlock> HELM_TOP = BLOCKS.registerBlock("helm_top",
            com.voidreclaimer.ship.HelmTopBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_GREEN).strength(2.5f, 6.0f).sound(SoundType.COPPER).noCollission().noLootTable()
                    .replaceable().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));

    /** The heart of a station: assembles its hull into a Sable ship, names it, holds a shared chest. */
    public static final DeferredBlock<com.voidreclaimer.station.StationCoreBlock> STATION_CORE = BLOCKS.registerBlock("station_core",
            com.voidreclaimer.station.StationCoreBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(3.0f, 8.0f).sound(SoundType.COPPER).lightLevel(state -> 6));

    /** The small starter station core: assembles a small station of up to 2,000 blocks round it. */
    public static final DeferredBlock<com.voidreclaimer.station.StationAnchorBlock> STATION_ANCHOR = BLOCKS.registerBlock("station_anchor",
            com.voidreclaimer.station.StationAnchorBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3.0f, 8.0f).sound(SoundType.COPPER).lightLevel(state -> 4));

    /** Holds a visiting ship against a station: docks what touches its face while powered. */
    public static final DeferredBlock<com.voidreclaimer.station.DockingClampBlock> DOCKING_CLAMP = BLOCKS.registerBlock("docking_clamp",
            com.voidreclaimer.station.DockingClampBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3.0f, 8.0f).sound(SoundType.COPPER).noOcclusion());

    /** A hangar's floor: cradles side by side draw in a small ship over them and hold it docked. */
    public static final DeferredBlock<com.voidreclaimer.station.HangarCradleBlock> HANGAR_CRADLE = BLOCKS.registerBlock("hangar_cradle",
            com.voidreclaimer.station.HangarCradleBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3.0f, 8.0f).sound(SoundType.COPPER).noOcclusion()
                    .lightLevel(state -> state.getValue(com.voidreclaimer.station.HangarCradleBlock.LIGHT).glow()));

    /** The Repair Bay's controller: forms a bay when Repair Bay Frame closes the 12 edges of a box it stands on. */
    public static final DeferredBlock<com.voidreclaimer.station.RepairBayBlock> REPAIR_BAY = BLOCKS.registerBlock("repair_bay",
            com.voidreclaimer.station.RepairBayBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3.0f, 8.0f).sound(SoundType.COPPER));

    /** The Repair Bay's frame, along the edges of its box; no block entity. */
    public static final DeferredBlock<com.voidreclaimer.station.RepairBayFrameBlock> REPAIR_BAY_FRAME = BLOCKS.registerBlock("repair_bay_frame",
            com.voidreclaimer.station.RepairBayFrameBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3.0f, 8.0f).sound(SoundType.COPPER));

    /** Built into a ship or station, locks to another ship touching its face while on (redstone or a computer), by a fixed joint. */
    public static final DeferredBlock<com.voidreclaimer.ship.MagClampBlock> MAG_CLAMP = BLOCKS.registerBlock("mag_clamp",
            com.voidreclaimer.ship.MagClampBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3.0f, 8.0f).sound(SoundType.COPPER).noOcclusion());

    /** Built into a ship, grabs the rock its face touches while powered, and tows it. */
    public static final DeferredBlock<com.voidreclaimer.asteroid.AsteroidTugBlock> ASTEROID_TUG = BLOCKS.registerBlock("asteroid_tug",
            com.voidreclaimer.asteroid.AsteroidTugBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3.0f, 8.0f).sound(SoundType.COPPER));

    /** Where a player leaves the main body to run a shell. */
    public static final DeferredBlock<com.voidreclaimer.link.UplinkSeatBlock> UPLINK_SEAT = BLOCKS.registerBlock("uplink_seat",
            com.voidreclaimer.link.UplinkSeatBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(3.0f, 8.0f).sound(SoundType.COPPER).noOcclusion());

    /** Calls villagers back to a healed sector, on Forge Energy. */
    public static final DeferredBlock<com.voidreclaimer.monolith.MonolithBlock> DATA_MONOLITH = BLOCKS.registerBlock("data_monolith",
            com.voidreclaimer.monolith.MonolithBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(5.0f, 12.0f).sound(SoundType.AMETHYST)
                    .lightLevel(state -> state.getValue(com.voidreclaimer.monolith.MonolithBlock.LIT) ? 10 : 0));

    /** Fires a crate of up to 27 stacks at a Railgun Catcher. */
    public static final DeferredBlock<com.voidreclaimer.railgun.RailgunBlock> CARGO_RAILGUN = BLOCKS.registerBlock("cargo_railgun",
            properties -> new com.voidreclaimer.railgun.RailgunBlock(properties, com.voidreclaimer.railgun.CargoRailgunBlockEntity::new),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3.5f, 9.0f).sound(SoundType.NETHERITE_BLOCK).noOcclusion());
    /** Catches what a Cargo Railgun fires, and holds it for funnels and pipes. */
    public static final DeferredBlock<com.voidreclaimer.railgun.RailgunBlock> RAILGUN_CATCHER = BLOCKS.registerBlock("railgun_catcher",
            properties -> new com.voidreclaimer.railgun.RailgunBlock(properties, com.voidreclaimer.railgun.RailgunCatcherBlockEntity::new),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3.5f, 9.0f).sound(SoundType.NETHERITE_BLOCK).noOcclusion());
    /** Fires Remote Shells and Relays to far places, once it has enough coils. */
    public static final DeferredBlock<com.voidreclaimer.probe.ProbeLauncherBlock> PROBE_LAUNCHER = BLOCKS.registerBlock("probe_launcher",
            com.voidreclaimer.probe.ProbeLauncherBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3.5f, 9.0f).sound(SoundType.NETHERITE_BLOCK).noOcclusion());

    /** What a probe lands in. It opens, and its payload comes out; there is no item, and it drops nothing. */
    public static final DeferredBlock<com.voidreclaimer.probe.ProbeCapsuleBlock> PROBE_CAPSULE = BLOCKS.registerBlock("probe_capsule",
            com.voidreclaimer.probe.ProbeCapsuleBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(2.0f, 6.0f).sound(SoundType.NETHERITE_BLOCK).noOcclusion().noLootTable());

    /** The skin of a ship that fled Earth. */
    public static final DeferredBlock<Block> RELIC_HULL = BLOCKS.registerSimpleBlock("relic_hull",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_GRAY).strength(4.0f, 9.0f).sound(SoundType.NETHERITE_BLOCK));
    /** A seat from a ship that fled Earth. */
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> RELIC_SEAT = BLOCKS.registerBlock("relic_seat",
            properties -> new net.minecraft.world.level.block.StairBlock(RELIC_HULL.get().defaultBlockState(), properties),
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).strength(1.5f, 3.0f).sound(SoundType.WOOL));
    /** The shell of an earlier AI. */
    public static final DeferredBlock<Block> RELIC_CASING = BLOCKS.registerSimpleBlock("relic_casing",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(4.0f, 9.0f).sound(SoundType.NETHERITE_BLOCK));
    /** Dead sensors from an earlier AI. */
    public static final DeferredBlock<Block> RELIC_ARRAY = BLOCKS.registerSimpleBlock("relic_array",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(2.5f, 6.0f).sound(SoundType.COPPER_GRATE));
    /** Instruments smashed where they stood. A story prop: no state, worth one scrap. */
    public static final DeferredBlock<Block> RELIC_SMASHED_INSTRUMENTS = BLOCKS.registerSimpleBlock("relic_smashed_instruments",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(2.0f, 6.0f).sound(SoundType.COPPER_GRATE).noOcclusion());
    /** A cradle whose escape pod is gone. A story prop: no state, worth one scrap. */
    public static final DeferredBlock<Block> RELIC_POD_CRADLE = BLOCKS.registerSimpleBlock("relic_pod_cradle",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_GRAY).strength(2.0f, 6.0f).sound(SoundType.NETHERITE_BLOCK).noOcclusion());
    /** A rack for cargo, half loaded or empty. A story prop: no state, worth one scrap. */
    public static final DeferredBlock<Block> RELIC_CARGO_RACK = BLOCKS.registerSimpleBlock("relic_cargo_rack",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(2.0f, 6.0f).sound(SoundType.CHAIN).noOcclusion());
    /** A chart of worlds, each one crossed out. A story prop: no state, worth one scrap. */
    public static final DeferredBlock<Block> RELIC_CROSSED_CHART = BLOCKS.registerSimpleBlock("relic_crossed_chart",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(2.0f, 6.0f).sound(SoundType.WOOL).noOcclusion());
    /** A wreck's nav light, still blinking (its texture blinks; its light stays, so no relighting). One of {@code relic/WreckLights}' kinds. */
    public static final DeferredBlock<Block> WRECK_NAV_LIGHT = BLOCKS.registerSimpleBlock("wreck_nav_light",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(1.5f, 3.0f).sound(SoundType.GLASS).lightLevel(state -> 7));
    /** A wreck's emergency light, still red. */
    public static final DeferredBlock<Block> WRECK_EMERGENCY_LIGHT = BLOCKS.registerSimpleBlock("wreck_emergency_light",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(1.5f, 3.0f).sound(SoundType.GLASS).lightLevel(state -> 10));
    /** A wreck's failing electrics, throwing sparks. */
    public static final DeferredBlock<com.voidreclaimer.relic.WreckSparksBlock> WRECK_SPARKS = BLOCKS.registerBlock("wreck_sparks",
            com.voidreclaimer.relic.WreckSparksBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(2.0f, 6.0f).sound(SoundType.COPPER_GRATE).lightLevel(state -> 4));
    /**
     * The door of a wreck's locked room (wreck-locked-room): only waking the wreck opens it from outside. As hard as a heavy part and no
     * tool's to salvage, and it drops nothing. Not {@code noOcclusion}: closed, it is a whole block and lets no light through.
     */
    public static final DeferredBlock<com.voidreclaimer.relic.WreckDoorBlock> WRECK_DOOR = BLOCKS.registerBlock("wreck_door",
            com.voidreclaimer.relic.WreckDoorBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(50.0f, 1200.0f).sound(SoundType.NETHERITE_BLOCK).noLootTable());
    /**
     * Heavy parts in ship wrecks (IDEA-008, rows n1207c-heavy-what and n1207c-heavy-gives): only the Heavy Salvage Tool cuts one free
     * ({@code #void_reclaimer:heavy_salvage}); it gives rare components and now and then an artifact part, dropped where it stood. As hard
     * as obsidian and as hard to blow up, so nothing but the cutter takes one apart.
     */
    public static final DeferredBlock<Block> ENGINE_ASSEMBLY = BLOCKS.registerSimpleBlock("engine_assembly",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(50.0f, 1200.0f).sound(SoundType.NETHERITE_BLOCK));
    public static final DeferredBlock<Block> REACTOR_HOUSING = BLOCKS.registerSimpleBlock("reactor_housing",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(50.0f, 1200.0f).sound(SoundType.NETHERITE_BLOCK));
    public static final DeferredBlock<Block> CARGO_CRANE = BLOCKS.registerSimpleBlock("cargo_crane",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(50.0f, 1200.0f).sound(SoundType.NETHERITE_BLOCK));
    /** What's left of a wreck's stores. */
    public static final DeferredBlock<com.voidreclaimer.relic.RelicLockerBlock> RELIC_LOCKER = BLOCKS.registerBlock("relic_locker",
            com.voidreclaimer.relic.RelicLockerBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(3.0f, 9.0f).sound(SoundType.NETHERITE_BLOCK));
    /** A wreck's memory, still in its housing. */
    public static final DeferredBlock<com.voidreclaimer.relic.RelicCoreBlock> RELIC_CORE = BLOCKS.registerBlock("relic_core",
            com.voidreclaimer.relic.RelicCoreBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.DIAMOND).strength(3.0f, 9.0f).sound(SoundType.AMETHYST).lightLevel(state -> 4).noLootTable());

    /** A pylon of the Climate Shield, one to each corner sector of the planet. */
    public static final DeferredBlock<com.voidreclaimer.shield.PylonBlock> SHIELD_PYLON = BLOCKS.registerBlock("shield_pylon",
            com.voidreclaimer.shield.PylonBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(5.0f, 12.0f).sound(SoundType.AMETHYST));

    /** What a pylon is raised from, a block at a time. */
    public static final DeferredBlock<com.voidreclaimer.shield.PylonStoneBlock> PYLON_STONE = BLOCKS.registerBlock("pylon_stone",
            com.voidreclaimer.shield.PylonStoneBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(5.0f, 12.0f).sound(SoundType.DEEPSLATE_TILES));

    /** What a Data Monolith is raised from, a block at a time. */
    public static final DeferredBlock<com.voidreclaimer.monolith.MonolithStoneBlock> MONOLITH_STONE = BLOCKS.registerBlock("monolith_stone",
            com.voidreclaimer.monolith.MonolithStoneBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(5.0f, 12.0f).sound(SoundType.DEEPSLATE_TILES));

    /** Charges Helper Drones nearby, on Forge Energy. */
    public static final DeferredBlock<com.voidreclaimer.machine.HeaterBlock> HEATER = BLOCKS.registerBlock("heater",
            com.voidreclaimer.machine.HeaterBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(2.0f, 6.0f).sound(SoundType.COPPER)
                    .lightLevel(com.voidreclaimer.machine.HeaterBlock::light));
    /** Crafting in space, from what the body carries, on body energy. */
    public static final DeferredBlock<com.voidreclaimer.fabricator.FabricatorBlock> FABRICATOR = BLOCKS.registerBlock("fabricator",
            com.voidreclaimer.fabricator.FabricatorBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3.0f, 6.0f).sound(SoundType.NETHERITE_BLOCK).noOcclusion());
    /** Carries a Fabricator's storage link along, so the containers touching a run of these count as touching it (b1116-storage-cable). */
    public static final DeferredBlock<com.voidreclaimer.fabricator.StorageLinkCableBlock> STORAGE_LINK_CABLE = BLOCKS.registerBlock("storage_link_cable",
            com.voidreclaimer.fabricator.StorageLinkCableBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.5f, 6.0f).sound(SoundType.METAL).noOcclusion());
    /** A plate on a container, with a Create filter slot saying what the container is for (storage sorting, the owner's answers of 2026-12-21). */
    public static final DeferredBlock<com.voidreclaimer.fabricator.StorageLabelBlock> STORAGE_LABEL = BLOCKS.registerBlock("storage_label",
            com.voidreclaimer.fabricator.StorageLabelBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.5f, 6.0f).sound(SoundType.METAL).noOcclusion());
    /** Dust held outside any body, which a Fabricator pays jobs from (the owner's answer of 2026-11-14). */
    public static final DeferredBlock<com.voidreclaimer.dust.DustTankBlock> DUST_TANK = BLOCKS.registerBlock("dust_tank",
            com.voidreclaimer.dust.DustTankBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3.0f, 6.0f).sound(SoundType.NETHERITE_BLOCK));
    /** Prints a deployed schematic from the storage beside it, on Forge Energy (the owner's answers of 2026-11-15). */
    public static final DeferredBlock<com.voidreclaimer.blueprint.BlueprintPrinterBlock> BLUEPRINT_PRINTER = BLOCKS.registerBlock("blueprint_printer",
            com.voidreclaimer.blueprint.BlueprintPrinterBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(3.0f, 6.0f).sound(SoundType.NETHERITE_BLOCK));
    public static final DeferredBlock<com.voidreclaimer.helper.ChargingPadBlock> CHARGING_PAD = BLOCKS.registerBlock("charging_pad",
            com.voidreclaimer.helper.ChargingPadBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(2.0f, 6.0f).sound(SoundType.COPPER).noOcclusion());

    /** Gravity again in a sphere around it, toward itself or onto the face it stands on, on Forge Energy. */
    public static final DeferredBlock<com.voidreclaimer.station.GravityGeneratorBlock> GRAVITY_GENERATOR = BLOCKS.registerBlock("gravity_generator",
            com.voidreclaimer.station.GravityGeneratorBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3.0f, 8.0f).sound(SoundType.COPPER)
                    .lightLevel(state -> state.getValue(com.voidreclaimer.station.GravityGeneratorBlock.LIT) ? 9 : 0));
    /** Artificial Mass: on Forge Energy, gravity fields pull on it and so on its ship (Track G4). */
    public static final DeferredBlock<com.voidreclaimer.station.ArtificialMassBlock> ARTIFICIAL_MASS = BLOCKS.registerBlock("artificial_mass",
            com.voidreclaimer.station.ArtificialMassBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3.0f, 8.0f).sound(SoundType.COPPER)
                    .lightLevel(state -> state.getValue(com.voidreclaimer.station.ArtificialMassBlock.LIT) ? 6 : 0));
    /** Passes an Uplink Seat's signal on, on Forge Energy. */
    public static final DeferredBlock<com.voidreclaimer.link.RelayBlock> RELAY = BLOCKS.registerBlock("relay",
            com.voidreclaimer.link.RelayBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(3.0f, 8.0f).sound(SoundType.COPPER)
                    .lightLevel(state -> state.getValue(com.voidreclaimer.link.RelayBlock.LIT) ? 7 : 0).noOcclusion());

    /** Shows text from programs or a built-in readout in the air above itself. */
    public static final DeferredBlock<com.voidreclaimer.display.HoloProjectorBlock> HOLO_PROJECTOR = BLOCKS.registerBlock("holo_projector",
            com.voidreclaimer.display.HoloProjectorBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(2.0f, 6.0f).sound(SoundType.COPPER).lightLevel(state -> 5).noOcclusion());

    /** Lists the vessels in reach, nearest first, for a CC: Tweaked computer: name, place, speed, size. On Forge Energy, a scan at a time. */
    public static final DeferredBlock<com.voidreclaimer.station.VesselSensorBlock> VESSEL_SENSOR = BLOCKS.registerBlock("vessel_sensor",
            com.voidreclaimer.station.VesselSensorBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(2.0f, 6.0f).sound(SoundType.COPPER));

    /** Leash point and recall target for the AI. */
    public static final DeferredBlock<TetherAnchorBlock> TETHER_ANCHOR = BLOCKS.registerBlock("tether_anchor", TetherAnchorBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(1.5f).sound(SoundType.COPPER).lightLevel(state -> 4).noOcclusion());

    /** Reads the sky for a CC: Tweaked computer: the dust cloud here, space weather on the way, the Dyson Sphere's tier. Plain block, no power. */
    public static final DeferredBlock<Block> SKY_SENSOR = BLOCKS.registerSimpleBlock("sky_sensor",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(2.0f, 6.0f).sound(SoundType.COPPER));

    /** Lists the ore in reach, nearest first, for a CC: Tweaked computer: the Ore Prospector's reading as a block. Plain block, no power. */
    public static final DeferredBlock<Block> SURVEY_SCANNER = BLOCKS.registerSimpleBlock("survey_scanner",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).strength(2.0f, 6.0f).sound(SoundType.COPPER));

    /** Respawn point picked on the death screen. */
    public static final DeferredBlock<BackupCoreBlock> BACKUP_CORE = BLOCKS.registerBlock("backup_core", BackupCoreBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(2.0f).sound(SoundType.COPPER).lightLevel(state -> 7));

    /** Every asteroid block: only the Mechanical Drill and the Matter Harvester break them. */
    public static final TagKey<Block> ASTEROID_BLOCKS = BlockTags.create(VoidReclaimer.id("asteroid_blocks"));
    /**
     * The blocks a drifting rock may be made of (asteroid/DriftingRocks): a small rock with any other block in it, or one beside it, stays
     * where it is. Every asteroid block, at first.
     */
    public static final TagKey<Block> DRIFTING_ROCK = BlockTags.create(VoidReclaimer.id("drifting_rock"));
    /**
     * The blocks a drifting rock carries off when they touch it (asteroid/DriftingRocks), where any other block beside it keeps it still:
     * snow layers, which settle on rocks high in deep space while it rains, at first.
     */
    public static final TagKey<Block> DRIFTS_ALONG = BlockTags.create(VoidReclaimer.id("drifts_along"));

    public static final DeferredBlock<AsteroidBlock> ASTEROID_SILICATE = asteroid("asteroid_silicate", DustKinds.SILICATE, MapColor.STONE);
    public static final DeferredBlock<AsteroidBlock> ASTEROID_ICE = asteroid("asteroid_ice", DustKinds.ICE, MapColor.ICE);
    public static final DeferredBlock<AsteroidBlock> ASTEROID_CARBON = asteroid("asteroid_carbon", DustKinds.CARBON, MapColor.COLOR_BLACK);
    public static final DeferredBlock<AsteroidBlock> ASTEROID_METALLIC = asteroid("asteroid_metallic", DustKinds.METALLIC, MapColor.RAW_IRON);
    /** Glowing crystal clusters, one for each built-in kind, grown rarely against an asteroid's rock (asteroid-crystals). */
    public static final DeferredBlock<com.voidreclaimer.asteroid.AsteroidCrystalBlock> CRYSTAL_SILICATE = crystal("crystal_silicate", DustKinds.SILICATE, MapColor.COLOR_ORANGE);
    public static final DeferredBlock<com.voidreclaimer.asteroid.AsteroidCrystalBlock> CRYSTAL_ICE = crystal("crystal_ice", DustKinds.ICE, MapColor.ICE);
    public static final DeferredBlock<com.voidreclaimer.asteroid.AsteroidCrystalBlock> CRYSTAL_CARBON = crystal("crystal_carbon", DustKinds.CARBON, MapColor.COLOR_PURPLE);
    public static final DeferredBlock<com.voidreclaimer.asteroid.AsteroidCrystalBlock> CRYSTAL_METALLIC = crystal("crystal_metallic", DustKinds.METALLIC, MapColor.COLOR_LIGHT_GRAY);
    /** Rock with ore in it. */
    public static final TagKey<Block> ASTEROID_ORES = BlockTags.create(VoidReclaimer.id("asteroid_ores"));
    /** The ores a rock shower's rocks carry: the early ones, those in rocks of any size (the owner's answer on n1219d-q-shower-ore). */
    public static final TagKey<Block> SHOWER_ORES = BlockTags.create(VoidReclaimer.id("shower_ores"));
    /** Rock that gives more dust when ground up. */
    public static final TagKey<Block> RICH_ROCK = BlockTags.create(VoidReclaimer.id("rich_rock"));
    /** What an Ore Prospector marks. */
    public static final TagKey<Block> PROSPECTED = BlockTags.create(VoidReclaimer.id("prospected"));
    public static final DeferredBlock<AsteroidBlock> ASTEROID_IRON_ORE = asteroid("asteroid_iron_ore", DustKinds.METALLIC, MapColor.RAW_IRON);
    public static final DeferredBlock<AsteroidBlock> ASTEROID_COPPER_ORE = asteroid("asteroid_copper_ore", DustKinds.SILICATE, MapColor.COLOR_ORANGE);
    public static final DeferredBlock<AsteroidBlock> ASTEROID_ZINC_ORE = asteroid("asteroid_zinc_ore", DustKinds.SILICATE, MapColor.COLOR_LIGHT_GRAY);
    public static final DeferredBlock<AsteroidBlock> ASTEROID_GOLD_ORE = asteroid("asteroid_gold_ore", DustKinds.METALLIC, MapColor.GOLD);
    public static final DeferredBlock<AsteroidBlock> ASTEROID_COAL_ORE = asteroid("asteroid_coal_ore", DustKinds.CARBON, MapColor.COLOR_BLACK);
    public static final DeferredBlock<AsteroidBlock> ASTEROID_LEAD_ORE = asteroid("asteroid_lead_ore", DustKinds.CARBON, MapColor.COLOR_GRAY);
    public static final DeferredBlock<AsteroidBlock> ASTEROID_NICKEL_ORE = asteroid("asteroid_nickel_ore", DustKinds.METALLIC, MapColor.METAL);
    public static final DeferredBlock<AsteroidBlock> ASTEROID_LITHIUM_ORE = asteroid("asteroid_lithium_ore", DustKinds.ICE, MapColor.COLOR_LIGHT_BLUE);
    public static final DeferredBlock<AsteroidBlock> ASTEROID_VOID_ALLOY_ORE = asteroid("asteroid_void_alloy_ore", DustKinds.METALLIC, MapColor.COLOR_PURPLE);
    // Redstone and Nether Quartz break the Electron Tube circle; platinum is Create Propulsion's, and space had none.
    public static final DeferredBlock<AsteroidBlock> ASTEROID_REDSTONE_ORE = asteroid("asteroid_redstone_ore", DustKinds.METALLIC, MapColor.FIRE);
    public static final DeferredBlock<AsteroidBlock> ASTEROID_QUARTZ_ORE = asteroid("asteroid_quartz_ore", DustKinds.SILICATE, MapColor.QUARTZ);
    public static final DeferredBlock<AsteroidBlock> ASTEROID_PLATINUM_ORE = asteroid("asteroid_platinum_ore", DustKinds.METALLIC, MapColor.METAL);

    /**
     * An asteroid version of a block from the world or a required mod, drawn with that block's own texture. It follows asteroid rules: a drill
     * grinds it to its kind's dust, and the Matter Harvester takes it out as {@code drop}, the real block (Powder Snow as a bucket of it).
     */
    public record AsteroidStone(String name, ResourceLocation kind, MapColor color, ResourceLocation drop, ResourceLocation texture) {
        public String id() {
            return "asteroid_" + name;
        }
    }

    /** The stones, ice and snow of the owner's list of 2026-11-04. Their veins are in {@code BuiltinVeins}. */
    public static final java.util.List<AsteroidStone> STONE_TYPES = java.util.List.of(
            new AsteroidStone("granite", DustKinds.SILICATE, MapColor.DIRT, ResourceLocation.parse("minecraft:granite"), ResourceLocation.parse("minecraft:block/granite")),
            new AsteroidStone("diorite", DustKinds.SILICATE, MapColor.QUARTZ, ResourceLocation.parse("minecraft:diorite"), ResourceLocation.parse("minecraft:block/diorite")),
            new AsteroidStone("andesite", DustKinds.SILICATE, MapColor.STONE, ResourceLocation.parse("minecraft:andesite"), ResourceLocation.parse("minecraft:block/andesite")),
            new AsteroidStone("tuff", DustKinds.SILICATE, MapColor.TERRACOTTA_GRAY, ResourceLocation.parse("minecraft:tuff"), ResourceLocation.parse("minecraft:block/tuff")),
            new AsteroidStone("calcite", DustKinds.SILICATE, MapColor.TERRACOTTA_WHITE, ResourceLocation.parse("minecraft:calcite"), ResourceLocation.parse("minecraft:block/calcite")),
            new AsteroidStone("deepslate", DustKinds.METALLIC, MapColor.DEEPSLATE, ResourceLocation.parse("minecraft:deepslate"), ResourceLocation.parse("minecraft:block/deepslate")),
            new AsteroidStone("asurine", DustKinds.SILICATE, MapColor.COLOR_BLUE, ResourceLocation.parse("create:asurine"), ResourceLocation.parse("create:block/palettes/stone_types/natural/asurine_0")),
            new AsteroidStone("veridium", DustKinds.SILICATE, MapColor.COLOR_GREEN, ResourceLocation.parse("create:veridium"), ResourceLocation.parse("create:block/palettes/stone_types/natural/veridium_0")),
            new AsteroidStone("limestone", DustKinds.SILICATE, MapColor.SAND, ResourceLocation.parse("create:limestone"), ResourceLocation.parse("create:block/palettes/stone_types/limestone")),
            new AsteroidStone("crimsite", DustKinds.METALLIC, MapColor.COLOR_RED, ResourceLocation.parse("create:crimsite"), ResourceLocation.parse("create:block/palettes/stone_types/natural/crimsite_0")),
            new AsteroidStone("ochrum", DustKinds.METALLIC, MapColor.TERRACOTTA_YELLOW, ResourceLocation.parse("create:ochrum"), ResourceLocation.parse("create:block/palettes/stone_types/natural/ochrum_0")),
            new AsteroidStone("scoria", DustKinds.CARBON, MapColor.COLOR_BROWN, ResourceLocation.parse("create:scoria"), ResourceLocation.parse("create:block/palettes/stone_types/scoria")),
            new AsteroidStone("scorchia", DustKinds.CARBON, MapColor.COLOR_BLACK, ResourceLocation.parse("create:scorchia"), ResourceLocation.parse("create:block/palettes/stone_types/scorchia")),
            new AsteroidStone("bauxite", DustKinds.METALLIC, MapColor.COLOR_ORANGE, ResourceLocation.parse("tfmg:bauxite"), ResourceLocation.parse("tfmg:block/palettes/stone_types/natural/bauxite_0")),
            new AsteroidStone("galena", DustKinds.METALLIC, MapColor.COLOR_GRAY, ResourceLocation.parse("tfmg:galena"), ResourceLocation.parse("tfmg:block/palettes/stone_types/natural/galena_0")),
            new AsteroidStone("lignite", DustKinds.CARBON, MapColor.COLOR_BLACK, ResourceLocation.parse("tfmg:lignite"), ResourceLocation.parse("tfmg:block/lignite")),
            new AsteroidStone("sulfur", DustKinds.CARBON, MapColor.COLOR_YELLOW, ResourceLocation.parse("tfmg:sulfur"), ResourceLocation.parse("tfmg:block/sulfur")),
            new AsteroidStone("clear_ice", DustKinds.ICE, MapColor.ICE, ResourceLocation.parse("minecraft:ice"), ResourceLocation.parse("minecraft:block/ice")),
            new AsteroidStone("packed_ice", DustKinds.ICE, MapColor.ICE, ResourceLocation.parse("minecraft:packed_ice"), ResourceLocation.parse("minecraft:block/packed_ice")),
            new AsteroidStone("snow", DustKinds.ICE, MapColor.SNOW, ResourceLocation.parse("minecraft:snow_block"), ResourceLocation.parse("minecraft:block/snow")),
            new AsteroidStone("powder_snow", DustKinds.ICE, MapColor.SNOW, ResourceLocation.parse("minecraft:powder_snow_bucket"), ResourceLocation.parse("minecraft:block/powder_snow"))
    );
    /** One grade of hull plating's blocks ({@code hull/HullGrade}): {@code shaped} is the plate in any other shape and {@code stenciled} the plate with markings
     * painted into its sides, neither with an item of its own. */
    public record HullSet(com.voidreclaimer.hull.HullGrade grade, DeferredBlock<net.minecraft.world.level.block.Block> block,
                          DeferredBlock<net.minecraft.world.level.block.SlabBlock> slab, DeferredBlock<net.minecraft.world.level.block.StairBlock> stairs,
                          DeferredBlock<com.voidreclaimer.hull.ShapedPlateBlock> shaped,
                          DeferredBlock<com.voidreclaimer.hull.StenciledPlateBlock> stenciled) {}

    /** Each grade's blocks, by its block id, lightest first. */
    public static final java.util.Map<String, HullSet> HULL = hull();

    private static java.util.Map<String, HullSet> hull() {
        java.util.Map<String, HullSet> sets = new java.util.LinkedHashMap<>();
        for (com.voidreclaimer.hull.HullGrade grade : com.voidreclaimer.hull.HullGrade.EVERY) {
            java.util.function.Supplier<BlockBehaviour.Properties> properties = () -> BlockBehaviour.Properties.of().mapColor(grade.color())
                    .strength(grade.hardness(), grade.blast()).sound(grade.sound());
            // Each wears (block wear, build order step 7): worn, damaged, failing, in its state.
            DeferredBlock<net.minecraft.world.level.block.Block> block = BLOCKS.<net.minecraft.world.level.block.Block>registerBlock(grade.name(),
                    com.voidreclaimer.blockwear.WearingBlock::new, properties.get());
            DeferredBlock<net.minecraft.world.level.block.SlabBlock> slab = BLOCKS.<net.minecraft.world.level.block.SlabBlock>registerBlock(grade.slab(),
                    com.voidreclaimer.blockwear.WearingSlab::new, properties.get());
            DeferredBlock<net.minecraft.world.level.block.StairBlock> stairs = BLOCKS.<net.minecraft.world.level.block.StairBlock>registerBlock(grade.stairs(),
                    p -> new com.voidreclaimer.blockwear.WearingStairs(block.get().defaultBlockState(), p), properties.get());
            DeferredBlock<com.voidreclaimer.hull.ShapedPlateBlock> shaped = BLOCKS.<com.voidreclaimer.hull.ShapedPlateBlock>registerBlock(grade.shaped(),
                    com.voidreclaimer.hull.ShapedPlateBlock::new, properties.get());
            DeferredBlock<com.voidreclaimer.hull.StenciledPlateBlock> stenciled = BLOCKS.<com.voidreclaimer.hull.StenciledPlateBlock>registerBlock(grade.stenciled(),
                    p -> new com.voidreclaimer.hull.StenciledPlateBlock(block, p), properties.get());
            sets.put(grade.name(), new HullSet(grade, block, slab, stairs, shaped, stenciled));
        }
        return java.util.Collections.unmodifiableMap(sets);
    }

    /**
     * One grade of Cover Frame ({@code hull/CoverFrame}): it wears the look of a full block, and weighs and holds as its grade's plate.
     * {@code shaped} is the frame in any other shape, with no item of its own.
     */
    public record FrameSet(com.voidreclaimer.hull.HullGrade grade, String name, String title, DeferredBlock<com.voidreclaimer.hull.CoverFrameBlock> block,
                           DeferredBlock<com.voidreclaimer.hull.ShapedCoverFrameBlock> shaped) {}

    /** A block cut into pieces with the Plate Carver, of the pieces of any blocks ({@code hull/CarvedBlock}): it weighs and holds as a Hull Plate. */
    public static final DeferredBlock<com.voidreclaimer.hull.CarvedBlock> CARVED_BLOCK = BLOCKS.registerBlock("carved_block", com.voidreclaimer.hull.CarvedBlock::new,
            BlockBehaviour.Properties.of().mapColor(com.voidreclaimer.hull.HullGrade.STANDARD.color())
                    .strength(com.voidreclaimer.hull.HullGrade.STANDARD.hardness(), com.voidreclaimer.hull.HullGrade.STANDARD.blast())
                    .sound(com.voidreclaimer.hull.HullGrade.STANDARD.sound()).noOcclusion().isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false));

    /** The Cover Frames, by block id, lightest first. */
    public static final java.util.Map<String, FrameSet> COVER_FRAMES = coverFrames();

    private static java.util.Map<String, FrameSet> coverFrames() {
        java.util.Map<String, FrameSet> sets = new java.util.LinkedHashMap<>();
        coverFrame(sets, com.voidreclaimer.hull.HullGrade.LIGHT_ALLOY, "light_cover_frame", "Light Cover Frame");
        coverFrame(sets, com.voidreclaimer.hull.HullGrade.STANDARD, "cover_frame", "Cover Frame");
        coverFrame(sets, com.voidreclaimer.hull.HullGrade.ARMORED, "armored_cover_frame", "Armored Cover Frame");
        return java.util.Collections.unmodifiableMap(sets);
    }

    private static void coverFrame(java.util.Map<String, FrameSet> sets, com.voidreclaimer.hull.HullGrade grade, String name, String title) {
        // With a see-through cover it blocks no view and smothers nobody, as glass does.
        BlockBehaviour.StatePredicate solid = (state, level, pos) -> !state.getValue(com.voidreclaimer.hull.CoverFrame.SEE_THROUGH) && state.isCollisionShapeFullBlock(level, pos);
        java.util.function.Supplier<BlockBehaviour.Properties> properties = () -> BlockBehaviour.Properties.of().mapColor(grade.color())
                .strength(grade.hardness(), grade.blast()).sound(grade.sound()).isSuffocating(solid).isViewBlocking(solid);
        sets.put(name, new FrameSet(grade, name, title, BLOCKS.registerBlock(name, com.voidreclaimer.hull.CoverFrameBlock::new, properties.get()),
                BLOCKS.registerBlock(name + "_shaped", com.voidreclaimer.hull.ShapedCoverFrameBlock::new, properties.get())));
    }

    /** A window in a hull: steel-framed glass, sturdier than glass and still see-through. */
    public static final DeferredBlock<net.minecraft.world.level.block.TransparentBlock> VIEWPORT = BLOCKS.registerBlock("viewport",
            com.voidreclaimer.hull.WindowBlock::new, seeThrough(1.0f, SoundType.GLASS));
    /** A viewport in a slope's shapes ({@code hull/PlateFamily}): it has no item of its own, the viewport makes it. */
    public static final DeferredBlock<com.voidreclaimer.hull.ShapedWindowBlock> VIEWPORT_SHAPED = BLOCKS.registerBlock("viewport_shaped",
            com.voidreclaimer.hull.ShapedWindowBlock::new, seeThrough(1.0f, SoundType.GLASS));
    /** A thin viewport, joining its neighbours as a glass pane does. */
    public static final DeferredBlock<net.minecraft.world.level.block.IronBarsBlock> VIEWPORT_PANE = BLOCKS.registerBlock("viewport_pane",
            com.voidreclaimer.hull.WindowPaneBlock::new, seeThrough(0.6f, SoundType.GLASS));
    /** A block of a glass dome ({@code hull/DomeBlock}), put up with the Dome Builder: it has no item of its own, it is a viewport. */
    public static final DeferredBlock<com.voidreclaimer.hull.DomeBlock> DOME_GLASS = BLOCKS.registerBlock("dome_glass",
            com.voidreclaimer.hull.DomeBlock::new, seeThrough(1.0f, SoundType.GLASS).dynamicShape());
    /** An open steel floor: you see through it, and it weighs little. */
    public static final DeferredBlock<net.minecraft.world.level.block.TransparentBlock> DECK_GRATING = BLOCKS.registerBlock("deck_grating",
            com.voidreclaimer.blockwear.WearingTransparent::new, seeThrough(1.0f, SoundType.COPPER_GRATE));
    /** Half a grating: a catwalk. */
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> DECK_GRATING_SLAB = BLOCKS.registerBlock("deck_grating_slab",
            com.voidreclaimer.blockwear.WearingSlab::new,
            seeThrough(1.0f, SoundType.COPPER_GRATE));

    /** A ship's skeleton: a steel beam along an axis, stronger than plate for its weight. */
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> HULL_FRAME = BLOCKS.registerBlock("hull_frame",
            com.voidreclaimer.blockwear.WearingPillar::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 8.0f).sound(SoundType.NETHERITE_BLOCK));
    /** An open lattice of struts, for long reaches that must weigh little; see-through. */
    public static final DeferredBlock<net.minecraft.world.level.block.TransparentBlock> HULL_TRUSS = BLOCKS.registerBlock("hull_truss",
            com.voidreclaimer.blockwear.WearingTransparent::new, seeThrough(1.0f, SoundType.CHAIN));

    /** Thin strips along the edges or across the middle of a block's face, for a ship's lines: a look and no more. */
    public static final DeferredBlock<com.voidreclaimer.hull.TrimBlock> BRASS_TRIM_STRIP = BLOCKS.registerBlock("brass_trim_strip",
            com.voidreclaimer.hull.TrimBlock::new, trim(MapColor.GOLD));
    public static final DeferredBlock<com.voidreclaimer.hull.TrimBlock> COPPER_TRIM_STRIP = BLOCKS.registerBlock("copper_trim_strip",
            com.voidreclaimer.hull.TrimBlock::new, trim(MapColor.COLOR_ORANGE));

    /** Paint on a flat side of any block: a line, an arrow, a letter, a sign or a landing circle. A look and no more, off at a touch. */
    public static final DeferredBlock<com.voidreclaimer.hull.MarkingBlock> MARKING = BLOCKS.registerBlock("marking", com.voidreclaimer.hull.MarkingBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(0.2f, 6.0f).sound(SoundType.WOOL).noCollission().noOcclusion().forceSolidOn());

    /** Rails for the edges of a deck or across it, up to six in a block. A look and a fence. */
    public static final DeferredBlock<com.voidreclaimer.hull.RailingBlock> DECK_RAILING = BLOCKS.registerBlock("deck_railing",
            com.voidreclaimer.hull.RailingBlock::new, seeThrough(1.0f, SoundType.COPPER_GRATE));
    /** Rungs up a hull. They stop nobody, and a body with weight climbs them. */
    public static final DeferredBlock<com.voidreclaimer.hull.ClimbPieceBlock> HULL_RUNGS = BLOCKS.registerBlock("hull_rungs",
            of -> new com.voidreclaimer.hull.ClimbPieceBlock(3, false, of), seeThrough(1.0f, SoundType.COPPER_GRATE).noCollission());

    /** An antenna's mast, as tall as it is built: a look and no more, as the leg, the radiator and the porthole after it. */
    public static final DeferredBlock<com.voidreclaimer.hull.ColumnPieceBlock> ANTENNA_MAST = BLOCKS.registerBlock("antenna_mast",
            of -> new com.voidreclaimer.hull.ColumnPieceBlock(6, 12, of), seeThrough(1.0f, SoundType.COPPER_GRATE));
    /** A leg a ship seems to stand on, as long as it is built. */
    public static final DeferredBlock<com.voidreclaimer.hull.ColumnPieceBlock> LANDING_LEG = BLOCKS.registerBlock("landing_leg",
            of -> new com.voidreclaimer.hull.ColumnPieceBlock(8, 14, of), seeThrough(2.0f, SoundType.METAL));
    /** Fins and pipes for any face, whose lines run on into the next panel's. */
    public static final DeferredBlock<com.voidreclaimer.hull.FacePieceBlock> RADIATOR_PANEL = BLOCKS.registerBlock("radiator_panel",
            of -> new com.voidreclaimer.hull.FacePieceBlock(4, of), seeThrough(1.0f, SoundType.COPPER));
    /** A round window through a hull block. */
    public static final DeferredBlock<com.voidreclaimer.hull.PortholeBlock> PORTHOLE = BLOCKS.registerBlock("porthole",
            com.voidreclaimer.hull.PortholeBlock::new, seeThrough(1.2f, SoundType.METAL));

    /** A desk for a bridge or a control room that does nothing. */
    public static final DeferredBlock<com.voidreclaimer.hull.BridgeConsoleBlock> BRIDGE_CONSOLE = BLOCKS.registerBlock("bridge_console",
            com.voidreclaimer.hull.BridgeConsoleBlock::new, seeThrough(1.0f, SoundType.METAL));

    /** A handrail that stops nobody. A body with weight holds on to one on a wall. */
    public static final DeferredBlock<com.voidreclaimer.hull.ClimbPieceBlock> GRAB_RAIL = BLOCKS.registerBlock("grab_rail",
            of -> new com.voidreclaimer.hull.ClimbPieceBlock(4, true, of), seeThrough(1.0f, SoundType.COPPER_GRATE).noCollission());
    /** Cables in a tray that carry nothing, a look and no more, as the dish after it. They run on into the next tray's. */
    public static final DeferredBlock<com.voidreclaimer.hull.FacePieceBlock> CABLE_TRAY = BLOCKS.registerBlock("cable_tray",
            of -> new com.voidreclaimer.hull.FacePieceBlock(3, of), seeThrough(1.0f, SoundType.COPPER));
    /** A dish that hears nothing. */
    public static final DeferredBlock<com.voidreclaimer.hull.FacePieceBlock> ANTENNA_DISH = BLOCKS.registerBlock("antenna_dish",
            of -> new com.voidreclaimer.hull.FacePieceBlock(12, of), seeThrough(1.0f, SoundType.METAL));

    /** Freight for a hold or a yard: two locking rods for a container's door. A look and no more, as the net and the crate after it. */
    public static final DeferredBlock<com.voidreclaimer.hull.FacePieceBlock> CONTAINER_LATCH = BLOCKS.registerBlock("container_latch",
            of -> new com.voidreclaimer.hull.FacePieceBlock(2, of), seeThrough(1.0f, SoundType.METAL).noCollission());
    /** A net over crates, which stops nobody. */
    public static final DeferredBlock<com.voidreclaimer.hull.FacePieceBlock> CARGO_NET = BLOCKS.registerBlock("cargo_net",
            of -> new com.voidreclaimer.hull.FacePieceBlock(2, of), seeThrough(0.5f, SoundType.WOOL).noCollission());
    /** For a shipyard: a post with a padded head that grows toward a parked ship. It holds nothing up: a look, as the three after it. */
    public static final DeferredBlock<com.voidreclaimer.hull.ColumnPieceBlock> DOCK_STRUT = BLOCKS.registerBlock("dock_strut",
            of -> new com.voidreclaimer.hull.ColumnPieceBlock(8, 12, of), seeThrough(1.5f, SoundType.METAL));
    /** Tools on a board, for any face. */
    public static final DeferredBlock<com.voidreclaimer.hull.FacePieceBlock> TOOL_RACK = BLOCKS.registerBlock("tool_rack",
            of -> new com.voidreclaimer.hull.FacePieceBlock(3, of), seeThrough(1.0f, SoundType.METAL));
    /** Two shelves of parts, which run on into the next one's, and one row of items to a block. */
    public static final DeferredBlock<com.voidreclaimer.hull.PartsShelfBlock> PARTS_SHELF = BLOCKS.registerBlock("parts_shelf",
            com.voidreclaimer.hull.PartsShelfBlock::new, seeThrough(1.0f, SoundType.METAL));
    /** Two bare boards on a wall, three things to a board: what is put on them is there for all to see. */
    public static final DeferredBlock<com.voidreclaimer.hull.ShelfBlock> WALL_SHELF = BLOCKS.registerBlock("wall_shelf",
            of -> new com.voidreclaimer.hull.ShelfBlock(com.voidreclaimer.hull.ShelfBlock.Layout.SHELF, of), seeThrough(1.0f, SoundType.METAL));
    /** Four bare pegs on a wall, for tools to hang on. */
    public static final DeferredBlock<com.voidreclaimer.hull.ShelfBlock> TOOL_HOOKS = BLOCKS.registerBlock("tool_hooks",
            of -> new com.voidreclaimer.hull.ShelfBlock(com.voidreclaimer.hull.ShelfBlock.Layout.HOOKS, of), seeThrough(1.0f, SoundType.METAL));
    /** A reel of copper cable on its frame. */
    public static final DeferredBlock<com.voidreclaimer.hull.FacePieceBlock> CABLE_REEL = BLOCKS.registerBlock("cable_reel",
            of -> new com.voidreclaimer.hull.FacePieceBlock(15, of), seeThrough(1.0f, SoundType.WOOD));
    /** A strapped crate for a hold: three rows of items, as a chest (the owner's answer of 2026-12-25). */
    public static final DeferredBlock<com.voidreclaimer.hull.CargoCrateBlock> CARGO_CRATE = BLOCKS.registerBlock("cargo_crate",
            com.voidreclaimer.hull.CargoCrateBlock::new, seeThrough(1.2f, SoundType.WOOD));
    /** For the rooms people lived in: half a bunk, two of which make a bed to lie in, which charges a body aboard. */
    public static final DeferredBlock<com.voidreclaimer.hull.BunkBlock> BUNK = BLOCKS.registerBlock("bunk",
            com.voidreclaimer.hull.BunkBlock::new, seeThrough(1.0f, SoundType.WOOD));
    /** A locker with two rows of items; one on another is a tall one. */
    public static final DeferredBlock<com.voidreclaimer.hull.CrewLockerBlock> CREW_LOCKER = BLOCKS.registerBlock("crew_locker",
            com.voidreclaimer.hull.CrewLockerBlock::new, seeThrough(1.0f, SoundType.METAL));
    /** A worktop with a hob and a sink, and the game's own crafting grid. */
    public static final DeferredBlock<com.voidreclaimer.hull.GalleyCounterBlock> GALLEY_COUNTER = BLOCKS.registerBlock("galley_counter",
            com.voidreclaimer.hull.GalleyCounterBlock::new, seeThrough(1.0f, SoundType.METAL));
    /** A table that joins the next one, and shows an item laid on it. */
    public static final DeferredBlock<com.voidreclaimer.hull.TableBlock> TABLE = BLOCKS.registerBlock("table",
            com.voidreclaimer.hull.TableBlock::new, seeThrough(1.0f, SoundType.METAL));
    /** A stool to sit on, with no controls. */
    public static final DeferredBlock<com.voidreclaimer.hull.StoolBlock> STOOL = BLOCKS.registerBlock("stool",
            com.voidreclaimer.hull.StoolBlock::new, seeThrough(1.0f, SoundType.METAL));
    /** A Video Screen as a thin panel, with calm pictures of its own. */
    public static final DeferredBlock<com.voidreclaimer.shipcam.WallScreenBlock> WALL_SCREEN = BLOCKS.registerBlock("wall_screen",
            com.voidreclaimer.shipcam.WallScreenBlock::new, seeThrough(1.0f, SoundType.METAL));
    /** A mug, a spanner, a notebook or a pouch adrift in its block. A look and no more. */
    public static final DeferredBlock<com.voidreclaimer.hull.FloatingClutterBlock> FLOATING_CLUTTER = BLOCKS.registerBlock("floating_clutter",
            com.voidreclaimer.hull.FloatingClutterBlock::new, seeThrough(0.2f, SoundType.WOOL).noCollission());
    /** Something green under a small lamp. A look and a little light. */
    public static final DeferredBlock<com.voidreclaimer.hull.PlantTrayBlock> PLANT_TRAY = BLOCKS.registerBlock("plant_tray",
            com.voidreclaimer.hull.PlantTrayBlock::new, seeThrough(1.0f, SoundType.METAL).lightLevel(state -> com.voidreclaimer.hull.PlantTrayBlock.LIGHT));
    /** A pressure suit on a rack two blocks high. A look and no more. */
    public static final DeferredBlock<com.voidreclaimer.hull.SuitRackBlock> SUIT_RACK = BLOCKS.registerBlock("suit_rack",
            com.voidreclaimer.hull.SuitRackBlock::new, seeThrough(1.0f, SoundType.METAL).pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));
    /** A printed poster, flat on any face, with eight pictures. */
    public static final DeferredBlock<com.voidreclaimer.hull.PosterBlock> POSTER = BLOCKS.registerBlock("poster",
            com.voidreclaimer.hull.PosterBlock::new, seeThrough(0.2f, SoundType.WOOL).noCollission());
    /** Bottles behind glass, for any face, and one row of items. */
    public static final DeferredBlock<com.voidreclaimer.hull.MedicineCabinetBlock> MEDICINE_CABINET = BLOCKS.registerBlock("medicine_cabinet",
            com.voidreclaimer.hull.MedicineCabinetBlock::new, seeThrough(1.0f, SoundType.METAL));

    /** A cowling round a thruster: eight in a ring make one eight-sided housing. A look and no more. */
    public static final DeferredBlock<com.voidreclaimer.hull.EngineHousingBlock> ENGINE_HOUSING = BLOCKS.registerBlock("engine_housing",
            com.voidreclaimer.hull.EngineHousingBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 6.0f).sound(SoundType.METAL)
                    .isValidSpawn((state, level, pos, type) -> false));

    /** An engine's nozzle, one block or a square of them. It pushes nothing, and glows as the vessel's own thrusters push its way. */
    public static final DeferredBlock<com.voidreclaimer.hull.EngineBellBlock> ENGINE_BELL = BLOCKS.registerBlock("engine_bell",
            com.voidreclaimer.hull.EngineBellBlock::new, seeThrough(2.0f, SoundType.METAL));

    /** A round tank for any fluid; pieces in a row along it are one. */
    public static final DeferredBlock<com.voidreclaimer.hull.StrappedTankBlock> STRAPPED_FUEL_TANK = BLOCKS.registerBlock("strapped_fuel_tank",
            com.voidreclaimer.hull.StrappedTankBlock::new, seeThrough(2.0f, SoundType.METAL));

    /** An air scoop that takes in nothing. */
    public static final DeferredBlock<com.voidreclaimer.hull.IntakeBlock> INTAKE = BLOCKS.registerBlock("intake",
            com.voidreclaimer.hull.IntakeBlock::new, seeThrough(2.0f, SoundType.METAL));

    /**
     * The pieces of a station tube, three blocks across and five (station-pieces): by id, a block for each kind of part in each width. One item sets
     * down the straight and the slanting sections, and one both lengths of bend.
     */
    public static final java.util.Map<String, DeferredBlock<com.voidreclaimer.hull.tube.TubeBlock>> TUBES = tubes();

    private static java.util.Map<String, DeferredBlock<com.voidreclaimer.hull.tube.TubeBlock>> tubes() {
        java.util.Map<String, DeferredBlock<com.voidreclaimer.hull.tube.TubeBlock>> tubes = new java.util.LinkedHashMap<>();
        for (int width : new int[] {3, 5}) {
            for (com.voidreclaimer.hull.tube.TubeKind kind : com.voidreclaimer.hull.tube.TubeKind.values()) {
                if (kind == com.voidreclaimer.hull.tube.TubeKind.COLLAR && width != 3) {
                    continue;
                }
                String name = tube(kind, width);
                tubes.put(name, BLOCKS.registerBlock(name, properties -> kind == com.voidreclaimer.hull.tube.TubeKind.COLLAR ? new com.voidreclaimer.station.DockingCollarBlock(properties)
                                : com.voidreclaimer.hull.tube.TubeBlock.of(new com.voidreclaimer.hull.tube.TubePart(kind, width), properties),
                        BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(2.0f, 6.0f).sound(SoundType.METAL).isValidSpawn((state, level, pos, type) -> false)));
            }
        }
        return java.util.Collections.unmodifiableMap(tubes);
    }

    /** The id of a tube's block. */
    public static String tube(com.voidreclaimer.hull.tube.TubeKind kind, int width) {
        return (width == 3 ? "" : "wide_") + switch (kind) {
            case SECTION -> "tube_section";
            case WINDOW -> "tube_window";
            case CAP -> "tube_end_cap";
            case CROSSING -> "tube_crossing";
            case BEND -> "tube_bend";
            case LONG_BEND -> "tube_bend_long";
            case DIAGONAL -> "tube_diagonal";
            case COLLAR -> "docking_collar";
        };
    }

    /** A Hull Plate with louvres on one side. A look and no more, as the two after it. */
    public static final DeferredBlock<com.voidreclaimer.hull.HullVentBlock> HULL_VENT = BLOCKS.registerBlock("hull_vent",
            com.voidreclaimer.hull.HullVentBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 6.0f).sound(SoundType.METAL));
    /** A thin panel of bars on any face. */
    public static final DeferredBlock<com.voidreclaimer.hull.HullGrilleBlock> HULL_GRILLE = BLOCKS.registerBlock("hull_grille",
            com.voidreclaimer.hull.HullGrilleBlock::new, seeThrough(1.0f, SoundType.COPPER_GRATE));
    /** A pipe that carries nothing. */
    public static final DeferredBlock<com.voidreclaimer.hull.HullPipeBlock> HULL_PIPE = BLOCKS.registerBlock("hull_pipe",
            com.voidreclaimer.hull.HullPipeBlock::new, seeThrough(1.0f, SoundType.COPPER));

    /** A thin plate with its vessel's name and number; plates side by side share one name (ship identity). */
    public static final DeferredBlock<com.voidreclaimer.ship.identity.RegistryPlateBlock> REGISTRY_PLATE = BLOCKS.registerBlock("registry_plate",
            com.voidreclaimer.ship.identity.RegistryPlateBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(1.0f, 6.0f)
                    .sound(SoundType.METAL).noOcclusion());

    /** A steel door two blocks tall, opened by hand, redstone or a script. */
    public static final DeferredBlock<com.voidreclaimer.hull.HullDoorBlock> HULL_DOOR = BLOCKS.registerBlock("hull_door",
            p -> new com.voidreclaimer.hull.HullDoorBlock(com.voidreclaimer.hull.HullDoors.HULL, p),
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 8.0f).sound(SoundType.METAL).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));
    /** A steel hatch on any face, floor, ceiling or wall, swung open by hand, redstone or a script. */
    public static final DeferredBlock<com.voidreclaimer.hull.HullHatchBlock> HULL_HATCH = BLOCKS.registerBlock("hull_hatch",
            com.voidreclaimer.hull.HullHatchBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 8.0f).sound(SoundType.METAL).noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false));

    /** A steel panel that slides aside; touching ones join into one door up to 16 x 16, a hangar door for a shuttle. */
    public static final DeferredBlock<com.voidreclaimer.hull.SlidingHatchBlock> SLIDING_HATCH = BLOCKS.registerBlock("sliding_hatch",
            of -> new com.voidreclaimer.hull.SlidingHatchBlock(com.voidreclaimer.hull.SlidingHatchBlock.THIN, of),
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 8.0f).sound(SoundType.METAL).noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false).isSuffocating((state, level, pos) -> false));

    /** A Sliding Hatch ten texels thick, that stands a blast. It joins only its own kind. */
    public static final DeferredBlock<com.voidreclaimer.hull.SlidingHatchBlock> BLAST_DOOR = BLOCKS.registerBlock("blast_door",
            of -> new com.voidreclaimer.hull.SlidingHatchBlock(10, of),
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(6.0f, 30.0f).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false).isSuffocating((state, level, pos) -> false));
    /** A door that folds, into the wall or in two halves out in front, and wears any hull paint (the owner's answers of 2026-12-25). */
    public static final DeferredBlock<com.voidreclaimer.hull.HangarDoorBlock> HANGAR_DOOR = BLOCKS.registerBlock("hangar_door",
            com.voidreclaimer.hull.HangarDoorBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 8.0f).sound(SoundType.METAL).noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false).isSuffocating((state, level, pos) -> false));
    /** A Hull Door with a wheel and a round window. */
    public static final DeferredBlock<com.voidreclaimer.hull.HullDoorBlock> PRESSURE_DOOR = BLOCKS.registerBlock("pressure_door",
            p -> new com.voidreclaimer.hull.HullDoorBlock(com.voidreclaimer.hull.HullDoors.HULL, p),
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 8.0f).sound(SoundType.METAL).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));
    /** Lets only one of a closed room's doors stand open. */
    public static final DeferredBlock<com.voidreclaimer.hull.AirlockPanelBlock> AIRLOCK_PANEL = BLOCKS.registerBlock("airlock_panel",
            com.voidreclaimer.hull.AirlockPanelBlock::new, seeThrough(1.0f, SoundType.METAL).lightLevel(state -> state.getValue(com.voidreclaimer.hull.AirlockPanelBlock.LOOK) == com.voidreclaimer.hull.AirlockCycle.Look.OFF ? 0 : 3));

    /** Lets oxygen and carbon dioxide in and out of a closed room (room air). */
    public static final DeferredBlock<com.voidreclaimer.hull.air.AirVentBlock> AIR_VENT = BLOCKS.registerBlock("air_vent",
            com.voidreclaimer.hull.air.AirVentBlock::new, seeThrough(2.0f, SoundType.METAL));

    /** Create's Redstone Link as a flat plate, on Create's own network. */
    public static final DeferredBlock<com.voidreclaimer.hull.HullLinkBlock> HULL_LINK = BLOCKS.registerBlock("hull_link",
            com.voidreclaimer.hull.HullLinkBlock::new, seeThrough(1.0f, SoundType.METAL).lightLevel(state -> state.getValue(com.voidreclaimer.hull.HullLinkBlock.POWERED) ? 3 : 0));

    /** An iris segment: touching ones are one iris, 1 x 1 up to 16 x 16, whose blades draw back from the middle out. */
    public static final DeferredBlock<com.voidreclaimer.hull.IrisHatchBlock> IRIS_HATCH = BLOCKS.registerBlock("iris_hatch",
            com.voidreclaimer.hull.IrisHatchBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 8.0f).sound(SoundType.METAL).noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false).isSuffocating((state, level, pos) -> false));

    /** A ship light: shines only on Forge Energy, and passes it on to the lights it touches. */
    public static final DeferredBlock<com.voidreclaimer.hull.ShipLightBlock> HULL_LAMP = BLOCKS.registerBlock("hull_lamp",
            com.voidreclaimer.hull.ShipLightBlock::new, light());
    /** A hull lamp in a slope's shapes ({@code hull/PlateFamily}), made with the lamp's own item. */
    public static final DeferredBlock<com.voidreclaimer.hull.ShapedLampBlock> HULL_LAMP_SHAPED = BLOCKS.registerBlock("hull_lamp_shaped",
            com.voidreclaimer.hull.ShapedLampBlock::new, light());
    /** A ship light as a thin panel on any face. */
    public static final DeferredBlock<com.voidreclaimer.hull.LightStripBlock> LIGHT_STRIP = BLOCKS.registerBlock("light_strip",
            com.voidreclaimer.hull.LightStripBlock::new, light().noOcclusion());
    /** A ship light as a small dome that can flash. */
    public static final DeferredBlock<com.voidreclaimer.hull.NavLightBlock> NAV_LIGHT = BLOCKS.registerBlock("nav_light",
            com.voidreclaimer.hull.NavLightBlock::new, light().lightLevel(com.voidreclaimer.hull.NavLightBlock::light).noOcclusion());
    /** A ship light that goes round for its vessel's alarm or a redstone signal. */
    public static final DeferredBlock<com.voidreclaimer.hull.AlarmLightBlock> ALARM_LIGHT = BLOCKS.registerBlock("alarm_light",
            com.voidreclaimer.hull.AlarmLightBlock::new, light().lightLevel(state -> state.getValue(com.voidreclaimer.hull.ShipLightBlock.LIT)
                    ? com.voidreclaimer.hull.AlarmLightBlock.LIGHT : 0).noOcclusion());
    /** Sounds and silences the alarm of the vessel it is aboard. */
    public static final DeferredBlock<com.voidreclaimer.hull.AlarmPanelBlock> ALARM_PANEL = BLOCKS.registerBlock("alarm_panel",
            com.voidreclaimer.hull.AlarmPanelBlock::new, seeThrough(1.0f, SoundType.METAL).lightLevel(state -> state.getValue(com.voidreclaimer.hull.AlarmPanelBlock.SOUNDING) ? 3 : 0));
    /** The Hull Camera: a small camera on any face, looking out from it (ship cameras, docs/design/ships-and-stations.md). */
    public static final DeferredBlock<com.voidreclaimer.shipcam.HullCameraBlock> HULL_CAMERA = BLOCKS.registerBlock("hull_camera",
            com.voidreclaimer.shipcam.HullCameraBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.0f, 6.0f)
                    .sound(SoundType.METAL).noOcclusion());
    /** The Video Screen: shows a Hull Camera's feed; screens side by side join into one picture up to 8 by 6 (ship cameras PR 4). */
    public static final DeferredBlock<com.voidreclaimer.shipcam.VideoScreenBlock> VIDEO_SCREEN = BLOCKS.registerBlock("video_screen",
            com.voidreclaimer.shipcam.VideoScreenBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5f, 6.0f)
                    .sound(SoundType.METAL));

    /** A hull plate with a wire in it: carries Forge Energy through a ship's hull to what touches it (i007). */
    public static final DeferredBlock<com.voidreclaimer.hull.WiredPlateBlock> WIRED_HULL_PLATE = BLOCKS.registerBlock("wired_hull_plate",
            com.voidreclaimer.hull.WiredPlateBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 6.0f).sound(SoundType.METAL));
    /** A wired plate in any shape a plate has ({@code hull/PlateFamily}), made with the wired plate's own item. */
    public static final DeferredBlock<com.voidreclaimer.hull.ShapedWiredPlateBlock> WIRED_HULL_PLATE_SHAPED = BLOCKS.registerBlock("wired_hull_plate_shaped",
            com.voidreclaimer.hull.ShapedWiredPlateBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 6.0f).sound(SoundType.METAL));
    /** A thin conduit that carries Forge Energy through a hull to what touches it: the wired plate's power in a pipe (i007). */
    public static final DeferredBlock<com.voidreclaimer.hull.WiredConduitBlock> WIRED_CONDUIT = BLOCKS.registerBlock("wired_conduit",
            com.voidreclaimer.hull.WiredConduitBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5f, 6.0f).sound(SoundType.METAL).noOcclusion());
    /** A vessel's store of Forge Energy: filled from any side, it feeds everything it touches, wired plates included (i099). */
    public static final DeferredBlock<com.voidreclaimer.hull.HullBatteryBlock> HULL_BATTERY = BLOCKS.registerBlock("hull_battery",
            com.voidreclaimer.hull.HullBatteryBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 6.0f).sound(SoundType.METAL));
    /** A ship block that charges with Forge Energy for a jump to a known place; the drives aboard one vessel pool their charge (jump drive PR 3). */
    public static final DeferredBlock<com.voidreclaimer.ship.jump.JumpDriveBlock> JUMP_DRIVE = BLOCKS.registerBlock("jump_drive",
            com.voidreclaimer.ship.jump.JumpDriveBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.0f, 6.0f).sound(SoundType.NETHERITE_BLOCK));
    /** The Matter Extractor (black holes Phase 6 PR 5): the controller of a 3 x 3 x 3 casing of {@link #MATTER_EXTRACTOR_FRAME} blocks. */
    public static final DeferredBlock<com.voidreclaimer.blackhole.MatterExtractorBlock> MATTER_EXTRACTOR = BLOCKS.registerBlock("matter_extractor",
            com.voidreclaimer.blackhole.MatterExtractorBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(5.0f, 8.0f).sound(SoundType.NETHERITE_BLOCK));

    /** Nothing bumps into a strip, and running water goes round it instead of washing it off. */
    private static BlockBehaviour.Properties trim(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(0.5f, 6.0f).sound(SoundType.COPPER).noCollission().forceSolidOn();
    }

    private static BlockBehaviour.Properties light() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.0f, 6.0f).sound(SoundType.GLASS)
                .lightLevel(state -> state.getValue(com.voidreclaimer.hull.ShipLightBlock.LIT) ? 15 : 0);
    }

    /** A see-through ship block: no occlusion, no mob spawns, no suffocation, as glass. */
    private static BlockBehaviour.Properties seeThrough(float hardness, SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(hardness, 6.0f).sound(sound).noOcclusion()
                .isValidSpawn((state, level, pos, type) -> false).isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false);
    }

    /** Each of {@link #STONE_TYPES}' blocks, by name, in the same order. */
    public static final java.util.Map<String, DeferredBlock<AsteroidBlock>> ASTEROID_STONES = stones();

    private static java.util.Map<String, DeferredBlock<AsteroidBlock>> stones() {
        java.util.Map<String, DeferredBlock<AsteroidBlock>> blocks = new java.util.LinkedHashMap<>();
        STONE_TYPES.forEach(stone -> blocks.put(stone.name(), asteroid(stone.id(), stone.kind(), stone.color())));
        return java.util.Collections.unmodifiableMap(blocks);
    }
    public static final DeferredBlock<AsteroidBlock> RICH_ASTEROID_SILICATE = asteroid("rich_asteroid_silicate", DustKinds.SILICATE, MapColor.STONE);
    public static final DeferredBlock<AsteroidBlock> RICH_ASTEROID_ICE = asteroid("rich_asteroid_ice", DustKinds.ICE, MapColor.ICE);
    public static final DeferredBlock<AsteroidBlock> RICH_ASTEROID_CARBON = asteroid("rich_asteroid_carbon", DustKinds.CARBON, MapColor.COLOR_BLACK);
    public static final DeferredBlock<AsteroidBlock> RICH_ASTEROID_METALLIC = asteroid("rich_asteroid_metallic", DustKinds.METALLIC, MapColor.RAW_IRON);

    /**
     * A bucket of dust poured into the world by an open Create pipe end, of the kind its block entity keeps (the fluid {@code void_reclaimer:dust}'s
     * own id, as each fluid's block): water's block, no collision, no drop, replaceable, still everywhere ({@link com.voidreclaimer.dust.DustPoolBlock}).
     */
    public static final DeferredBlock<com.voidreclaimer.dust.DustPoolBlock> DUST_POOL = BLOCKS.registerBlock("dust",
            com.voidreclaimer.dust.DustPoolBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).replaceable().noCollission().strength(100.0F)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY).noLootTable().liquid().sound(SoundType.EMPTY));

    /** The heavy middle of a big asteroid; placed, it makes a small field of its own. It needs a drill, as rock does ({@code #void_reclaimer:needs_drill}). */
    public static final DeferredBlock<com.voidreclaimer.asteroid.DenseCoreBlock> DENSE_CORE = BLOCKS.registerBlock("dense_core",
            com.voidreclaimer.asteroid.DenseCoreBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(8.0f, 1200.0f).sound(SoundType.NETHERITE_BLOCK).lightLevel(state -> 3));

    /** SU-driven machines of the nebula chains. Their stress impact is registered in {@code MachineSetup}. */
    public static final DeferredBlock<com.voidreclaimer.machine.MachineBlock<com.voidreclaimer.machine.ElectrolyzerBlockEntity>> ELECTROLYZER =
            BLOCKS.registerBlock("electrolyzer", properties -> new com.voidreclaimer.machine.MachineBlock<>(properties,
                    com.voidreclaimer.machine.ElectrolyzerBlockEntity.class, ModBlockEntities.ELECTROLYZER::get),
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(3.0f, 6.0f).sound(SoundType.COPPER).noOcclusion());
    public static final DeferredBlock<com.voidreclaimer.machine.MachineBlock<com.voidreclaimer.machine.SpinnerBlockEntity>> SPINNER =
            BLOCKS.registerBlock("spinner", properties -> new com.voidreclaimer.machine.MachineBlock<>(properties,
                    com.voidreclaimer.machine.SpinnerBlockEntity.class, ModBlockEntities.SPINNER::get),
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(3.0f, 6.0f).sound(SoundType.COPPER).noOcclusion());

    /** Sits in a dense dust cloud and condenses it into raw items; turned by a shaft. */
    public static final DeferredBlock<com.voidreclaimer.machine.MachineBlock<com.voidreclaimer.machine.CloudSiphonBlockEntity>> CLOUD_SIPHON =
            BLOCKS.registerBlock("cloud_siphon", properties -> new com.voidreclaimer.machine.MachineBlock<>(properties,
                    com.voidreclaimer.machine.CloudSiphonBlockEntity.class, ModBlockEntities.CLOUD_SIPHON::get),
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(3.0f, 6.0f).sound(SoundType.COPPER).noOcclusion());

    /** The Kinetic Mass Driver: the drive base (shaft input, controller), the payload chamber and the barrel nozzle, stacked in that order. */
    public static final DeferredBlock<com.voidreclaimer.machine.MachineBlock<com.voidreclaimer.machine.MassDriverBaseBlockEntity>> KINETIC_DRIVE_BASE =
            BLOCKS.registerBlock("kinetic_drive_base", properties -> new com.voidreclaimer.machine.MachineBlock<>(properties,
                    com.voidreclaimer.machine.MassDriverBaseBlockEntity.class, ModBlockEntities.MASS_DRIVER_BASE::get),
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(3.0f, 6.0f).sound(SoundType.COPPER).noOcclusion());
    public static final DeferredBlock<com.voidreclaimer.machine.PayloadChamberBlock> PAYLOAD_CHAMBER =
            BLOCKS.registerBlock("payload_chamber", com.voidreclaimer.machine.PayloadChamberBlock::new,
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(3.0f, 6.0f).sound(SoundType.COPPER));
    public static final DeferredBlock<Block> MAGNETIC_BARREL_NOZZLE =
            BLOCKS.registerSimpleBlock("magnetic_barrel_nozzle",
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(3.0f, 6.0f).sound(SoundType.COPPER));
    /**
     * Blocks whose own use answers an empty hand held sneaking (assemble, set down, pick a readout): the click reaches them before the body's
     * active tool takes it, and in flight the thrust-down key stands for the sneak (the owner's answer of 2026-11-26, n1126b-sneak-use-in-flight).
     */
    public static final TagKey<Block> SNEAK_USE = BlockTags.create(VoidReclaimer.id("sneak_use"));
    /** Blocks a Lifter ({@code body/lifter}) lifts whole with what they hold: chests, barrels, one-block machines. Only a block entity can be. */
    public static final TagKey<Block> LIFTER_CAN_CARRY = BlockTags.create(VoidReclaimer.id("lifter_can_carry"));
    /** Blocks a Lifter never lifts, whatever else lists them: a vessel's Helm, a station's core, anything the game finds by its place. */
    public static final TagKey<Block> LIFTER_NEVER_CARRIES = BlockTags.create(VoidReclaimer.id("lifter_never_carries"));
    /** Blocks that may form the launch complex's ring. */
    public static final TagKey<Block> LAUNCH_FRAME = BlockTags.create(VoidReclaimer.id("launch_frame"));
    /** The launch complex: the controller in the middle of the pad's near edge, and the invisible blocks that fill the pad while it is assembled. */
    public static final DeferredBlock<com.voidreclaimer.launch.LaunchControllerBlock> LAUNCH_CONTROLLER =
            BLOCKS.registerBlock("launch_controller", com.voidreclaimer.launch.LaunchControllerBlock::new,
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(3.0f, 6.0f).sound(SoundType.COPPER).noOcclusion());
    public static final DeferredBlock<com.voidreclaimer.launch.LaunchPadBlock> LAUNCH_PAD =
            BLOCKS.registerBlock("launch_pad", com.voidreclaimer.launch.LaunchPadBlock::new,
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(2.0f, 6.0f).sound(SoundType.METAL).noOcclusion().noLootTable()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
    /** The Sub-Light Quantum Receiver: a rotation source fed by the Dyson Sphere. */
    public static final DeferredBlock<com.voidreclaimer.machine.MachineBlock<com.voidreclaimer.machine.QuantumReceiverBlockEntity>> QUANTUM_RECEIVER =
            BLOCKS.registerBlock("quantum_receiver", properties -> new com.voidreclaimer.machine.MachineBlock<>(properties,
                    com.voidreclaimer.machine.QuantumReceiverBlockEntity.class, ModBlockEntities.QUANTUM_RECEIVER::get),
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(3.0f, 6.0f).sound(SoundType.COPPER).noOcclusion());

    /** The Solar Tracker: rotation from sunlight, the first rotation source in space. */
    public static final DeferredBlock<com.voidreclaimer.machine.MachineBlock<com.voidreclaimer.machine.SolarTrackerBlockEntity>> SOLAR_TRACKER =
            BLOCKS.registerBlock("solar_tracker", properties -> new com.voidreclaimer.machine.MachineBlock<>(properties,
                    com.voidreclaimer.machine.SolarTrackerBlockEntity.class, ModBlockEntities.SOLAR_TRACKER::get),
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(3.0f, 6.0f).sound(SoundType.COPPER).noOcclusion());

    /** The Solar Tracker Mk II: the stronger tracker, round a High-Output Solar Sail. */
    public static final DeferredBlock<com.voidreclaimer.machine.MachineBlock<com.voidreclaimer.machine.SolarTrackerMk2BlockEntity>> SOLAR_TRACKER_MK2 =
            BLOCKS.registerBlock("solar_tracker_mk2", properties -> new com.voidreclaimer.machine.MachineBlock<>(properties,
                    com.voidreclaimer.machine.SolarTrackerMk2BlockEntity.class, ModBlockEntities.SOLAR_TRACKER_MK2::get),
                    BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(3.0f, 6.0f).sound(SoundType.COPPER).noOcclusion());

    /** The Steam Turbine: rotation from melted ice and burnt fuel. */
    public static final DeferredBlock<com.voidreclaimer.machine.SteamTurbineBlock> STEAM_TURBINE =
            BLOCKS.registerBlock("steam_turbine", com.voidreclaimer.machine.SteamTurbineBlock::new,
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3.0f, 6.0f).sound(SoundType.COPPER).noOcclusion());

    /** The Solar Panel: Forge Energy from sunlight, pushed into what it touches. */
    public static final DeferredBlock<com.voidreclaimer.machine.SolarPanelBlock> SOLAR_PANEL =
            BLOCKS.registerBlock("solar_panel", com.voidreclaimer.machine.SolarPanelBlock::new,
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(2.0f, 6.0f).sound(SoundType.METAL).noOcclusion());

    /** The Folded Solar Wing: eight Solar Panels' worth of sheet that folds out of one block (2026-12-25). */
    public static final DeferredBlock<com.voidreclaimer.machine.SolarWingBlock> SOLAR_WING =
            BLOCKS.registerBlock("folded_solar_wing", com.voidreclaimer.machine.SolarWingBlock::new,
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(2.0f, 6.0f).sound(SoundType.METAL).noOcclusion());

    /** The blocks of a Folded Solar Wing that is out: no item, no drop. */
    public static final DeferredBlock<com.voidreclaimer.machine.SolarWingSheetBlock> SOLAR_WING_SHEET =
            BLOCKS.registerBlock("solar_wing_sheet", com.voidreclaimer.machine.SolarWingSheetBlock::new,
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(2.0f, 6.0f).sound(SoundType.METAL).noOcclusion().noLootTable()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    /** The Swarm Dish: Forge Energy from the Dyson swarm's beamed light, shared among the dishes that see the sun (2026-12-08). */
    public static final DeferredBlock<com.voidreclaimer.dyson.SwarmDishBlock> SWARM_DISH =
            BLOCKS.registerBlock("swarm_dish", com.voidreclaimer.dyson.SwarmDishBlock::new,
                    BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 6.0f).sound(SoundType.METAL).noOcclusion());

    /** The Powered Press: four things pressed at once, by Forge Energy and a little dust (2026-12-25). */
    public static final DeferredBlock<com.voidreclaimer.machine.press.PoweredPressBlock> POWERED_PRESS =
            BLOCKS.registerBlock("powered_press", com.voidreclaimer.machine.press.PoweredPressBlock::new,
                    seeThrough(2.0f, SoundType.METAL).lightLevel(state -> state.getValue(com.voidreclaimer.machine.press.PoweredPressBlock.LIT) ? 3 : 0));

    /** The Recycler: built items back into dust, by Forge Energy (2026-12-26). */
    public static final DeferredBlock<com.voidreclaimer.recycler.RecyclerBlock> RECYCLER =
            BLOCKS.registerBlock("recycler", com.voidreclaimer.recycler.RecyclerBlock::new,
                    seeThrough(2.0f, SoundType.METAL).lightLevel(state -> state.getValue(com.voidreclaimer.recycler.RecyclerBlock.LIT) ? 3 : 0));

    /** The Greenhouse: oxygen from water and sunlight, for the Spires (oxygen, PR 2, 2026-11-19). */
    public static final DeferredBlock<com.voidreclaimer.machine.GreenhouseBlock> GREENHOUSE =
            BLOCKS.registerBlock("greenhouse", com.voidreclaimer.machine.GreenhouseBlock::new,
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).strength(2.0f, 6.0f).sound(SoundType.GLASS).noOcclusion());

    private static DeferredBlock<AsteroidBlock> asteroid(String name, ResourceLocation kind, MapColor color) {
        return BLOCKS.registerBlock(name, properties -> new AsteroidBlock(kind, properties),
                BlockBehaviour.Properties.of().mapColor(color).strength(3.0f, 12.0f).sound(SoundType.STONE));
    }

    private static DeferredBlock<com.voidreclaimer.asteroid.AsteroidCrystalBlock> crystal(String name, ResourceLocation kind, MapColor color) {
        return BLOCKS.registerBlock(name, properties -> new com.voidreclaimer.asteroid.AsteroidCrystalBlock(kind, properties),
                BlockBehaviour.Properties.of().mapColor(color).strength(1.5f, 6.0f).sound(SoundType.AMETHYST_CLUSTER)
                        .lightLevel(state -> CRYSTAL_LIGHT).noOcclusion());
    }

    /** A crystal cluster's light (placeholder, row n1208k-crystal-numbers). */
    public static final int CRYSTAL_LIGHT = 5;

    /** The crystal cluster of a dust kind; silicate for any other kind, as {@link #asteroidBlock} does. */
    public static com.voidreclaimer.asteroid.AsteroidCrystalBlock crystalBlock(ResourceLocation kind) {
        if (kind.equals(DustKinds.ICE)) {
            return CRYSTAL_ICE.get();
        } else if (kind.equals(DustKinds.CARBON)) {
            return CRYSTAL_CARBON.get();
        } else if (kind.equals(DustKinds.METALLIC)) {
            return CRYSTAL_METALLIC.get();
        }
        return CRYSTAL_SILICATE.get();
    }

    /** The asteroid block made of a dust kind; silicate for any other kind. */
    public static AsteroidBlock asteroidBlock(ResourceLocation kind) {
        if (kind.equals(DustKinds.ICE)) {
            return ASTEROID_ICE.get();
        } else if (kind.equals(DustKinds.CARBON)) {
            return ASTEROID_CARBON.get();
        } else if (kind.equals(DustKinds.METALLIC)) {
            return ASTEROID_METALLIC.get();
        }
        return ASTEROID_SILICATE.get();
    }

    private ModBlocks() {}
}
