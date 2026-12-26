package com.voidreclaimer.registry;

import com.voidreclaimer.VoidReclaimer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;

/** Item and fluid tags other mods and datapacks can add to. Block tags live in {@link ModBlocks}. */
public final class ModTags {
    /** Installed in a sensor slot, these items work as a Dust Sensor (cloud readout, pulse, hum, scanner). */
    /** Blocks the Nanite Swarm builds with from the inventory when the offhand holds none: Scaffold by default. Only block items count. */
    public static final TagKey<Item> NANITE_FILL = ItemTags.create(VoidReclaimer.id("nanite_fill"));
    /** Tool modules that work on a body (the Repair Arm): a right-click on a parked frame goes to the tool, not a dock (modular body PR 3b). */
    public static final TagKey<Item> SHELL_TOOLS = ItemTags.create(VoidReclaimer.id("shell_tools"));
    /**
     * Machines that take their items from a hopper, a funnel or a hand, never from a throw: the first one in the inventory brings the
     * hint that nothing falls into a machine out here ({@code hint/HintConditions}, n1122b-feed-by-hopper-hint).
     */
    public static final TagKey<Item> FED_MACHINES = ItemTags.create(VoidReclaimer.id("fed_machines"));
    /**
     * Machines that hold what comes under them on a belt while they are empty: the first of them in the inventory brings the hint that
     * says so ({@code hint/HintConditions}, n1123j-held-hint).
     */
    public static final TagKey<Item> BELT_HOLDERS = ItemTags.create(VoidReclaimer.id("belt_holders"));
    /**
     * Loose items that never sleep in zero-G ({@code space/ItemSleep}): a stack in it takes every tick, as an item an addon gives its own
     * {@code onEntityItemUpdate} may need. Empty by default.
     */
    public static final TagKey<Item> STAYS_AWAKE = ItemTags.create(VoidReclaimer.id("stays_awake"));
    /** Items a Spout of Liquid Silicon casts a Quartz Wafer in, lying on a Depot (n1126a-spout-casts-on-empty). */
    public static final TagKey<Item> WAFER_MOULDS = ItemTags.create(VoidReclaimer.id("wafer_moulds"));
    /** Items that hold a body's design: Save, Apply and Queue missing on the Body tab act on the first one in the inventory. Body Blueprint by default. */
    public static final TagKey<Item> BODY_BLUEPRINTS = ItemTags.create(VoidReclaimer.id("body_blueprints"));
    /** Items that save a whole ship or station as a blueprint (a Create schematic) when used on any of its blocks: Create's Empty Schematic by default. */
    public static final TagKey<Item> SAVES_BLUEPRINTS = ItemTags.create(VoidReclaimer.id("saves_blueprints"));
    /** Blocks a deployed schematic is used on, past Create's schematic tools (the Blueprint Printer; {@code blueprint/SchematicClicks}). */
    /** Blocks a body hears a wreck's failing electrics through when it touches one (ambience-sounds): the wreck's own blocks. */
    public static final TagKey<net.minecraft.world.level.block.Block> WRECK_ELECTRICS = net.minecraft.tags.BlockTags.create(VoidReclaimer.id("wreck_electrics"));
    public static final TagKey<net.minecraft.world.level.block.Block> TAKES_SCHEMATICS = net.minecraft.tags.BlockTags.create(VoidReclaimer.id("takes_schematics"));
    /**
     * Blocks a right-click with an item feeds: the held stack goes into the block's item handler ({@code machine/HandFeeding}), since
     * nothing thrown falls into a machine in deep space. Create's Basin by default.
     */
    public static final TagKey<net.minecraft.world.level.block.Block> FED_BY_CLICK = net.minecraft.tags.BlockTags.create(VoidReclaimer.id("fed_by_click"));
    /**
     * Blocks a right-click with a fluid container pours into or fills from ({@code machine/HandFeeding}): a bucket empties into the
     * block's tank, and an empty one fills from it. Create's Spout by default, which takes no bucket of its own.
     */
    public static final TagKey<net.minecraft.world.level.block.Block> FILLED_BY_CLICK = net.minecraft.tags.BlockTags.create(VoidReclaimer.id("filled_by_click"));
    /**
     * Tanks and engines a pipe at a Docking Clamp, Docking Collar or Hangar Cradle fills aboard the vessel it holds ({@code station/DockFill}).
     * Only blocks that keep what they are given belong in it.
     */
    public static final TagKey<net.minecraft.world.level.block.Block> DOCK_FILLS = net.minecraft.tags.BlockTags.create(VoidReclaimer.id("dock_fills"));
    /**
     * Batteries and other blocks a cable at a Docking Clamp, Docking Collar or Hangar Cradle charges aboard the vessel it holds
     * ({@code station/DockCharge}). Only blocks that keep what they are given belong in it.
     */
    public static final TagKey<net.minecraft.world.level.block.Block> DOCK_CHARGES = net.minecraft.tags.BlockTags.create(VoidReclaimer.id("dock_charges"));
    /**
     * Items whose sneaking use on a block is the item's own, not the block's: in flight, where Shift is the down thruster, a use with one
     * while thrust-down is held skips the block's use as a sneaking use does ({@code flight/FlightSneakUse}), and Shift
     * pressed while aiming at a block with one does not thrust ({@code client/input/ShiftThrust}). The Helper Drone and the Plate Carver.
     */
    public static final TagKey<Item> SNEAK_USE_ITEMS = ItemTags.create(VoidReclaimer.id("sneak_use"));
    /** Items a click never puts into a block of {@link #FED_BY_CLICK}, because the block has a use for them in the hand: wrenches and the sponge. */
    public static final TagKey<Item> KEPT_IN_HAND = ItemTags.create(VoidReclaimer.id("kept_in_hand"));

