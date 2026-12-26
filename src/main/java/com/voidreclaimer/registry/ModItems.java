package com.voidreclaimer.registry;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.api.body.SectionStats;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.ToolModules;
import com.voidreclaimer.body.part.ModuleItem;
import com.voidreclaimer.body.part.SectionItem;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(VoidReclaimer.MOD_ID);

    // ---- modules (mounted on sections) --------------------------------------------------------------------

    public static final DeferredItem<ModuleItem> DUST_SENSOR = module("dust_sensor", ModuleStats.simple(ModuleKind.SENSOR, 1, 0.1f));
    public static final DeferredItem<ModuleItem> STORM_SCANNER = module("storm_scanner", ModuleStats.simple(ModuleKind.SENSOR, 2, 0.2f));
    public static final DeferredItem<ModuleItem> SIGNAL_MAPPER = module("signal_mapper", ModuleStats.simple(ModuleKind.SENSOR, 1, 0.1f));
    public static final DeferredItem<ModuleItem> RANGE_MODULE = module("range_module", ModuleStats.simple(ModuleKind.SENSOR, 1, 0.2f));
    public static final DeferredItem<ModuleItem> WRECK_FINDER = module("wreck_finder", ModuleStats.simple(ModuleKind.SENSOR, 1, 0.1f));
    public static final DeferredItem<ModuleItem> ORE_PROSPECTOR = module("ore_prospector", ModuleStats.simple(ModuleKind.SENSOR, 1, 0.1f));
    public static final DeferredItem<ModuleItem> RELIC_SCANNER = module("relic_scanner", ModuleStats.simple(ModuleKind.SENSOR, 1, 0.3f));
    /** Feels mass: the sensor that finds black holes. See {@code blackhole/Gravimeter}. */
    public static final DeferredItem<ModuleItem> GRAVIMETER = module("gravimeter", ModuleStats.simple(ModuleKind.SENSOR, 1, 0.2f));
    /** Reads the Dyson swarm and the next solar flare onto the HUD (Dyson tier 1). See {@code dyson/SwarmUplink}. */
    public static final DeferredItem<ModuleItem> SWARM_UPLINK = module("swarm_uplink", ModuleStats.simple(ModuleKind.SENSOR, 1, 0.2f));
    /** Old part: marks ore and wrecks together, and drains energy all the time it is fitted. See {@code MindsEye}. */
    public static final DeferredItem<ModuleItem> MINDS_EYE = module("minds_eye", ModuleStats.simple(ModuleKind.SENSOR, 2, 0.5f));
    /**
     * The AI's own computer, as a pocket computer upgrade (CC track, item 9): craft it onto a CC pocket computer and the computer reads the
     * body that holds it. A plain item, not a module: nothing is mounted on a body. See {@code compat/cc/CortexPocketUpgrade}.
     */
    public static final DeferredItem<net.minecraft.world.item.Item> CORTEX = ITEMS.<net.minecraft.world.item.Item>registerItem("cortex", DescribedItem::new);
    /** The HUD Link: fitted in a core, it completes the HUD (body.HudLinks; docs/design/ui.md, "HUD Link"). */
    public static final DeferredItem<net.minecraft.world.item.Item> HUD_LINK = ITEMS.<net.minecraft.world.item.Item>registerItem("hud_link", DescribedItem::new);
    /** The HUD Link Mk II: a HUD Link that also draws AR (docs/design/ui.md, "HUD Link Mk II and AR"); fitted over a Mk I, it gives that one back. */
    public static final DeferredItem<net.minecraft.world.item.Item> HUD_LINK_MK2 = ITEMS.<net.minecraft.world.item.Item>registerItem("hud_link_mk2", DescribedItem::new);
    public static final DeferredItem<ModuleItem> REPAIR_ARM = tool("repair_arm", ModuleStats.simple(ModuleKind.TOOL, 2, 0.3f), "repair_arm");
    public static final DeferredItem<ModuleItem> MINING_LASER = tool("mining_laser", ModuleStats.simple(ModuleKind.TOOL, 2, 0.4f).withMinSize(BuiltinBodies.MECH_SIZE), "mining_laser");
    public static final DeferredItem<ModuleItem> TRACTOR_BEAM = tool("tractor_beam", ModuleStats.simple(ModuleKind.TOOL, 2, 0.3f), "tractor_beam");
    public static final DeferredItem<ModuleItem> SALVAGE_TOOL = tool("salvage_tool", ModuleStats.simple(ModuleKind.TOOL, 1, 0.1f), "salvage");
    /** Cuts heavy parts free in wrecks; a Mech and up (its power draw and recoil are more than a Drone frame takes; rows n1207c-heavy-*). */
    public static final DeferredItem<ModuleItem> HEAVY_SALVAGE_TOOL = tool("heavy_salvage_tool", ModuleStats.simple(ModuleKind.TOOL, 2, 0.5f).withMinSize(BuiltinBodies.MECH_SIZE), "heavy_salvage");
    /** Old part: breaks rock faster than any other tool and wears three times as fast. */
    public static final DeferredItem<ModuleItem> CUTTING_TORCH = tool("cutting_torch", ModuleStats.simple(ModuleKind.TOOL, 2, 0.4f), "cutting_torch");
    public static final DeferredItem<ModuleItem> MECHANICAL_DRILL = tool("mechanical_drill", ModuleStats.simple(ModuleKind.TOOL, 1, 0.2f), "drill");
    public static final DeferredItem<ModuleItem> MATTER_HARVESTER = tool("matter_harvester", ModuleStats.simple(ModuleKind.TOOL, 1, 0.25f), "harvester");
    public static final DeferredItem<ModuleItem> NANITE_SWARM = tool("nanite_swarm", ModuleStats.simple(ModuleKind.TOOL, 1, 0.15f), "nanite_swarm");

    /** Raw-item collector: a tool-mount module, not a wheel tool. One raw item per dust gathered (the Replicator makes half that). */
    public static final DeferredItem<ModuleItem> CLOUD_COLLECTOR = module("cloud_collector", ModuleStats.collector(1, 0.3f,
            new ModuleStats.Collector(1f, 1f, java.util.Map.of(
                    com.voidreclaimer.dust.DustKinds.METALLIC, VoidReclaimer.id("metallic_grains"),
                    com.voidreclaimer.dust.DustKinds.SILICATE, VoidReclaimer.id("silicon_grit"),
                    com.voidreclaimer.dust.DustKinds.ICE, VoidReclaimer.id("raw_ice_shards"),
                    com.voidreclaimer.dust.DustKinds.CARBON, VoidReclaimer.id("carbon_flakes")))));

    public static final DeferredItem<ModuleItem> CORE_MK1 = module("core_mk1", ModuleStats.core(1, 0.2f, new ModuleStats.Core(100f, 1.0f)));
    public static final DeferredItem<ModuleItem> CORE_MK2 = module("core_mk2", ModuleStats.core(2, 0.5f, new ModuleStats.Core(250f, 1.5f)));
    /** Heavy sections are tier 3, and a section can't be above the core's tier: a Mk III opens them, and a Mk IV the tier 4 modules. */
    public static final DeferredItem<ModuleItem> CORE_MK3 = module("core_mk3", ModuleStats.core(3, 1.0f, new ModuleStats.Core(500f, 2.0f)));
    public static final DeferredItem<ModuleItem> CORE_MK4 = module("core_mk4", ModuleStats.core(4, 1.6f, new ModuleStats.Core(1000f, 3.0f)));
    /** Twice the plain core's sunlight on 60% of its store, and more with each Dyson tier. */
    public static final DeferredItem<ModuleItem> SOLAR_CORE_MK1 = module("solar_core_mk1", ModuleStats.core(1, 0.2f, new ModuleStats.Core(60f, 2.0f, 0.25f)));
    public static final DeferredItem<ModuleItem> SOLAR_CORE_MK2 = module("solar_core_mk2", ModuleStats.core(2, 0.5f, new ModuleStats.Core(150f, 3.0f, 0.25f)));
    public static final DeferredItem<ModuleItem> SOLAR_CORE_MK3 = module("solar_core_mk3", ModuleStats.core(3, 1.0f, new ModuleStats.Core(300f, 4.0f, 0.25f)));
    public static final DeferredItem<ModuleItem> SOLAR_CORE_MK4 = module("solar_core_mk4", ModuleStats.core(4, 1.6f, new ModuleStats.Core(600f, 6.0f, 0.25f)));
    /** Starter thruster: exactly the Phase 2 starter drone handling (thrust 0.03, brake 0.04, 10 m/s). */
    public static final DeferredItem<ModuleItem> THRUSTER_MK1 = module("thruster_mk1",
            ModuleStats.thruster(1, 0.3f, Optional.empty(), new ModuleStats.Thruster(0.03f, 0.04f, 10f)));
    /** Plain data: little push, but the best thruster sets a body's top speed, so one of these is worth fitting among stronger ones. */
    public static final DeferredItem<ModuleItem> ION_DRIVE = module("ion_drive",
            ModuleStats.thruster(3, 0.4f, Optional.of(BuiltinBodies.COLOSSUS_SIZE), new ModuleStats.Thruster(0.02f, 0.02f, 32f)));
    /** A Mech's own: 22 is 31 blocks a second at a Mech's speed factor of 1.4, for half the Ion Drive's push (the owner's answer, row n1222y-q-small-ion). */
    public static final DeferredItem<ModuleItem> LIGHT_ION_DRIVE = module("light_ion_drive",
            ModuleStats.thruster(3, 0.3f, Optional.of(BuiltinBodies.MECH_SIZE), new ModuleStats.Thruster(0.01f, 0.01f, 22f)));
    public static final DeferredItem<ModuleItem> RCS_JETS = module("rcs_jets",
            ModuleStats.thruster(2, 0.2f, Optional.empty(), new ModuleStats.Thruster(0.01f, 0.01f, 8f, 0.06f, 0.05f)));
    public static final DeferredItem<ModuleItem> THRUSTER_MK2 = module("thruster_mk2",
            ModuleStats.thruster(2, 0.6f, Optional.of(BuiltinBodies.MECH_SIZE), new ModuleStats.Thruster(0.07f, 0.08f, 16f)));
    /** Old part: 40% more push than a Mk II and 60% more mass. */
    public static final DeferredItem<ModuleItem> RUNAWAY_THRUSTER = module("runaway_thruster",
            ModuleStats.thruster(2, 0.96f, Optional.of(BuiltinBodies.MECH_SIZE), new ModuleStats.Thruster(0.098f, 0.08f, 16f)));
    /** Old part: twice a Mk III's energy, and half its sun. */
    public static final DeferredItem<ModuleItem> ARK_CELL = module("ark_cell", ModuleStats.core(3, 1.0f, new ModuleStats.Core(1000f, 1.0f)));
    /** Old part: far more slots than any other storage, and very heavy. */
    public static final DeferredItem<ModuleItem> CARGO_HOLD = module("cargo_hold", ModuleStats.storage(2, 3.0f, new ModuleStats.Storage(5, 300f)));
    /** Old part: heavy, and Spires near it work twice as fast. See {@code SeedVault}. */
    public static final DeferredItem<ModuleItem> SEED_VAULT = module("seed_vault", ModuleStats.simple(ModuleKind.UTILITY, 2, 4.0f));
    public static final DeferredItem<ModuleItem> STORAGE_MK1 = module("storage_mk1", ModuleStats.storage(1, 0.2f, new ModuleStats.Storage(1, 100f)));
    public static final DeferredItem<ModuleItem> STORAGE_MK2 = module("storage_mk2", ModuleStats.storage(2, 0.5f, new ModuleStats.Storage(2, 300f)));

    /** Dust storage with no inventory rows, in a utility mount. */
    public static final DeferredItem<ModuleItem> DUST_COMPRESSOR_MK1 = module("dust_compressor_mk1", ModuleStats.utility(2, 0.5f, new ModuleStats.Storage(0, 600f)));
    public static final DeferredItem<ModuleItem> DUST_COMPRESSOR_MK2 = module("dust_compressor_mk2", ModuleStats.utility(3, 1.0f, new ModuleStats.Storage(0, 1200f)));
    public static final DeferredItem<ModuleItem> DUST_COMPRESSOR_MK3 = module("dust_compressor_mk3", ModuleStats.utility(4, 2.0f, new ModuleStats.Storage(0, 2400f)));
    public static final DeferredItem<ModuleItem> HULL_PLATING_MK1 = module("hull_plating_mk1", ModuleStats.utility(1, 0.5f, new ModuleStats.Plating(4f)));
    public static final DeferredItem<ModuleItem> HULL_PLATING_MK2 = module("hull_plating_mk2", ModuleStats.utility(3, 2.0f, new ModuleStats.Plating(12f)));
    public static final DeferredItem<ModuleItem> HULL_PLATING_MK3 = module("hull_plating_mk3", ModuleStats.utility(4, 6.0f, new ModuleStats.Plating(40f)));
    public static final DeferredItem<ModuleItem> AFTERBURNER = module("afterburner", ModuleStats.utility(2, 0.4f, new ModuleStats.Afterburner(1.5f, 5f, 20f, 16f)));
    /** An Uplink Seat a body carries: what makes it one is the tag {@code void_reclaimer:uplink_modules}. */
    public static final DeferredItem<ModuleItem> UPLINK_MODULE = module("uplink_module", ModuleStats.simple(ModuleKind.UTILITY, 2, 0.6f).withMinSize(BuiltinBodies.MECH_SIZE));
    public static final DeferredItem<ModuleItem> MAG_BOOTS = module("mag_boots", ModuleStats.utility(1, 0.3f, new ModuleStats.MagBoots(1f)));
    // It touches down under the 5 blocks a second a crash harms from (BodyCrash.hurtsFrom at 62.5 g), so a landing never wears the body.
    public static final DeferredItem<ModuleItem> LANDING_MODULE = module("landing_module", ModuleStats.utility(1, 0.3f, new ModuleStats.Lander(24f, 2f)));
    public static final DeferredItem<ModuleItem> DEFLECTOR = module("deflector", ModuleStats.utility(2, 0.8f, Optional.of(BuiltinBodies.MECH_SIZE), new ModuleStats.Deflector(6f)));
    public static final DeferredItem<ModuleItem> TOXIC_AIR_FILTER = module("toxic_air_filter", ModuleStats.utility(1, 0.2f,
            new ModuleStats.AirFilter(java.util.List.of(VoidReclaimer.id("toxic_air")), 600)));
    /** A small gyro: it speeds the roll of a body that turns freely (a Drone, a Mech); on a big body only its small turn rate counts. */
    public static final DeferredItem<ModuleItem> COMPACT_GYRO = module("compact_gyro", ModuleStats.utility(1, 0.15f, Optional.empty(), new ModuleStats.Stabiliser(0.05f, 90f)));
    public static final DeferredItem<ModuleItem> GYRO_STABILISER = module("gyro_stabiliser", ModuleStats.utility(3, 0.5f, Optional.of(BuiltinBodies.COLOSSUS_SIZE), new ModuleStats.Stabiliser(0.2f)));
    public static final DeferredItem<ModuleItem> ION_SHIELDING = module("ion_shielding", ModuleStats.utility(2, 0.3f, new ModuleStats.IonShield(1f)));
    public static final DeferredItem<Item> ION_SHIELD_UPGRADE = ITEMS.<Item>registerItem("ion_shield_upgrade", DescribedItem::new, new Item.Properties().stacksTo(16));
    /** A bucket of dust of one kind ({@code void_reclaimer:dust_kind} on the stack): filled from a pool, a tank or a Spout, never crafted. */
    public static final DeferredItem<com.voidreclaimer.dust.DustBucketItem> DUST_BUCKET = ITEMS.registerItem("dust_bucket",
            com.voidreclaimer.dust.DustBucketItem::new, new Item.Properties().craftRemainder(net.minecraft.world.item.Items.BUCKET).stacksTo(1));
    public static final DeferredItem<Item> FILTER_CARTRIDGE = ITEMS.<Item>registerItem("filter_cartridge", DescribedItem::new, new Item.Properties().stacksTo(16));

    /** Cosmetic modules: no stats; drawn in Phase 5b. */
    public static final DeferredItem<ModuleItem> BRASS_TRIM = module("brass_trim", ModuleStats.simple(ModuleKind.COSMETIC, 1, 0f));
    public static final DeferredItem<ModuleItem> RUNNING_LIGHTS = ITEMS.register("running_lights", () -> new com.voidreclaimer.body.part.RunningLightsItem(new Item.Properties().stacksTo(1)
            .component(ModDataComponents.MODULE.get(), ModuleStats.simple(ModuleKind.COSMETIC, 1, 0.02f))
            .component(ModDataComponents.LIGHT_PATTERN.get(), com.voidreclaimer.api.body.LightPattern.PULSE)));
    public static final DeferredItem<ModuleItem> COGWHEEL_CROWN = module("cogwheel_crown", ModuleStats.simple(ModuleKind.COSMETIC, 1, 0f));

    // ---- Drone sections (tier 1) --------------------------------------------------------------------------

    /** The Drone's core section; was the Drone frame. Its sections weigh 0.5 in all, like the old frame. */
    public static final DeferredItem<SectionItem> DRONE_HULL = section("drone_hull", BuiltinBodies.DRONE_HULL, 1,
            s -> s.mass(0.2f).budget(2.2f).health(12f).intake(1f).rows(1).mount(ModuleKind.CORE, 1).mount(ModuleKind.UTILITY, 1).mount(ModuleKind.STORAGE, 1)
                    .mount(ModuleKind.COSMETIC, 1).chassis(BuiltinBodies.DRONE));
    public static final DeferredItem<SectionItem> SENSOR_DOME = section("sensor_dome", BuiltinBodies.SENSOR_DOME, 1,
            s -> s.mass(0.05f).mount(ModuleKind.SENSOR, 1));
    public static final DeferredItem<SectionItem> ROTOR_ARM = section("rotor_arm", BuiltinBodies.ROTOR_ARM, 1,
            s -> s.mass(0.05f).turn(0.02f).mount(ModuleKind.THRUSTER, 1));
    public static final DeferredItem<SectionItem> ROTOR_ARM_MK2 = section("rotor_arm_mk2", BuiltinBodies.ROTOR_ARM, 2,
            s -> s.mass(0.04f).health(1f).turn(0.04f).wear(0.5f).mount(ModuleKind.THRUSTER, 1));
    public static final DeferredItem<SectionItem> TOOL_CLAW = section("tool_claw", BuiltinBodies.TOOL_CLAW, 1,
            s -> s.mass(0.05f).mount(ModuleKind.TOOL, 2));

    // ---- Diver sections (tier 1, so a Core Mk I runs them) ------------------------------------------------

    /**
     * The Diver's core section. A full Diver comes to the owner's numbers of 2026-12-22 (16 health, +0.5 reach, two tools, two storage pods, a
     * sensor) and to mass 1.1 and budget 3.6 without modules, between the Drone's 0.5 and 2.2 and the Mech's 2.1 and 5.
     */
    public static final DeferredItem<SectionItem> DIVER_SUIT = section("diver_suit", BuiltinBodies.DIVER_SUIT, 1,
            s -> s.mass(0.5f).budget(2.4f).health(8f).intake(1.25f).rows(1).mount(ModuleKind.CORE, 1).mount(ModuleKind.UTILITY, 1)
                    .mount(ModuleKind.COSMETIC, 1).chassis(BuiltinBodies.DIVER));
    public static final DeferredItem<SectionItem> DIVER_HELMET = section("diver_helmet", BuiltinBodies.DIVER_HELMET, 1,
            s -> s.mass(0.1f).health(2f).mount(ModuleKind.SENSOR, 1));
    public static final DeferredItem<SectionItem> DIVER_ARM = section("diver_arm", BuiltinBodies.DIVER_ARM, 1,
            s -> s.mass(0.1f).budget(0.2f).health(1f).reach(0.25f).mount(ModuleKind.TOOL, 1));
    public static final DeferredItem<SectionItem> DIVER_LEG = section("diver_leg", BuiltinBodies.DIVER_LEG, 1,
            s -> s.mass(0.1f).budget(0.2f).health(1f).stability(0.15f));
    public static final DeferredItem<SectionItem> DIVER_TANK = section("diver_tank", BuiltinBodies.DIVER_TANK, 1,
            s -> s.mass(0.05f).budget(0.2f).health(1f).mount(ModuleKind.STORAGE, 1).mount(ModuleKind.THRUSTER, 1));

    /** The Diver's first pack: a small bot on the back that flies stacks to and from its home storage. */
    public static final DeferredItem<SectionItem> RUNNER_PACK = ITEMS.register("runner_pack", () -> new SectionItem(new Item.Properties().stacksTo(1)
            .component(ModDataComponents.SECTION.get(), new SectionBuilder(BuiltinBodies.PACK, 1).mass(0.15f).build())
            .component(ModDataComponents.RUNNER.get(), new com.voidreclaimer.api.body.RunnerStats(2f))));
    /** The Crew pack: a short-range Uplink on the Diver's back (the owner's 64 blocks, 2026-12-22). */
    public static final DeferredItem<SectionItem> CREW_PACK = ITEMS.register("crew_pack", () -> new SectionItem(new Item.Properties().stacksTo(1)
            .component(ModDataComponents.SECTION.get(), new SectionBuilder(BuiltinBodies.PACK, 1).mass(0.15f).build())
            .component(ModDataComponents.UPLINK.get(), new com.voidreclaimer.api.body.UplinkStats(64.0))));

    /** The Diver's fourth pack: two arms that lift one block whole, carry it and set it down. */
    public static final DeferredItem<SectionItem> LIFTER_PACK = ITEMS.register("lifter_pack", () -> new SectionItem(new Item.Properties().stacksTo(1)
            .component(ModDataComponents.SECTION.get(), new SectionBuilder(BuiltinBodies.PACK, 1).mass(0.15f).build())
            .component(ModDataComponents.LIFTER.get(), new com.voidreclaimer.api.body.LifterStats(0.5f))));

    /** The Diver's second pack: a coil and a boom that wake a wreck, 40 energy over five seconds. */
    public static final DeferredItem<SectionItem> WAKER_PACK = ITEMS.register("waker_pack", () -> new SectionItem(new Item.Properties().stacksTo(1)
            .component(ModDataComponents.SECTION.get(), new SectionBuilder(BuiltinBodies.PACK, 1).mass(0.15f).build())
            .component(ModDataComponents.WAKER.get(), new com.voidreclaimer.api.body.WakerStats(8f, 5f, 8f))));

    // ---- Mech sections (tier 2) ---------------------------------------------------------------------------

    /** The Mech's core section; was the Mech frame. A full Mech adds up to about the old frame's stats. */
    public static final DeferredItem<SectionItem> MECH_TORSO = section("mech_torso", BuiltinBodies.MECH_TORSO, 2,
            s -> s.mass(0.8f).budget(3.5f).health(8f).intake(1.5f).rows(2).mount(ModuleKind.CORE, 1).mount(ModuleKind.UTILITY, 1).mount(ModuleKind.STORAGE, 2)
                    .mount(ModuleKind.COSMETIC, 1).chassis(BuiltinBodies.MECH));
    public static final DeferredItem<SectionItem> MECH_PELVIS = section("mech_pelvis", BuiltinBodies.PELVIS, 2,
            s -> s.mass(0.2f).budget(0.5f).health(2f).stability(0.1f).mount(ModuleKind.COSMETIC, 1));
    public static final DeferredItem<SectionItem> MECH_HEAD = section("mech_head", BuiltinBodies.HEAD, 2,
            s -> s.mass(0.15f).health(2f).mount(ModuleKind.SENSOR, 2));
    public static final DeferredItem<SectionItem> MECH_UPPER_ARM = section("mech_upper_arm", BuiltinBodies.UPPER_ARM, 2,
            s -> s.mass(0.1f).budget(0.25f).health(1f).reach(0.25f));
    public static final DeferredItem<SectionItem> MECH_FOREARM = section("mech_forearm", BuiltinBodies.FOREARM, 2,
            s -> s.mass(0.1f).health(1f).reach(0.25f));
    public static final DeferredItem<SectionItem> MECH_FOREARM_MK2 = section("mech_forearm_mk2", BuiltinBodies.FOREARM, 2,
            s -> s.mass(0.1f).health(1.5f).reach(0.25f).wear(0.5f).mount(ModuleKind.TOOL, 1));
    public static final DeferredItem<SectionItem> MECH_HAND = section("mech_hand", BuiltinBodies.HAND, 2,
            s -> s.mass(0.05f).mount(ModuleKind.TOOL, 1));
    public static final DeferredItem<SectionItem> MECH_THIGH = section("mech_thigh", BuiltinBodies.THIGH, 2,
            s -> s.mass(0.1f).budget(0.25f).health(1f).stability(0.1f));
    public static final DeferredItem<SectionItem> MECH_SHIN = section("mech_shin", BuiltinBodies.SHIN, 2,
            s -> s.mass(0.08f).health(1f).stability(0.05f).mount(ModuleKind.THRUSTER, 1));
    public static final DeferredItem<SectionItem> MECH_SHIN_MK2 = section("mech_shin_mk2", BuiltinBodies.SHIN, 2,
            s -> s.mass(0.08f).health(1.5f).stability(0.1f).wear(0.5f).mount(ModuleKind.THRUSTER, 1));
    public static final DeferredItem<SectionItem> MECH_FOOT = section("mech_foot", BuiltinBodies.FOOT, 2,
            s -> s.mass(0.05f).stability(0.1f).mount(ModuleKind.THRUSTER, 1));

    // ---- Colossus sections (tier 3; the torso is the core section; the Mech's limbs fill the rest) ---------

    /**
     * The Colossus's core section. With the Mech's limbs on the other sockets, a basic body comes to the Calls' numbers (health 40, mass 8 with its modules,
     * budget 12; row n1119m-colossus-numbers). The heavy pieces weigh 3.84 in all and the limbs 0.86, so the half turn of row n1119m-colossus-turn is
     * turn 0.2 over mass 8: 60 degrees a second (3 s), see {@code BodyHeading}. Its reach is the +6 of row n1119m-colossus-reach (10.5 with the player's 4.5; the Mech's arms
     * it keeps add 1 more).
     */
    public static final DeferredItem<SectionItem> COLOSSUS_TORSO = section("colossus_torso", BuiltinBodies.COLOSSUS_TORSO, 3,
            s -> s.mass(1.7f).budget(6f).health(12f).reach(6f).intake(2f).rows(3).turn(0.05f).mount(ModuleKind.CORE, 1).mount(ModuleKind.UTILITY, 2)
                    .mount(ModuleKind.STORAGE, 2).mount(ModuleKind.COSMETIC, 1).chassis(BuiltinBodies.COLOSSUS));
    public static final DeferredItem<SectionItem> COLOSSUS_PELVIS = section("colossus_pelvis", BuiltinBodies.COLOSSUS_PELVIS, 3,
            s -> s.mass(0.7f).budget(2f).health(6f).stability(0.2f).turn(0.05f).mount(ModuleKind.COSMETIC, 1));
    public static final DeferredItem<SectionItem> COLOSSUS_HEAD = section("colossus_head", BuiltinBodies.COLOSSUS_HEAD, 3,
            s -> s.mass(0.4f).health(4f).mount(ModuleKind.SENSOR, 3));
    /** Two tool mounts a hand: the builder's (row n1119m-colossus-storage). */
    public static final DeferredItem<SectionItem> COLOSSUS_HAND = section("colossus_hand", BuiltinBodies.COLOSSUS_HAND, 3,
            s -> s.mass(0.25f).health(2f).mount(ModuleKind.TOOL, 2));
    /** The jetpack and a second pair of storage mounts: what the hauler carries on its back. */
    public static final DeferredItem<SectionItem> COLOSSUS_BACK_FRAME = section("colossus_back_frame", BuiltinBodies.COLOSSUS_BACK_FRAME, 3,
            s -> s.mass(0.54f).budget(3f).health(6f).turn(0.1f).mount(ModuleKind.STORAGE, 2).mount(ModuleKind.THRUSTER, 1));

    /** A saved body design: save, rebuild from the inventory, queue what's missing. */
    public static final DeferredItem<com.voidreclaimer.body.part.BlueprintItem> BODY_BLUEPRINT = ITEMS.register("body_blueprint",
            () -> new com.voidreclaimer.body.part.BlueprintItem(new Item.Properties().stacksTo(1)));

    /** The Helper Drone: sneak-use on two inventories to link them, then release it. */
    public static final DeferredItem<com.voidreclaimer.helper.HelperDroneItem> HELPER_DRONE = ITEMS.register("helper_drone",
            () -> new com.voidreclaimer.helper.HelperDroneItem(new Item.Properties().stacksTo(16)));

    // ---- blocks -------------------------------------------------------------------------------------------

    public static final DeferredItem<BlockItem> SCAFFOLD = ITEMS.registerSimpleBlockItem(ModBlocks.SCAFFOLD);
    public static final DeferredItem<BlockItem> AIRSHIP_ENVELOPE = ITEMS.registerSimpleBlockItem(ModBlocks.AIRSHIP_ENVELOPE);
    public static final DeferredItem<BlockItem> GONDOLA_HULL = ITEMS.registerSimpleBlockItem(ModBlocks.GONDOLA_HULL);
    public static final DeferredItem<BlockItem> AIRSHIP_PROPELLER = ITEMS.registerSimpleBlockItem(ModBlocks.AIRSHIP_PROPELLER);
    public static final DeferredItem<BlockItem> BIO_ENGINE = ITEMS.registerSimpleBlockItem(ModBlocks.BIO_ENGINE);
    public static final DeferredItem<BlockItem> TERRAFORMING_SPIRE = ITEMS.registerSimpleBlockItem(ModBlocks.TERRAFORMING_SPIRE);
    public static final DeferredItem<BlockItem> CHEMICAL_THRUSTER = ITEMS.registerSimpleBlockItem(ModBlocks.CHEMICAL_THRUSTER);
    public static final DeferredItem<BlockItem> ION_THRUSTER = ITEMS.registerSimpleBlockItem(ModBlocks.ION_THRUSTER);
    public static final DeferredItem<BlockItem> HELM = ITEMS.registerSimpleBlockItem(ModBlocks.HELM);
    public static final DeferredItem<BlockItem> STATION_CORE = ITEMS.registerSimpleBlockItem(ModBlocks.STATION_CORE);
    public static final DeferredItem<BlockItem> STATION_ANCHOR = ITEMS.registerSimpleBlockItem(ModBlocks.STATION_ANCHOR);
    public static final DeferredItem<BlockItem> HOLO_PROJECTOR = ITEMS.registerSimpleBlockItem(ModBlocks.HOLO_PROJECTOR);
    public static final DeferredItem<BlockItem> DOCKING_CLAMP = ITEMS.registerSimpleBlockItem(ModBlocks.DOCKING_CLAMP);
    public static final DeferredItem<BlockItem> HANGAR_CRADLE = ITEMS.registerSimpleBlockItem(ModBlocks.HANGAR_CRADLE);
    public static final DeferredItem<BlockItem> REPAIR_BAY = ITEMS.registerSimpleBlockItem(ModBlocks.REPAIR_BAY);
    public static final DeferredItem<BlockItem> REPAIR_BAY_FRAME = ITEMS.registerSimpleBlockItem(ModBlocks.REPAIR_BAY_FRAME);
    public static final DeferredItem<BlockItem> ASTEROID_TUG = ITEMS.registerSimpleBlockItem(ModBlocks.ASTEROID_TUG);
    public static final DeferredItem<BlockItem> MAG_CLAMP = ITEMS.registerSimpleBlockItem(ModBlocks.MAG_CLAMP);
    public static final DeferredItem<BlockItem> CREW_STATION = ITEMS.registerSimpleBlockItem(ModBlocks.CREW_STATION);
    public static final DeferredItem<BlockItem> UPLINK_SEAT = ITEMS.registerSimpleBlockItem(ModBlocks.UPLINK_SEAT);
    public static final DeferredItem<BlockItem> RELAY = ITEMS.registerSimpleBlockItem(ModBlocks.RELAY);
    public static final DeferredItem<BlockItem> GRAVITY_GENERATOR = ITEMS.registerSimpleBlockItem(ModBlocks.GRAVITY_GENERATOR);
    public static final DeferredItem<BlockItem> ARTIFICIAL_MASS = ITEMS.registerSimpleBlockItem(ModBlocks.ARTIFICIAL_MASS);
    public static final DeferredItem<BlockItem> CHARGING_PAD = ITEMS.registerSimpleBlockItem(ModBlocks.CHARGING_PAD);
    public static final DeferredItem<BlockItem> HEATER = ITEMS.registerSimpleBlockItem(ModBlocks.HEATER);
    public static final DeferredItem<BlockItem> FABRICATOR = ITEMS.registerSimpleBlockItem(ModBlocks.FABRICATOR);
    public static final DeferredItem<BlockItem> STORAGE_LINK_CABLE = ITEMS.registerSimpleBlockItem(ModBlocks.STORAGE_LINK_CABLE);
    public static final DeferredItem<BlockItem> STORAGE_LABEL = ITEMS.registerSimpleBlockItem(ModBlocks.STORAGE_LABEL);
    public static final DeferredItem<BlockItem> BLUEPRINT_PRINTER = ITEMS.registerSimpleBlockItem(ModBlocks.BLUEPRINT_PRINTER);
    public static final DeferredItem<BlockItem> DUST_TANK = ITEMS.registerSimpleBlockItem(ModBlocks.DUST_TANK);
    public static final DeferredItem<BlockItem> CARGO_RAILGUN = ITEMS.registerSimpleBlockItem(ModBlocks.CARGO_RAILGUN);
    public static final DeferredItem<BlockItem> RAILGUN_CATCHER = ITEMS.registerSimpleBlockItem(ModBlocks.RAILGUN_CATCHER);
    /** Cuts whole blocks into pieces and puts pieces together ({@code hull/PlateCarverItem}). */
    public static final DeferredItem<com.voidreclaimer.hull.PlateCarverItem> PLATE_CARVER = ITEMS.registerItem("plate_carver",
            com.voidreclaimer.hull.PlateCarverItem::new, new Item.Properties().stacksTo(1));
    /** Puts up glass domes of Viewports ({@code hull/DomeBuilderItem}). */
    public static final DeferredItem<com.voidreclaimer.hull.DomeBuilderItem> DOME_BUILDER = ITEMS.registerItem("dome_builder",
            com.voidreclaimer.hull.DomeBuilderItem::new, new Item.Properties().stacksTo(1));
    /** Paints markings into the sides of whole hull plates ({@code hull/StencilItem}). */
    public static final DeferredItem<com.voidreclaimer.hull.StencilItem> STENCIL = ITEMS.registerItem("stencil",
            com.voidreclaimer.hull.StencilItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<com.voidreclaimer.railgun.SensorCardItem> SENSOR_CARD = ITEMS.registerItem("sensor_card",
            com.voidreclaimer.railgun.SensorCardItem::new, new Item.Properties().stacksTo(1));
    /** A Launch Complex payload that carries one Railgun-Catcher link between two worlds; one a stack, since each notes its own link. */
    public static final DeferredItem<com.voidreclaimer.railgun.CargoRelayItem> CARGO_RELAY = ITEMS.registerItem("cargo_relay",
            com.voidreclaimer.railgun.CargoRelayItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<BlockItem> PROBE_LAUNCHER = ITEMS.registerSimpleBlockItem(ModBlocks.PROBE_LAUNCHER);
    /** What a Probe Launcher's payload rides in: one a shot. */
    public static final DeferredItem<net.minecraft.world.item.Item> PROBE_CASING = ITEMS.<net.minecraft.world.item.Item>registerItem("probe_casing", DescribedItem::new);
    /** A probe payload that finds every black hole near where it lands, and is used up (black holes Phase 3 PR 4). */
    public static final DeferredItem<net.minecraft.world.item.Item> SURVEY_PROBE = ITEMS.<net.minecraft.world.item.Item>registerItem("survey_probe", DescribedItem::new);
    /** One more step of range and speed for a Probe Launcher, which starts weak and takes many. */
    public static final DeferredItem<net.minecraft.world.item.Item> LAUNCHER_COIL = ITEMS.<net.minecraft.world.item.Item>registerItem("launcher_coil", DescribedItem::new, new net.minecraft.world.item.Item.Properties().stacksTo(1));
    public static final DeferredItem<BlockItem> RELIC_HULL = ITEMS.registerSimpleBlockItem(ModBlocks.RELIC_HULL);
    public static final DeferredItem<BlockItem> RELIC_SEAT = ITEMS.registerSimpleBlockItem(ModBlocks.RELIC_SEAT);
    public static final DeferredItem<BlockItem> RELIC_CASING = ITEMS.registerSimpleBlockItem(ModBlocks.RELIC_CASING);
    public static final DeferredItem<BlockItem> RELIC_ARRAY = ITEMS.registerSimpleBlockItem(ModBlocks.RELIC_ARRAY);
    public static final DeferredItem<BlockItem> ENGINE_ASSEMBLY = ITEMS.registerSimpleBlockItem(ModBlocks.ENGINE_ASSEMBLY);
    public static final DeferredItem<BlockItem> REACTOR_HOUSING = ITEMS.registerSimpleBlockItem(ModBlocks.REACTOR_HOUSING);
    public static final DeferredItem<BlockItem> CARGO_CRANE = ITEMS.registerSimpleBlockItem(ModBlocks.CARGO_CRANE);
    public static final DeferredItem<BlockItem> RELIC_SMASHED_INSTRUMENTS = ITEMS.registerSimpleBlockItem(ModBlocks.RELIC_SMASHED_INSTRUMENTS);
    public static final DeferredItem<BlockItem> RELIC_POD_CRADLE = ITEMS.registerSimpleBlockItem(ModBlocks.RELIC_POD_CRADLE);
    public static final DeferredItem<BlockItem> RELIC_CARGO_RACK = ITEMS.registerSimpleBlockItem(ModBlocks.RELIC_CARGO_RACK);
    public static final DeferredItem<BlockItem> RELIC_CROSSED_CHART = ITEMS.registerSimpleBlockItem(ModBlocks.RELIC_CROSSED_CHART);
    public static final DeferredItem<BlockItem> WRECK_NAV_LIGHT = ITEMS.registerSimpleBlockItem(ModBlocks.WRECK_NAV_LIGHT);
    public static final DeferredItem<BlockItem> WRECK_EMERGENCY_LIGHT = ITEMS.registerSimpleBlockItem(ModBlocks.WRECK_EMERGENCY_LIGHT);
    public static final DeferredItem<BlockItem> WRECK_SPARKS = ITEMS.registerSimpleBlockItem(ModBlocks.WRECK_SPARKS);
    public static final DeferredItem<BlockItem> WRECK_DOOR = ITEMS.registerSimpleBlockItem(ModBlocks.WRECK_DOOR);
    public static final DeferredItem<BlockItem> RELIC_LOCKER = ITEMS.registerSimpleBlockItem(ModBlocks.RELIC_LOCKER);
    /** A wreck's memory, cut out whole. It carries its kind in {@code ModDataComponents.RELIC_KIND}, and a Monolith decodes it into one log. */
    public static final DeferredItem<net.minecraft.world.item.Item> DATA_CORE = ITEMS.registerSimpleItem("data_core", new net.minecraft.world.item.Item.Properties().stacksTo(16));
    /** A piece of a memory, found in small wrecks. Four of a kind make one log. */
    public static final DeferredItem<net.minecraft.world.item.Item> DATA_SHARD = ITEMS.registerSimpleItem("data_shard");
    /** Twisted metal from a wreck, worth a little dust. */
    /** Plans from a wreck, teaching one thing, for good, when used. */
    public static final DeferredItem<com.voidreclaimer.relic.SchematicItem> SCHEMATIC = ITEMS.registerItem("schematic", com.voidreclaimer.relic.SchematicItem::new, new net.minecraft.world.item.Item.Properties().stacksTo(1));
    public static final DeferredItem<com.voidreclaimer.relic.ScrapItem> RELIC_SCRAP = ITEMS.registerItem("relic_scrap", com.voidreclaimer.relic.ScrapItem::new);
    public static final DeferredItem<BlockItem> DATA_MONOLITH = ITEMS.registerSimpleBlockItem(ModBlocks.DATA_MONOLITH);
    public static final DeferredItem<BlockItem> MONOLITH_STONE = ITEMS.registerSimpleBlockItem(ModBlocks.MONOLITH_STONE);
    public static final DeferredItem<BlockItem> SHIELD_PYLON = ITEMS.registerSimpleBlockItem(ModBlocks.SHIELD_PYLON);
    /** What a Shield Pylon takes. One to a stack, so a load of them wants a ship. */
    public static final DeferredItem<net.minecraft.world.item.Item> SHIELD_CELL = ITEMS.<net.minecraft.world.item.Item>registerItem("shield_cell", DescribedItem::new, new net.minecraft.world.item.Item.Properties().stacksTo(1));
    public static final DeferredItem<BlockItem> PYLON_STONE = ITEMS.registerSimpleBlockItem(ModBlocks.PYLON_STONE);
    public static final DeferredItem<com.voidreclaimer.link.RemoteShellItem> DRONE_SHELL = remoteShell("drone_shell", com.voidreclaimer.body.BuiltinBodies.DRONE);
    public static final DeferredItem<com.voidreclaimer.link.RemoteShellItem> DIVER_SHELL = remoteShell("diver_shell", com.voidreclaimer.body.BuiltinBodies.DIVER);
    public static final DeferredItem<com.voidreclaimer.link.RemoteShellItem> MECH_SHELL = remoteShell("mech_shell", com.voidreclaimer.body.BuiltinBodies.MECH);
    public static final DeferredItem<com.voidreclaimer.link.RemoteShellItem> COLOSSUS_SHELL = remoteShell("colossus_shell", com.voidreclaimer.body.BuiltinBodies.COLOSSUS);
    public static final DeferredItem<BlockItem> PORTAL_FRAME = ITEMS.registerSimpleBlockItem(ModBlocks.PORTAL_FRAME);
    public static final DeferredItem<com.voidreclaimer.earth.PortalIgniterItem> PORTAL_IGNITER = ITEMS.registerItem("portal_igniter",
            com.voidreclaimer.earth.PortalIgniterItem::new, new net.minecraft.world.item.Item.Properties().stacksTo(16));
    public static final DeferredItem<com.voidreclaimer.earth.PlanetaryGridItem> PLANETARY_GRID = ITEMS.registerItem("planetary_grid",
            com.voidreclaimer.earth.PlanetaryGridItem::new, new net.minecraft.world.item.Item.Properties());
    public static final DeferredItem<BlockItem> ASHEN_SLAG = ITEMS.registerSimpleBlockItem(ModBlocks.ASHEN_SLAG);
    public static final DeferredItem<BlockItem> ASTEROID_SILICATE =ITEMS.registerSimpleBlockItem(ModBlocks.ASTEROID_SILICATE);
    public static final DeferredItem<BlockItem> ASTEROID_ICE = ITEMS.registerSimpleBlockItem(ModBlocks.ASTEROID_ICE);
    public static final DeferredItem<BlockItem> ASTEROID_CARBON = ITEMS.registerSimpleBlockItem(ModBlocks.ASTEROID_CARBON);
    public static final DeferredItem<BlockItem> ASTEROID_METALLIC = ITEMS.registerSimpleBlockItem(ModBlocks.ASTEROID_METALLIC);
    public static final DeferredItem<BlockItem> CRYSTAL_SILICATE = ITEMS.registerSimpleBlockItem(ModBlocks.CRYSTAL_SILICATE);
    public static final DeferredItem<BlockItem> CRYSTAL_ICE = ITEMS.registerSimpleBlockItem(ModBlocks.CRYSTAL_ICE);
    public static final DeferredItem<BlockItem> CRYSTAL_CARBON = ITEMS.registerSimpleBlockItem(ModBlocks.CRYSTAL_CARBON);
    public static final DeferredItem<BlockItem> CRYSTAL_METALLIC = ITEMS.registerSimpleBlockItem(ModBlocks.CRYSTAL_METALLIC);
    public static final DeferredItem<BlockItem> ASTEROID_IRON_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.ASTEROID_IRON_ORE);
    public static final DeferredItem<BlockItem> ASTEROID_COPPER_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.ASTEROID_COPPER_ORE);
    public static final DeferredItem<BlockItem> ASTEROID_ZINC_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.ASTEROID_ZINC_ORE);
    public static final DeferredItem<BlockItem> ASTEROID_GOLD_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.ASTEROID_GOLD_ORE);
    public static final DeferredItem<BlockItem> ASTEROID_COAL_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.ASTEROID_COAL_ORE);
    public static final DeferredItem<BlockItem> ASTEROID_LEAD_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.ASTEROID_LEAD_ORE);
    public static final DeferredItem<BlockItem> ASTEROID_NICKEL_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.ASTEROID_NICKEL_ORE);
    public static final DeferredItem<BlockItem> ASTEROID_LITHIUM_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.ASTEROID_LITHIUM_ORE);
    public static final DeferredItem<BlockItem> ASTEROID_VOID_ALLOY_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.ASTEROID_VOID_ALLOY_ORE);
    public static final DeferredItem<BlockItem> ASTEROID_REDSTONE_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.ASTEROID_REDSTONE_ORE);
    public static final DeferredItem<BlockItem> ASTEROID_QUARTZ_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.ASTEROID_QUARTZ_ORE);
    public static final DeferredItem<BlockItem> ASTEROID_PLATINUM_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.ASTEROID_PLATINUM_ORE);
    /** The asteroid stones' items, by name, in {@link ModBlocks#STONE_TYPES}' order. */
    public static final Map<String, DeferredItem<BlockItem>> ASTEROID_STONES = asteroidStones();

    public static final DeferredItem<BlockItem> VIEWPORT = ITEMS.registerItem("viewport", p -> new com.voidreclaimer.hull.PlateItem(com.voidreclaimer.hull.PlateFamily.VIEWPORT, p));
    public static final DeferredItem<BlockItem> VIEWPORT_PANE = ITEMS.registerSimpleBlockItem(ModBlocks.VIEWPORT_PANE);
    public static final DeferredItem<BlockItem> DECK_GRATING = ITEMS.registerSimpleBlockItem(ModBlocks.DECK_GRATING);
    public static final DeferredItem<BlockItem> DECK_GRATING_SLAB = ITEMS.registerSimpleBlockItem(ModBlocks.DECK_GRATING_SLAB);
    public static final DeferredItem<BlockItem> HULL_FRAME = ITEMS.registerSimpleBlockItem(ModBlocks.HULL_FRAME);
    public static final DeferredItem<BlockItem> HULL_TRUSS = ITEMS.registerSimpleBlockItem(ModBlocks.HULL_TRUSS);
    public static final DeferredItem<BlockItem> BRASS_TRIM_STRIP = ITEMS.registerSimpleBlockItem(ModBlocks.BRASS_TRIM_STRIP);
    public static final DeferredItem<com.voidreclaimer.hull.MarkingItem> MARKING = ITEMS.registerItem("marking",
            properties -> new com.voidreclaimer.hull.MarkingItem(ModBlocks.MARKING.get(), properties));
    public static final DeferredItem<BlockItem> COPPER_TRIM_STRIP = ITEMS.registerSimpleBlockItem(ModBlocks.COPPER_TRIM_STRIP);
    public static final DeferredItem<BlockItem> DECK_RAILING = ITEMS.registerSimpleBlockItem(ModBlocks.DECK_RAILING);
    public static final DeferredItem<BlockItem> HULL_RUNGS = ITEMS.registerSimpleBlockItem(ModBlocks.HULL_RUNGS);
    public static final DeferredItem<BlockItem> ANTENNA_MAST = ITEMS.registerSimpleBlockItem(ModBlocks.ANTENNA_MAST);
    public static final DeferredItem<BlockItem> LANDING_LEG = ITEMS.registerSimpleBlockItem(ModBlocks.LANDING_LEG);
    public static final DeferredItem<BlockItem> RADIATOR_PANEL = ITEMS.registerSimpleBlockItem(ModBlocks.RADIATOR_PANEL);
    public static final DeferredItem<BlockItem> PORTHOLE = ITEMS.registerSimpleBlockItem(ModBlocks.PORTHOLE);
    public static final DeferredItem<BlockItem> BRIDGE_CONSOLE = ITEMS.registerSimpleBlockItem(ModBlocks.BRIDGE_CONSOLE);
    public static final DeferredItem<BlockItem> GRAB_RAIL = ITEMS.registerSimpleBlockItem(ModBlocks.GRAB_RAIL);
    public static final DeferredItem<BlockItem> CABLE_TRAY = ITEMS.registerSimpleBlockItem(ModBlocks.CABLE_TRAY);
    public static final DeferredItem<BlockItem> ANTENNA_DISH = ITEMS.registerSimpleBlockItem(ModBlocks.ANTENNA_DISH);
    public static final DeferredItem<BlockItem> CONTAINER_LATCH = ITEMS.registerSimpleBlockItem(ModBlocks.CONTAINER_LATCH);
    public static final DeferredItem<BlockItem> CARGO_NET = ITEMS.registerSimpleBlockItem(ModBlocks.CARGO_NET);
    public static final DeferredItem<BlockItem> CARGO_CRATE = ITEMS.registerSimpleBlockItem(ModBlocks.CARGO_CRATE);
    public static final DeferredItem<BlockItem> DOCK_STRUT = ITEMS.registerSimpleBlockItem(ModBlocks.DOCK_STRUT);
    public static final DeferredItem<BlockItem> TOOL_RACK = ITEMS.registerSimpleBlockItem(ModBlocks.TOOL_RACK);
    public static final DeferredItem<BlockItem> WALL_SHELF = ITEMS.registerSimpleBlockItem(ModBlocks.WALL_SHELF);
    public static final DeferredItem<BlockItem> TOOL_HOOKS = ITEMS.registerSimpleBlockItem(ModBlocks.TOOL_HOOKS);
    public static final DeferredItem<BlockItem> PARTS_SHELF = ITEMS.registerSimpleBlockItem(ModBlocks.PARTS_SHELF);
    public static final DeferredItem<BlockItem> CABLE_REEL = ITEMS.registerSimpleBlockItem(ModBlocks.CABLE_REEL);
    public static final DeferredItem<BlockItem> BUNK = ITEMS.registerSimpleBlockItem(ModBlocks.BUNK);
    public static final DeferredItem<BlockItem> CREW_LOCKER = ITEMS.registerSimpleBlockItem(ModBlocks.CREW_LOCKER);
    public static final DeferredItem<BlockItem> GALLEY_COUNTER = ITEMS.registerSimpleBlockItem(ModBlocks.GALLEY_COUNTER);
    public static final DeferredItem<BlockItem> TABLE = ITEMS.registerSimpleBlockItem(ModBlocks.TABLE);
    public static final DeferredItem<BlockItem> STOOL = ITEMS.registerSimpleBlockItem(ModBlocks.STOOL);
    public static final DeferredItem<BlockItem> WALL_SCREEN = ITEMS.registerSimpleBlockItem(ModBlocks.WALL_SCREEN);
    public static final DeferredItem<BlockItem> FLOATING_CLUTTER = ITEMS.registerSimpleBlockItem(ModBlocks.FLOATING_CLUTTER);
    public static final DeferredItem<BlockItem> PLANT_TRAY = ITEMS.registerSimpleBlockItem(ModBlocks.PLANT_TRAY);
    public static final DeferredItem<BlockItem> SUIT_RACK = ITEMS.registerSimpleBlockItem(ModBlocks.SUIT_RACK);
    public static final DeferredItem<BlockItem> POSTER = ITEMS.registerSimpleBlockItem(ModBlocks.POSTER);
    public static final DeferredItem<BlockItem> MEDICINE_CABINET = ITEMS.registerSimpleBlockItem(ModBlocks.MEDICINE_CABINET);
    public static final DeferredItem<BlockItem> ENGINE_HOUSING = ITEMS.registerSimpleBlockItem(ModBlocks.ENGINE_HOUSING);
    public static final DeferredItem<BlockItem> ENGINE_BELL = ITEMS.registerSimpleBlockItem(ModBlocks.ENGINE_BELL);
    public static final DeferredItem<BlockItem> STRAPPED_FUEL_TANK = ITEMS.registerSimpleBlockItem(ModBlocks.STRAPPED_FUEL_TANK);
    public static final DeferredItem<BlockItem> INTAKE = ITEMS.registerSimpleBlockItem(ModBlocks.INTAKE);
    /** The pieces of a station tube, by the id of the block each is named after. */
    public static final Map<String, DeferredItem<com.voidreclaimer.hull.tube.TubeItem>> TUBES = tubes();

    private static Map<String, DeferredItem<com.voidreclaimer.hull.tube.TubeItem>> tubes() {
        Map<String, DeferredItem<com.voidreclaimer.hull.tube.TubeItem>> tubes = new java.util.LinkedHashMap<>();
        for (int width : new int[] {3, 5}) {
            for (var kind : List.of(com.voidreclaimer.hull.tube.TubeKind.SECTION, com.voidreclaimer.hull.tube.TubeKind.WINDOW, com.voidreclaimer.hull.tube.TubeKind.CAP,
                    com.voidreclaimer.hull.tube.TubeKind.CROSSING, com.voidreclaimer.hull.tube.TubeKind.BEND, com.voidreclaimer.hull.tube.TubeKind.COLLAR)) {
                if (kind == com.voidreclaimer.hull.tube.TubeKind.COLLAR && width != 3) {
                    continue;
                }
                String name = ModBlocks.tube(kind, width);
                tubes.put(name, ITEMS.registerItem(name, p -> new com.voidreclaimer.hull.tube.TubeItem(kind, made -> ModBlocks.TUBES.get(ModBlocks.tube(made, width)).get(), p)));
            }
        }
        return java.util.Collections.unmodifiableMap(tubes);
    }

    public static final DeferredItem<BlockItem> HULL_VENT = ITEMS.registerSimpleBlockItem(ModBlocks.HULL_VENT);
    public static final DeferredItem<BlockItem> HULL_GRILLE = ITEMS.registerSimpleBlockItem(ModBlocks.HULL_GRILLE);
    public static final DeferredItem<BlockItem> HULL_PIPE = ITEMS.registerSimpleBlockItem(ModBlocks.HULL_PIPE);
    public static final DeferredItem<net.minecraft.world.item.DoubleHighBlockItem> HULL_DOOR = ITEMS.register("hull_door",
            () -> new net.minecraft.world.item.DoubleHighBlockItem(ModBlocks.HULL_DOOR.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> HULL_HATCH = ITEMS.registerSimpleBlockItem(ModBlocks.HULL_HATCH);
    public static final DeferredItem<net.minecraft.world.item.DoubleHighBlockItem> PRESSURE_DOOR = ITEMS.register("pressure_door",
            () -> new net.minecraft.world.item.DoubleHighBlockItem(ModBlocks.PRESSURE_DOOR.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> BLAST_DOOR = ITEMS.registerSimpleBlockItem(ModBlocks.BLAST_DOOR);
    public static final DeferredItem<BlockItem> HANGAR_DOOR = ITEMS.registerSimpleBlockItem(ModBlocks.HANGAR_DOOR);
    public static final DeferredItem<BlockItem> AIRLOCK_PANEL = ITEMS.registerSimpleBlockItem(ModBlocks.AIRLOCK_PANEL);
    public static final DeferredItem<BlockItem> AIR_VENT = ITEMS.registerSimpleBlockItem(ModBlocks.AIR_VENT);
    public static final DeferredItem<BlockItem> HULL_LINK = ITEMS.registerSimpleBlockItem(ModBlocks.HULL_LINK);
    public static final DeferredItem<BlockItem> SLIDING_HATCH = ITEMS.registerSimpleBlockItem(ModBlocks.SLIDING_HATCH);
    public static final DeferredItem<BlockItem> IRIS_HATCH = ITEMS.registerSimpleBlockItem(ModBlocks.IRIS_HATCH);
    public static final DeferredItem<BlockItem> HULL_LAMP = ITEMS.registerItem("hull_lamp", p -> new com.voidreclaimer.hull.PlateItem(com.voidreclaimer.hull.PlateFamily.LAMP, p));
    public static final DeferredItem<BlockItem> WIRED_HULL_PLATE = ITEMS.registerItem("wired_hull_plate", p -> new com.voidreclaimer.hull.PlateItem(com.voidreclaimer.hull.PlateFamily.WIRED_PLATE, p));
    public static final DeferredItem<BlockItem> WIRED_CONDUIT = ITEMS.registerSimpleBlockItem(ModBlocks.WIRED_CONDUIT);
    public static final DeferredItem<BlockItem> HULL_BATTERY = ITEMS.registerSimpleBlockItem(ModBlocks.HULL_BATTERY);
    public static final DeferredItem<BlockItem> JUMP_DRIVE = ITEMS.registerSimpleBlockItem(ModBlocks.JUMP_DRIVE);
    public static final DeferredItem<BlockItem> MATTER_EXTRACTOR = ITEMS.registerSimpleBlockItem(ModBlocks.MATTER_EXTRACTOR);
    public static final DeferredItem<BlockItem> LIGHT_STRIP = ITEMS.registerSimpleBlockItem(ModBlocks.LIGHT_STRIP);
    public static final DeferredItem<BlockItem> NAV_LIGHT = ITEMS.registerSimpleBlockItem(ModBlocks.NAV_LIGHT);
    public static final DeferredItem<BlockItem> ALARM_LIGHT = ITEMS.registerSimpleBlockItem(ModBlocks.ALARM_LIGHT);
    public static final DeferredItem<BlockItem> ALARM_PANEL = ITEMS.registerSimpleBlockItem(ModBlocks.ALARM_PANEL);
    public static final DeferredItem<BlockItem> HULL_CAMERA = ITEMS.registerSimpleBlockItem(ModBlocks.HULL_CAMERA);
    public static final DeferredItem<BlockItem> REGISTRY_PLATE = ITEMS.registerSimpleBlockItem(ModBlocks.REGISTRY_PLATE);
    public static final DeferredItem<BlockItem> VIDEO_SCREEN = ITEMS.registerSimpleBlockItem(ModBlocks.VIDEO_SCREEN);
    public static final DeferredItem<com.voidreclaimer.shipcam.FeedCardItem> FEED_CARD = ITEMS.registerItem("feed_card",
            com.voidreclaimer.shipcam.FeedCardItem::new, new Item.Properties().stacksTo(1));

    /** Every hull plating item, by block id: each grade's block (and its other shapes, {@code hull/PlateItem}), slab and stairs. */
    public static final Map<String, DeferredItem<BlockItem>> HULL = hull();

    private static Map<String, DeferredItem<BlockItem>> hull() {
        Map<String, DeferredItem<BlockItem>> items = new java.util.LinkedHashMap<>();
        ModBlocks.HULL.values().forEach(set -> {
            // The plate item makes the block and every other shape of it (hull/PlateItem).
            items.put(set.grade().name(), ITEMS.<BlockItem>registerItem(set.grade().name(), p -> new com.voidreclaimer.hull.PlateItem(com.voidreclaimer.hull.PlateFamily.of(set), p)));
            items.put(set.grade().slab(), ITEMS.registerSimpleBlockItem(set.slab()));
            items.put(set.grade().stairs(), ITEMS.registerSimpleBlockItem(set.stairs()));
        });
        return java.util.Collections.unmodifiableMap(items);
    }

    /** A Carved Block that was broken or picked up, with its pieces: not in the creative tab, for one with none is nothing. */
    public static final DeferredItem<BlockItem> CARVED_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.CARVED_BLOCK);

    /** Every Cover Frame's item, by block id: it makes the frame and every shape of it, as a plate's does. */
    public static final Map<String, DeferredItem<BlockItem>> COVER_FRAMES = coverFrames();

    private static Map<String, DeferredItem<BlockItem>> coverFrames() {
        Map<String, DeferredItem<BlockItem>> items = new java.util.LinkedHashMap<>();
        ModBlocks.COVER_FRAMES.values().forEach(set -> items.put(set.name(),
                ITEMS.<BlockItem>registerItem(set.name(), p -> new com.voidreclaimer.hull.PlateItem(com.voidreclaimer.hull.PlateFamily.of(set), p))));
        return java.util.Collections.unmodifiableMap(items);
    }

    private static Map<String, DeferredItem<BlockItem>> asteroidStones() {
        Map<String, DeferredItem<BlockItem>> items = new java.util.LinkedHashMap<>();
        ModBlocks.ASTEROID_STONES.forEach((name, block) -> items.put(name, ITEMS.registerSimpleBlockItem(block)));
        return java.util.Collections.unmodifiableMap(items);
    }
    public static final DeferredItem<BlockItem> RICH_ASTEROID_SILICATE = ITEMS.registerSimpleBlockItem(ModBlocks.RICH_ASTEROID_SILICATE);
    public static final DeferredItem<BlockItem> RICH_ASTEROID_ICE = ITEMS.registerSimpleBlockItem(ModBlocks.RICH_ASTEROID_ICE);
    public static final DeferredItem<BlockItem> RICH_ASTEROID_CARBON = ITEMS.registerSimpleBlockItem(ModBlocks.RICH_ASTEROID_CARBON);
    public static final DeferredItem<BlockItem> RICH_ASTEROID_METALLIC = ITEMS.registerSimpleBlockItem(ModBlocks.RICH_ASTEROID_METALLIC);
    public static final DeferredItem<BlockItem> DENSE_CORE = ITEMS.registerSimpleBlockItem(ModBlocks.DENSE_CORE);
    public static final DeferredItem<BlockItem> ELECTROLYZER = ITEMS.registerSimpleBlockItem(ModBlocks.ELECTROLYZER);
    public static final DeferredItem<BlockItem> SPINNER = ITEMS.registerSimpleBlockItem(ModBlocks.SPINNER);
    public static final DeferredItem<BlockItem> CLOUD_SIPHON = ITEMS.registerSimpleBlockItem(ModBlocks.CLOUD_SIPHON);
    public static final DeferredItem<BlockItem> KINETIC_DRIVE_BASE = ITEMS.registerSimpleBlockItem(ModBlocks.KINETIC_DRIVE_BASE);
    public static final DeferredItem<BlockItem> PAYLOAD_CHAMBER = ITEMS.registerSimpleBlockItem(ModBlocks.PAYLOAD_CHAMBER);
    public static final DeferredItem<BlockItem> MAGNETIC_BARREL_NOZZLE = ITEMS.registerSimpleBlockItem(ModBlocks.MAGNETIC_BARREL_NOZZLE);
    public static final DeferredItem<BlockItem> LAUNCH_CONTROLLER = ITEMS.registerSimpleBlockItem(ModBlocks.LAUNCH_CONTROLLER);
    public static final DeferredItem<BlockItem> QUANTUM_RECEIVER = ITEMS.registerSimpleBlockItem(ModBlocks.QUANTUM_RECEIVER);
    public static final DeferredItem<BlockItem> SOLAR_TRACKER = ITEMS.registerSimpleBlockItem(ModBlocks.SOLAR_TRACKER);
    public static final DeferredItem<BlockItem> SOLAR_TRACKER_MK2 = ITEMS.registerSimpleBlockItem(ModBlocks.SOLAR_TRACKER_MK2);
    public static final DeferredItem<BlockItem> STEAM_TURBINE = ITEMS.registerSimpleBlockItem(ModBlocks.STEAM_TURBINE);
    public static final DeferredItem<BlockItem> SOLAR_WING = ITEMS.registerSimpleBlockItem(ModBlocks.SOLAR_WING);
    public static final DeferredItem<BlockItem> SOLAR_PANEL = ITEMS.registerSimpleBlockItem(ModBlocks.SOLAR_PANEL);
    public static final DeferredItem<BlockItem> SWARM_DISH = ITEMS.registerSimpleBlockItem(ModBlocks.SWARM_DISH);
    public static final DeferredItem<BlockItem> POWERED_PRESS = ITEMS.registerSimpleBlockItem(ModBlocks.POWERED_PRESS);
    public static final DeferredItem<BlockItem> RECYCLER = ITEMS.registerSimpleBlockItem(ModBlocks.RECYCLER);
    public static final DeferredItem<BlockItem> GREENHOUSE = ITEMS.registerSimpleBlockItem(ModBlocks.GREENHOUSE);
    public static final DeferredItem<BlockItem> VESSEL_SENSOR = ITEMS.registerSimpleBlockItem(ModBlocks.VESSEL_SENSOR);
    public static final DeferredItem<BlockItem> TETHER_ANCHOR = ITEMS.registerSimpleBlockItem(ModBlocks.TETHER_ANCHOR);
    public static final DeferredItem<BlockItem> SKY_SENSOR = ITEMS.registerSimpleBlockItem(ModBlocks.SKY_SENSOR);
    public static final DeferredItem<BlockItem> SURVEY_SCANNER = ITEMS.registerSimpleBlockItem(ModBlocks.SURVEY_SCANNER);
    public static final DeferredItem<BlockItem> BACKUP_CORE = ITEMS.registerSimpleBlockItem(ModBlocks.BACKUP_CORE);

    private ModItems() {}

    private static DeferredItem<com.voidreclaimer.link.RemoteShellItem> remoteShell(String name, net.minecraft.resources.ResourceKey<com.voidreclaimer.api.body.Chassis> chassis) {
        return ITEMS.register(name, () -> new com.voidreclaimer.link.RemoteShellItem(
                new Item.Properties().stacksTo(1).component(ModDataComponents.SHELL_BODY.get(), chassis.location())));
    }

    private static DeferredItem<ModuleItem> module(String name, ModuleStats stats) {
        return ITEMS.register(name, () -> new ModuleItem(new Item.Properties().stacksTo(1).component(ModDataComponents.MODULE.get(), stats)));
    }

    private static DeferredItem<ModuleItem> tool(String name, ModuleStats stats, String type) {
        return ITEMS.register(name, () -> new ModuleItem(new Item.Properties().stacksTo(1)
                .component(ModDataComponents.MODULE.get(), stats)
                .component(ModDataComponents.TOOL_MODULE.get(), ToolModules.key(type))));
    }

    private static DeferredItem<SectionItem> section(String name, ResourceLocation socketType, int tier,
                                                     java.util.function.UnaryOperator<SectionBuilder> spec) {
        SectionStats stats = spec.apply(new SectionBuilder(socketType, tier)).build();
        return ITEMS.register(name, () -> new SectionItem(new Item.Properties().stacksTo(1).component(ModDataComponents.SECTION.get(), stats)));
    }

    /** Fluent {@link SectionStats} for the definitions above (zero for anything not set). */
    private static final class SectionBuilder {
        private final ResourceLocation socketType;
        private final int tier;
        private float mass, budget, health, reach, intake, stability, turn, wear;
        private int rows;
        private final Map<ModuleKind, Integer> mounts = new EnumMap<>(ModuleKind.class);
        private Optional<net.minecraft.resources.ResourceKey<com.voidreclaimer.api.body.Chassis>> chassis = Optional.empty();

        SectionBuilder(ResourceLocation socketType, int tier) {
            this.socketType = socketType;
            this.tier = tier;
        }

        SectionBuilder mass(float v) { mass = v; return this; }
        SectionBuilder budget(float v) { budget = v; return this; }
        SectionBuilder health(float v) { health = v; return this; }
        SectionBuilder reach(float v) { reach = v; return this; }
        SectionBuilder intake(float v) { intake = v; return this; }
        SectionBuilder rows(int v) { rows = v; return this; }
        SectionBuilder stability(float v) { stability = v; return this; }
        SectionBuilder turn(float v) { turn = v; return this; }
        SectionBuilder wear(float v) { wear = v; return this; }
        SectionBuilder mount(ModuleKind kind, int count) { mounts.put(kind, count); return this; }
        SectionBuilder chassis(net.minecraft.resources.ResourceKey<com.voidreclaimer.api.body.Chassis> key) { chassis = Optional.of(key); return this; }

        SectionStats build() {
            return new SectionStats(socketType, tier, mass, budget, health, reach, intake, rows, stability, turn, wear,
                    Map.copyOf(mounts), chassis);
        }
    }
}