    /**
     * Items a click never puts into one block of {@link #FED_BY_CLICK}: the item tag {@code void_reclaimer:kept_in_hand/<namespace>/<path>}
     * of that block's id, beside {@link #KEPT_IN_HAND}, which holds for every fed block. Create's belt keeps its shaft, casings, dyes and
     * Mechanical Belt item ({@code kept_in_hand/create/belt}), which a Basin takes as ingredients (n1123d-belt-hand-feed).
     */
    public static TagKey<Item> keptInHandAt(net.minecraft.world.level.block.Block block) {
        net.minecraft.resources.ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
        return ItemTags.create(VoidReclaimer.id("kept_in_hand/" + id.getNamespace() + "/" + id.getPath()));
    }
    /** Modules that give a body a seat of its own. */
    public static final TagKey<Item> UPLINK_MODULES = ItemTags.create(VoidReclaimer.id("uplink_modules"));
    /**
     * Blocks a body's Mag Boots hold to ({@code Holds.bootsPull}): hull, deck and frame blocks, relic hull, blocks of metal and Create's
     * casings. Rock and ice are not in it: an asteroid needs a field.
     */
    public static final TagKey<net.minecraft.world.level.block.Block> MAGNETIC = net.minecraft.tags.BlockTags.create(VoidReclaimer.id("magnetic"));
    /**
     * Blocks only a powered drill, laser or harvester breaks ({@code asteroid.Drilling}): all asteroid rock
     * ({@code #void_reclaimer:asteroid_blocks}) and the Dense Core (the owner's answer of 2026-11-10). Being in it makes a block nothing
     * else rock is: helper drones and fracture still go by the rock tag.
     */
    public static final TagKey<net.minecraft.world.level.block.Block> NEEDS_DRILL = net.minecraft.tags.BlockTags.create(VoidReclaimer.id("needs_drill"));
    /** Every hull plating block, of every grade and shape ({@code hull/HullGrade}). */
    public static final TagKey<net.minecraft.world.level.block.Block> HULL_PLATING = net.minecraft.tags.BlockTags.create(VoidReclaimer.id("hull_plating"));
    /** Items the Fabricator never makes: a recipe whose result is in it is neither listed nor run. Empty here; for packs and the progression. */
    public static final TagKey<Item> NOT_FABRICATED = ItemTags.create(VoidReclaimer.id("not_fabricated"));
    /** Items the Recycler never takes ({@code recycler/RecycleRules}): one in it stays in the slot, an issued part too. Holds what a loop of recipes would pay on. */
    public static final TagKey<Item> NEVER_RECYCLED = ItemTags.create(VoidReclaimer.id("never_recycled"));
    /**
     * Blocks a Fabricator counts as storage (the owner's answer of 2026-11-14: storage, not machines): chests, barrels, shulker boxes, Create's
     * vaults and toolboxes, and our own Station Core, Station Anchor and Relic Locker. The item handler of a touching block in it counts, and
     * so does every one aboard the ship or station the Fabricator is on. A pack adds its own storage blocks.
     */
    public static final TagKey<net.minecraft.world.level.block.Block> LINKED_STORAGE = net.minecraft.tags.BlockTags.create(VoidReclaimer.id("linked_storage"));
    /** Blocks a Fabricator never counts as storage, even when {@link #LINKED_STORAGE} names them: empty by default, for a pack to fill. */
    public static final TagKey<net.minecraft.world.level.block.Block> NOT_LINKED = net.minecraft.tags.BlockTags.create(VoidReclaimer.id("not_linked"));
    /**
     * Blocks that carry a Fabricator's storage link along (b1116-storage-cable): a run of them that touches a Fabricator lets it count the
     * storage touching any of them. Our Storage Link Cable, and any block a pack adds here (it joins a run, and draws no arm of its own).
     */
    public static final TagKey<net.minecraft.world.level.block.Block> STORAGE_LINK_CABLES = net.minecraft.tags.BlockTags.create(VoidReclaimer.id("storage_link_cables"));
    /**
     * Blocks that read the run of Storage Link Cables they touch (n1201a-x-link-readers): our Fabricator and Blueprint Printer, and any
     * machine a pack or addon adds. A cable draws an arm toward one, and a script's look at a run lists it among the run's readers.
     */
    public static final TagKey<net.minecraft.world.level.block.Block> READS_STORAGE_LINKS = net.minecraft.tags.BlockTags.create(VoidReclaimer.id("reads_storage_links"));
    public static final TagKey<Item> DUST_SENSOR_MODULES = ItemTags.create(VoidReclaimer.id("modules/dust_sensor"));

    /** Installed in a sensor slot, these items work as a Storm Scanner. */
    public static final TagKey<Item> STORM_SCANNER_MODULES = ItemTags.create(VoidReclaimer.id("modules/storm_scanner"));
    /** Sensors that show coverage on a map. */
    public static final TagKey<Item> SIGNAL_MAPPER_MODULES = ItemTags.create(VoidReclaimer.id("modules/signal_mapper"));
    /** Sensors that make the body wearing them a node of the signal network ({@link com.voidreclaimer.link.RangeModule}). */
    public static final TagKey<Item> RANGE_MODULES = ItemTags.create(VoidReclaimer.id("modules/range"));
    /** Sensors that mark a player's wrecks and shells. */
    public static final TagKey<Item> WRECK_FINDER_MODULES = ItemTags.create(VoidReclaimer.id("modules/wreck_finder"));
    /** What a Climate Shield pylon takes. */
    public static final TagKey<Item> SHIELD_CELLS = ItemTags.create(VoidReclaimer.id("shield_cells"));
    /** What a Heater burns to stay heated: Carbon Flakes. */
    public static final TagKey<Item> HEATER_FUEL = ItemTags.create(VoidReclaimer.id("heater_fuel"));
    /** What a Basin can turn into Bio-Nutrient Slurry with purified water: a village's farm goods. */
    public static final TagKey<Item> SLURRY_FEED = ItemTags.create(VoidReclaimer.id("spire/slurry_feed"));
    /** Sensors that mark the nearest block of each ore. */
    public static final TagKey<Item> ORE_PROSPECTOR_MODULES = ItemTags.create(VoidReclaimer.id("modules/ore_prospector"));
    /** What a Probe Launcher fires. */
    public static final TagKey<Item> PROBE_PAYLOADS = ItemTags.create(VoidReclaimer.id("probe_payloads"));
    public static final TagKey<Item> PROBE_CASINGS = ItemTags.create(VoidReclaimer.id("probe_casings"));
    /** A probe payload that is used up where it lands: the probe puts nothing out (the Survey Probe). */
    public static final TagKey<Item> USED_UP_ON_LANDING = ItemTags.create(VoidReclaimer.id("used_up_on_landing"));
    /** A probe payload that, landed, finds every black hole within {@code blackHoles.surveyProbeRange} ({@code blackhole/SurveyProbes}). */
    public static final TagKey<Item> BLACK_HOLE_SURVEYS = ItemTags.create(VoidReclaimer.id("black_hole_surveys"));
    public static final TagKey<Item> LAUNCHER_COILS = ItemTags.create(VoidReclaimer.id("launcher_coils"));
    /** What a Monolith's archive takes. */
    public static final TagKey<Item> ARCHIVE_ITEMS = ItemTags.create(VoidReclaimer.id("archive_items"));
    /** Pieces of a memory: several make one log. */
    public static final TagKey<Item> DATA_SHARDS = ItemTags.create(VoidReclaimer.id("data_shards"));
    public static final TagKey<Item> MINDS_EYE_MODULES = ItemTags.create(VoidReclaimer.id("modules/minds_eye"));
    public static final TagKey<Item> SEED_VAULT_MODULES = ItemTags.create(VoidReclaimer.id("modules/seed_vault"));
    /** The parts a wreck can hold as an artifact. */
    public static final TagKey<Item> ARTIFACT_BASES = ItemTags.create(VoidReclaimer.id("artifact_bases"));
    public static final TagKey<Item> RELIC_SCANNER_MODULES = ItemTags.create(VoidReclaimer.id("modules/relic_scanner"));
    /** Installed in a sensor slot, these items work as a Gravimeter: they read the nearest black hole. */
    public static final TagKey<Item> GRAVIMETER_MODULES = ItemTags.create(VoidReclaimer.id("modules/gravimeter"));
    /** What may be fitted in a core as its HUD Link ({@link com.voidreclaimer.api.body.HudLink#TAG}). */
    public static final TagKey<Item> HUD_LINKS = com.voidreclaimer.api.body.HudLink.TAG;
    /** The HUD Links that draw AR when fitted ({@link com.voidreclaimer.api.body.HudLink#AR_TAG}). */
    public static final TagKey<Item> AR_LINKS = com.voidreclaimer.api.body.HudLink.AR_TAG;
    /** Installed in a sensor slot, these items work as a Swarm Uplink: the Dyson swarm and the next flare on the HUD. */
    public static final TagKey<Item> SWARM_UPLINK_MODULES = ItemTags.create(VoidReclaimer.id("modules/swarm_uplink"));
    /** Modules shown on a composed body: a chassis with {@code "trim": false} refuses them. */
    public static final TagKey<Item> TRIM_MODULES = ItemTags.create(VoidReclaimer.id("modules/trim"));

    /** Fitted to a Relay or an Uplink Seat, these items keep ion storms off it. */
    public static final TagKey<Item> ION_SHIELD_UPGRADES = ItemTags.create(VoidReclaimer.id("ion_shield_upgrades"));

    /** What a Toxic Air Filter burns. */
    public static final TagKey<Item> AIR_FILTERS = ItemTags.create(VoidReclaimer.id("air_filters"));

    /** Payloads the Kinetic Mass Driver launches as one Dyson Swarm Satellite each. */
    public static final TagKey<Item> DYSON_SATELLITE_PAYLOADS = ItemTags.create(VoidReclaimer.id("dyson/satellite_payloads"));
    /** Payloads the Kinetic Mass Driver launches as one Dyson Shell Truss Module each. */
    public static final TagKey<Item> DYSON_TRUSS_PAYLOADS = ItemTags.create(VoidReclaimer.id("dyson/truss_payloads"));

    /** What a Spire tower burns, one or more per pulse. */
    public static final TagKey<Item> SPIRE_CATALYSTS = ItemTags.create(VoidReclaimer.id("spire/catalysts"));
    /** What a recipe that takes Coolant takes: ours, and TFMG's Cooling Fluid when it is there (the owner, 2026-12-07, IDEA-006: a
     * second route, never required). */
    public static final TagKey<Fluid> COOLANT = FluidTags.create(VoidReclaimer.id("coolant"));
    /** Fluids a Spire tower takes as its water. */
    public static final TagKey<Fluid> SPIRE_WATER = FluidTags.create(VoidReclaimer.id("spire/water"));
    /** Entities a Gravity Generator's field on a ship never holds in the ship's frame: they stay with vanilla and Sable. Empty by default. */
    public static final TagKey<net.minecraft.world.entity.EntityType<?>> NEVER_HELD =
            TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, VoidReclaimer.id("never_held"));
    /**
     * Living things that climb any wall they walk into while held in a frame, as a spider climbs the world's walls (known issue L38):
     * {@code Holds.climbing}. Spiders and cave spiders by default; a pack adds its own wall climbers.
     */
    public static final TagKey<net.minecraft.world.entity.EntityType<?>> HELD_WALL_CLIMBERS =
            TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, VoidReclaimer.id("held_wall_climbers"));
    /** Entities that aren't alive which a Gravity Generator's field pulls (items, XP, falling blocks); living things always feel it. */
    public static final TagKey<net.minecraft.world.entity.EntityType<?>> PULLED_BY_GRAVITY_FIELDS =
            TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, VoidReclaimer.id("pulled_by_gravity_fields"));
    /**
     * Entities a black hole pulls besides players' bodies and vessels (black holes Phase 2, {@code blackhole/BlackHoleGravity.pullLoose}): loose
     * items, XP, falling blocks and storm rocks, the owner's answer of 2026-11-08. A pack adds its own, a living thing too.
     */
    public static final TagKey<net.minecraft.world.entity.EntityType<?>> PULLED_BY_BLACK_HOLES =
            TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, VoidReclaimer.id("pulled_by_black_holes"));
    /**
     * Entities a vessel's jump does not move itself, though they float inside its hull's box: those fixed to world blocks (frames, paintings,
     * leash knots, Create's glue, contraptions and seats), the parts of a build, and a Helm's seat, which goes with its Helm. A pack adds its
     * own anchored entities.
     */
    public static final TagKey<net.minecraft.world.entity.EntityType<?>> JUMP_IGNORES =
            TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, VoidReclaimer.id("jump_ignores"));
    /**
     * Entities a black hole's edge leaves alone though they cross it (black holes Phase 2, {@code blackhole/BlackHoleLoose}): markers, the
     * display and interaction entities a build is made of, a Helm's seat (its ship decides), and a railgun's cargo crate, whose own saved rows
     * must end with it. A pack adds its own.
     */
    public static final TagKey<net.minecraft.world.entity.EntityType<?>> BLACK_HOLE_IGNORES =
            TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, VoidReclaimer.id("black_hole_ignores"));
    /**
     * The world's own blocks a black hole's inner band breaks (the owner's answer of 2026-11-14, {@code blackhole/BlackHoleRock}): asteroid
     * rock ({@code #void_reclaimer:asteroid_blocks}) by default, so what a player builds in the world stays. A pack adds its own.
     */
    public static final TagKey<net.minecraft.world.level.block.Block> TORN_BY_BLACK_HOLES =
            net.minecraft.tags.BlockTags.create(VoidReclaimer.id("torn_by_black_holes"));
    /**
     * Blocks that leave no ghost when broken aboard a vessel (block wear PR 6a, {@code blockwear/Ghosts}): asteroid rock
     * ({@code #void_reclaimer:asteroid_blocks}) by default, so a rock fragment or a towed rock rammed apart leaves nothing to refill. A
     * block that can be replaced (fire, plants, snow) leaves none either. A pack adds its own.
     */
    public static final TagKey<net.minecraft.world.level.block.Block> LEAVES_NO_GHOST =
            net.minecraft.tags.BlockTags.create(VoidReclaimer.id("leaves_no_ghost"));
    /**
     * Blocks whose ghost keeps what the block entity would write in a schematic (never items; {@code station/BayCopies.blockData}), so one
     * broken aboard a vessel is put back with it: a Carved Block's pieces by default, without which it is no block at all, and a painted plate's markings. A pack adds its own.
     */
    public static final TagKey<net.minecraft.world.level.block.Block> GHOST_KEEPS_DATA =
            net.minecraft.tags.BlockTags.create(VoidReclaimer.id("ghost_keeps_data"));
    /** Entities that aren't alive which feel G-force (helper drones); living things always do (flight/GForceMeter). */
    public static final TagKey<net.minecraft.world.entity.EntityType<?>> FEELS_G_FORCE =
            TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, VoidReclaimer.id("feels_g_force"));
    /**
     * Damage types a player's body takes no harm from (the owner's answer of 2026-11-12, i028): melee, drowning and suffocation by default. The Danger list is not in it:
     * a crash, a flare or a rock hurts as {@code fly_into_wall}. A pack edits it.
     */
    public static final TagKey<net.minecraft.world.damagesource.DamageType> HARMLESS_TO_BODIES =
            TagKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, VoidReclaimer.id("harmless_to_bodies"));
    /**
     * Damage types that leave nothing of a body they kill: no wreck, no outbox, no death marker, its items gone with it (a black hole's edge,
     * {@link ModDamageTypes#BLACK_HOLE}). A shell lost this way is gone from its owner's list. A pack edits it.
     */
    public static final TagKey<net.minecraft.world.damagesource.DamageType> LEAVES_NO_WRECK =
            TagKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, VoidReclaimer.id("leaves_no_wreck"));
    /**
     * Milestones whose log, decoded at a Data Monolith, finds the black hole of deep space nearest the Monolith's x and z for good
     * ({@code blackhole/BlackHoleLogs}, {@code BlackHoleFoundEvent.DECODED}): the third earlier mind's log, "Watch", by default. A pack
     * adds its own logs.
     */
    public static final TagKey<com.voidreclaimer.api.milestone.Milestone> FINDS_BLACK_HOLE =
            TagKey.create(com.voidreclaimer.api.VoidReclaimerRegistries.MILESTONE, VoidReclaimer.id("finds_black_hole"));
    /**
     * Relic designs that turn to face the nearest black hole when one lies within {@code relic/RelicFacing.RINGS} of the black holes'
     * regions (relic-stories-minds): a design's north end, its template's first row, points at it. The watch post by default; a pack adds
     * its own. A design with no hole that near keeps the heading its spot gives.
     */
    public static final TagKey<com.voidreclaimer.api.relic.RelicDesign> FACES_BLACK_HOLE =
            TagKey.create(com.voidreclaimer.api.VoidReclaimerRegistries.RELIC, VoidReclaimer.id("faces_black_hole"));
    /**
     * Relic designs a worn swarm satellite comes down as (swarm-derelicts, {@code dyson/SwarmDerelicts}), picked by weight among those of
     * deep space. No relic region ever holds one of them: they lie only where a derelict drifted down. The derelict satellite by default.
     */
    public static final TagKey<com.voidreclaimer.api.relic.RelicDesign> DERELICTS =
            TagKey.create(com.voidreclaimer.api.VoidReclaimerRegistries.RELIC, VoidReclaimer.id("derelicts"));
    /**
     * Space weather the Dyson swarm watches for: its warning runs {@code weather.flareWarningPerTier} seconds longer for each Dyson tier
     * reached ({@code weather/SpaceWeatherTicker}). The solar flare by default; a pack adds its own.
     */
    public static final TagKey<com.voidreclaimer.api.weather.SpaceWeather> SWARM_WATCHED =
            TagKey.create(com.voidreclaimer.api.VoidReclaimerRegistries.SPACE_WEATHER, VoidReclaimer.id("swarm_watched"));
    /** Fluids a Greenhouse takes as its water: plain and Purified Water (oxygen, PR 2, 2026-11-19). */
    public static final TagKey<Fluid> GREENHOUSE_WATER = FluidTags.create(VoidReclaimer.id("greenhouse/water"));
    /** Fluids a Spire tower takes as its slurry. */
    public static final TagKey<Fluid> SPIRE_SLURRY = FluidTags.create(VoidReclaimer.id("spire/slurry"));
    /** Fluids a Spire tower takes as its oxygen: {@code #c:oxygen} (the Oxygen Calls page, 2026-11-19: any oxygen counts). */
    public static final TagKey<Fluid> SPIRE_OXYGEN = FluidTags.create(VoidReclaimer.id("spire/oxygen"));
    /** The common tag for oxygen, which no required mod had. */
    public static final TagKey<Fluid> C_OXYGEN = FluidTags.create(ResourceLocation.fromNamespaceAndPath("c", "oxygen"));
    /** The common tag for hydrogen: ours and TFMG's. */
    public static final TagKey<Fluid> C_HYDROGEN = FluidTags.create(ResourceLocation.fromNamespaceAndPath("c", "hydrogen"));
    /** The common tag for carbon dioxide: TFMG's, which has none of its own; we have no such fluid. */
    public static final TagKey<Fluid> C_CARBON_DIOXIDE = FluidTags.create(ResourceLocation.fromNamespaceAndPath("c", "carbon_dioxide"));

    /**
     * Blocks a Cover Frame takes the look of though they keep something ({@code hull/CoverFrame}): it wears the look only, so a lamp stays
     * dark and a wired plate carries nothing. The Hull Lamp and the Wired Hull Plate; a pack adds its own.
     */
    public static final TagKey<net.minecraft.world.level.block.Block> COVER_FRAME_ALLOWED =
            net.minecraft.tags.BlockTags.create(VoidReclaimer.id("cover_frame/allowed"));
    /** Blocks a Cover Frame never takes, though they are whole and plain. None of ours; a pack adds its own. */
    public static final TagKey<net.minecraft.world.level.block.Block> COVER_FRAME_REFUSED =
            net.minecraft.tags.BlockTags.create(VoidReclaimer.id("cover_frame/refused"));
    /**
     * Blocks a Plate Carver never cuts where they stand ({@code hull/Carver}), though they are whole and plain: its cut gives the block itself,
     * so rock that needs a drill, ores, what needs a diamond pickaxe and what is never got by breaking it are here. As a block in hand to fill
     * with, any whole block goes.
     */
    public static final TagKey<net.minecraft.world.level.block.Block> PLATE_CARVER_REFUSED =
            net.minecraft.tags.BlockTags.create(VoidReclaimer.id("plate_carver/refused"));

    private ModTags() {}
}
