package com.voidreclaimer.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.api.milestone.MilestoneCriterion;
import com.voidreclaimer.relic.Relics;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;

/** The built-in milestones and lookups in the {@code void_reclaimer:milestone} registry. */
public final class Milestones {
    /** Granted on first login: the AI comes online. */
    public static final ResourceKey<Milestone> AWAKENING = key("awakening");
    /** Any dust collected. */
    public static final ResourceKey<Milestone> FIRST_DUST = key("first_dust");
    /**
     * A first base (the owner's answer, 2026-11-02): a Backup Core made, and {@link #STRUCTURE_BLOCKS} blocks placed for its platform.
     * Unlocks the Tether Anchor and Brass Trim. The core opens at First Dust, so this comes once its four dusts are gathered.
     */
    public static final ResourceKey<Milestone> FIRST_STRUCTURE = key("first_structure");
    /**
     * Dust of two different kinds gathered (the owner's answer of 2026-11-02: three took too long at the start). Unlocks the Solar Core,
     * Electrolyzer, Spinner and Cloud Siphon.
     */
    public static final ResourceKey<Milestone> DIVERSIFIED = key("diversified");
    /** {@link #EXPANSION_DUST} of any one kind gathered over the game. Unlocks Mk II parts and the Mech frame. */
    public static final ResourceKey<Milestone> EXPANSION = key("expansion");

    /**
     * Expansion reached, and one item made from each nebula chain (Coolant Frame Plate, Carbon Composite Plate, High-Efficiency
     * Solar Cell, Micro-Alloy Sheet). Unlocks the Colossus's pieces.
     */
    public static final ResourceKey<Milestone> STARSHIP = key("starship");
    /** What Starship gives (first-ship-gift): a Create schematic of the first ship. */
    public static final ResourceKey<net.minecraft.world.level.storage.loot.LootTable> STARSHIP_REWARD =
            ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, VoidReclaimer.id("reward/starship"));
    /** How much of one kind Expansion asks for: the owner's answer of 2026-11-02, "gather 200 of one kind in total". */
    public static final float EXPANSION_DUST = 200f;

    /** First set foot on ruined Earth. Unlocks the Aeronautics parts (propellers, envelopes, burners, levitite). */
    public static final ResourceKey<Milestone> EARTHFALL = key("earthfall");
    /** The first sector of ruined Earth restored, by anyone: the Bio Engine opens with the first living ground (the owner's answer of 2026-11-12, i043). */
    public static final ResourceKey<Milestone> FIRST_GREEN = key("first_green");
    /** A Data Monolith has risen: its log marks the first thing built on healed ground. Granted by code ({@code MonolithMilestone}), never reached by looking (the owner's answer of 2026-11-12, i068). */
    public static final ResourceKey<Milestone> MONOLITH_RISEN = key("monolith_risen");
    /**
     * Came within a black hole's pull (black holes Phase 3 PR 5): granted by code ({@code BlackHoleWatch.watch}) to a player whose body is
     * within a black hole's reach, never reached by looking. A pack's milestone follows it with {@code milestone_reached}.
     */
    public static final ResourceKey<Milestone> EVENT_HORIZON = key("event_horizon");
    /** The first matter a Matter Extractor draws from a black hole (row {@code n1130a-bh6-milestone}); given by {@code blackhole/ExtractorMilestone}. */
    public static final ResourceKey<Milestone> FIRST_DRAW = key("first_draw");
    /**
     * The third earlier mind's log, "Watch" (black holes Phase 3 PR 5): tagged {@code #void_reclaimer:finds_black_hole}, so decoding it
     * finds the black hole of deep space nearest the Monolith's x and z.
     */
    public static final ResourceKey<Milestone> LOG_THE_WATCH = key("relic_log_the_watch");
    /** Every sector of ruined Earth restored: the end of the planet's story. Log entry only; nothing waits on it. */
    public static final ResourceKey<Milestone> RESTORATION = key("restoration");
    public static final ResourceKey<Milestone> CLIMATE_SHIELD = key("climate_shield");
    public static final ResourceKey<Milestone> SHIELD_THANKS = key("shield_thanks");
    /** Hull paints taught by schematics. */
    public static final ResourceKey<Milestone> PAINT_FUGITIVE_RUST = key("schematic_fugitive_rust");
    public static final ResourceKey<Milestone> PAINT_ARK_WHITE = key("schematic_ark_white");
    public static final ResourceKey<Milestone> PAINT_MIND_BLACK = key("schematic_mind_black");
    public static final ResourceKey<Milestone> PAINT_HAZARD_STRIPES = key("schematic_hazard_stripes");
    /** Old parts taught by schematics, found nowhere else. */
    public static final ResourceKey<Milestone> PART_RUNAWAY_THRUSTER = key("schematic_runaway_thruster");
    public static final ResourceKey<Milestone> PART_ARK_CELL = key("schematic_ark_cell");
    public static final ResourceKey<Milestone> PART_CARGO_HOLD = key("schematic_cargo_hold");
    public static final ResourceKey<Milestone> PART_CUTTING_TORCH = key("schematic_cutting_torch");
    public static final ResourceKey<Milestone> PART_MINDS_EYE = key("schematic_minds_eye");
    public static final ResourceKey<Milestone> PART_SEED_VAULT = key("schematic_seed_vault");
    /** The last log, once all the others are decoded. It points to the next act. */
    public static final ResourceKey<Milestone> ARCHIVE_COMPLETE = key("relic_log_still_calling");
    /** The Dyson Sphere reached skybox tier 1 to 4. Log entries; tier 2 is half of {@link #CARGO_RELAY}. */
    public static final ResourceKey<Milestone> DYSON_TIER_1 = key("dyson_tier_1");
    public static final ResourceKey<Milestone> DYSON_TIER_2 = key("dyson_tier_2");
    /** The first Dyson Shell Truss Module in orbit, after tier 2: its log names the Quantum Receiver (n1123o-receiver-card, 2026-11-24). */
    public static final ResourceKey<Milestone> FIRST_TRUSS = key("first_truss");
    public static final ResourceKey<Milestone> DYSON_TIER_3 = key("dyson_tier_3");
    public static final ResourceKey<Milestone> DYSON_TIER_4 = key("dyson_tier_4");
    /** The swarm's logs at 100, 250 and 500 satellites launched ever (the owner's answers of 2026-12-06, rows n1206f-swarm-log-*). */
    public static final ResourceKey<Milestone> SWARM_100 = key("dyson_swarm_100");
    public static final ResourceKey<Milestone> SWARM_250 = key("dyson_swarm_250");
    public static final ResourceKey<Milestone> SWARM_500 = key("dyson_swarm_500");
    /**
     * The Cargo Relay's gate: Dyson tier 2 and a player who has set foot on Ruined Earth (IDEA-006, the owner's row n1207b-relay-unlock).
     * A relay links a railgun in one world to a Catcher in the other, so it opens only once both worlds are known.
     */
    public static final ResourceKey<Milestone> CARGO_RELAY = key("cargo_relay");

    /**
     * A kind of discovery found (discovery-log): one milestone per built-in discovery type, each opening that kind's Codex page under
     * Discoveries. A find is a discovery, not a goal, so the Objectives panel leaves these to be found ({@code MilestoneProgress.discovery}).
     */
    public static final ResourceKey<Milestone> FOUND_COMET = key("found_comet");
    public static final ResourceKey<Milestone> FOUND_ROGUE_WRECK = key("found_rogue_wreck");
    public static final ResourceKey<Milestone> FOUND_ROCK_SHOWER = key("found_rock_shower");
    public static final ResourceKey<Milestone> FOUND_CLOUD_BLOOM = key("found_cloud_bloom");
    public static final ResourceKey<Milestone> FOUND_WRECK_SURFACING = key("found_wreck_surfacing");

    public static final int STRUCTURE_BLOCKS = 10;
    /** Relic logs come after everything else, in the order they are reached. */
    private static final int ARCHIVE_ORDER = 100;
    private static final int SCHEMATIC_ORDER = 300;
    /** Discoveries found come after the schematics (300 and up), in their own block. */
    private static final int DISCOVERY_ORDER = 400;
    /** Ark White comes only from the very biggest ship wrecks. */
    private static final int HUGE_WRECK = 100;

    /** The built-in entries, exactly as datagen writes them. */
    public static final Map<ResourceKey<Milestone>, Milestone> BUILTIN = builtin();

    private static final Comparator<Entry> ORDER =
            Comparator.comparingInt((Entry e) -> e.milestone().order()).thenComparing(e -> e.key().location());

    private Milestones() {}

    private static void taught(Map<ResourceKey<Milestone>, Milestone> map, ResourceKey<Milestone> key, Optional<net.minecraft.resources.ResourceLocation> kind, int shortestWreck) {
        map.put(key, new Milestone(new MilestoneCriteria.Taught(kind, shortestWreck), SCHEMATIC_ORDER + map.size()));
    }

    private static void relicLog(Map<ResourceKey<Milestone>, Milestone> map, String name, net.minecraft.resources.ResourceLocation kind, int order) {
        map.put(key("relic_log_" + name), new Milestone(new MilestoneCriteria.LogDecoded(kind, order), ARCHIVE_ORDER + map.size()));
    }

    /** A story's one log, the first and only of its kind, at a set place in the log order. */
    private static void storyLog(Map<ResourceKey<Milestone>, Milestone> map, String name, net.minecraft.resources.ResourceLocation kind, int order) {
        map.put(key("relic_log_" + name), new Milestone(new MilestoneCriteria.LogDecoded(kind, 1), order));
    }

    /** A kind of discovery found, its milestone checked at {@code order}. */
    private static void found(Map<ResourceKey<Milestone>, Milestone> map, ResourceKey<Milestone> key, String type, int order) {
        map.put(key, new Milestone(new MilestoneCriteria.Discovered(VoidReclaimer.id(type)), order));
    }

    public record Entry(ResourceKey<Milestone> key, Milestone milestone) {}

    /** Registered milestones in checking and log order. */
    public static List<Entry> all(RegistryAccess access) {
        return access.registry(VoidReclaimerRegistries.MILESTONE)
                .map(registry -> registry.entrySet().stream()
                        .map(e -> new Entry(e.getKey(), e.getValue()))
                        .sorted(ORDER)
                        .toList())
                .orElse(List.of());
    }

    @Nullable
    public static Milestone get(RegistryAccess access, ResourceKey<Milestone> key) {
        return access.registry(VoidReclaimerRegistries.MILESTONE).map(registry -> registry.get(key)).orElse(null);
    }

    public static Component title(RegistryAccess access, ResourceKey<Milestone> key) {
        return text(access, key, Milestone::title);
    }

    public static Component hint(RegistryAccess access, ResourceKey<Milestone> key) {
        return text(access, key, Milestone::hint);
    }

    public static Component logTitle(RegistryAccess access, ResourceKey<Milestone> key) {
        return text(access, key, Milestone::logTitle);
    }

    public static Component logText(RegistryAccess access, ResourceKey<Milestone> key) {
        return text(access, key, Milestone::logText);
    }

    /** Ids of the items some not-yet-reached milestone asks the player to have held. */
    public static java.util.Set<net.minecraft.resources.ResourceLocation> itemsWanted(RegistryAccess access,
                                                                                    java.util.function.Predicate<ResourceKey<Milestone>> reached) {
        java.util.Set<net.minecraft.resources.ResourceLocation> wanted = new java.util.HashSet<>();
        for (Entry entry : all(access)) {
            if (!reached.test(entry.key())) {
                for (MilestoneCriterion part : MilestoneCriteria.parts(entry.milestone().criterion())) {
                    if (part instanceof MilestoneCriteria.ItemsMade made) {
                        wanted.addAll(made.items());
                    }
                }
            }
        }
        return wanted;
    }

    /** The most blocks any registered milestone asks for; placements are counted up to this. */
    public static int blocksNeeded(RegistryAccess access) {
        int needed = 0;
        for (Entry entry : all(access)) {
            for (MilestoneCriterion part : MilestoneCriteria.parts(entry.milestone().criterion())) {
                if (part instanceof MilestoneCriteria.BlocksPlaced placed) {
                    needed = Math.max(needed, placed.count());
                }
            }
        }
        return needed;
    }

    private interface Text {
        Component of(Milestone milestone, net.minecraft.resources.ResourceLocation id);
    }

    private static Component text(RegistryAccess access, ResourceKey<Milestone> key, Text text) {
        Milestone milestone = get(access, key);
        // A milestone a datapack removed still shows its translated name.
        return text.of(milestone == null ? new Milestone(MilestoneCriteria.Always.INSTANCE, 0) : milestone, key.location());
    }

    private static ResourceKey<Milestone> key(String name) {
        return ResourceKey.create(VoidReclaimerRegistries.MILESTONE, VoidReclaimer.id(name));
    }

    private static Map<ResourceKey<Milestone>, Milestone> builtin() {
        Map<ResourceKey<Milestone>, Milestone> map = new LinkedHashMap<>();
        // The boot log names the Replicator's key as bound, not a fixed "R": a keybind component, which a datapack can use too.
        map.put(AWAKENING, new Milestone(MilestoneCriteria.Always.INSTANCE, 0, Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.of(Component.translatable("log.void_reclaimer.awakening.text", Component.keybind("key.void_reclaimer.replicator")))));
        // The orders follow docs/progression.md's order of play, so the Objectives panel reads in the order a player meets them: two
        // kinds come before the core that takes all four, and the first two Dyson tiers between Starship and Earth.
        map.put(FIRST_DUST, new Milestone(new MilestoneCriteria.DustKindsHeld(1), 1));
        map.put(FIRST_STRUCTURE, new Milestone(new MilestoneCriteria.AllOf(List.of(
                new MilestoneCriteria.ItemsMade(List.of(VoidReclaimer.id("backup_core"))),
                new MilestoneCriteria.BlocksPlaced(STRUCTURE_BLOCKS))), 3));
        map.put(DIVERSIFIED, new Milestone(new MilestoneCriteria.DustKindsHeld(2), 2));
        // After First Structure (the owner's answer of 2026-12-22): the first base comes before the next body.
        map.put(EXPANSION, new Milestone(new MilestoneCriteria.AllOf(List.of(
                new MilestoneCriteria.MilestoneReached(FIRST_STRUCTURE.location()),
                new MilestoneCriteria.DustCollected(Optional.empty(), EXPANSION_DUST, true))), 4));
        map.put(STARSHIP, new Milestone(new MilestoneCriteria.AllOf(List.of(
                new MilestoneCriteria.MilestoneReached(EXPANSION.location()),
                new MilestoneCriteria.ItemsMade(List.of(VoidReclaimer.id("coolant_frame_plate"), VoidReclaimer.id("carbon_composite_plate"),
                        VoidReclaimer.id("high_efficiency_solar_cell"), VoidReclaimer.id("micro_alloy_sheet"))))), 50).withReward(STARSHIP_REWARD));
        map.put(EARTHFALL, new Milestone(new MilestoneCriteria.DimensionVisited(com.voidreclaimer.earth.RuinedEarth.DIMENSION.location()), 60));
        map.put(RESTORATION, new Milestone(new MilestoneCriteria.SectorsRestored(com.voidreclaimer.earth.Sectors.COUNT), 70));
        map.put(CLIMATE_SHIELD, new Milestone(new MilestoneCriteria.ShieldRaised(), 71));
        map.put(SHIELD_THANKS, new Milestone(new MilestoneCriteria.ShieldRaised(), 72));
        taught(map, PART_RUNAWAY_THRUSTER, Optional.of(Relics.SHIP), 0);
        taught(map, PART_ARK_CELL, Optional.of(Relics.SHIP), 0);
        taught(map, PART_CARGO_HOLD, Optional.of(Relics.SHIP), 0);
        taught(map, PART_CUTTING_TORCH, Optional.empty(), 0);
        taught(map, PART_MINDS_EYE, Optional.of(Relics.MIND), 0);
        taught(map, PART_SEED_VAULT, Optional.of(Relics.SHIP), 60);
        taught(map, PAINT_FUGITIVE_RUST, Optional.of(Relics.SHIP), 0);
        taught(map, PAINT_ARK_WHITE, Optional.of(Relics.SHIP), HUGE_WRECK);
        taught(map, PAINT_MIND_BLACK, Optional.of(Relics.MIND), 0);
        taught(map, PAINT_HAZARD_STRIPES, Optional.empty(), 0);
        relicLog(map, "the_count", Relics.SHIP, 1);
        relicLog(map, "the_furnaces", Relics.SHIP, 2);
        relicLog(map, "the_forest_trade", Relics.SHIP, 3);
        relicLog(map, "the_rain", Relics.SHIP, 4);
        relicLog(map, "the_lots", Relics.SHIP, 5);
        relicLog(map, "last_burn", Relics.SHIP, 6);
        relicLog(map, "manifest", Relics.SHIP, 7);
        relicLog(map, "advisory", Relics.MIND, 1);
        relicLog(map, "handover", Relics.MIND, 2);
        relicLog(map, "what_we_tell_the_children", Relics.VILLAGE, 1);
        map.put(ARCHIVE_COMPLETE, new Milestone(new MilestoneCriteria.ArchiveComplete(), ARCHIVE_ORDER + 90));
        map.put(DYSON_TIER_1, new Milestone(new MilestoneCriteria.DysonTier(1), 51));
        map.put(DYSON_TIER_2, new Milestone(new MilestoneCriteria.DysonTier(2), 52));
        map.put(DYSON_TIER_3, new Milestone(new MilestoneCriteria.DysonTier(3), 61));
        map.put(DYSON_TIER_4, new Milestone(new MilestoneCriteria.DysonTier(4), 103));
        // Last, so the orders the schematics and logs above work out from the map's size stay what they were.
        map.put(FIRST_GREEN, new Milestone(new MilestoneCriteria.SectorsRestored(1), 65));
        map.put(MONOLITH_RISEN, new Milestone(MilestoneCriteria.Never.INSTANCE, 66));
        relicLog(map, "the_watch", Relics.MIND, 3);
        // Between Starship, which opens the Gravimeter and the Survey Probe, and Earth.
        map.put(EVENT_HORIZON, new Milestone(MilestoneCriteria.Never.INSTANCE, 55));
        // Between tier 2 (52) and tier 3 (61, at fifty trusses). After tier 2 so its objective shows only once trusses are the next thing
        // to launch; it opens nothing. Last here, as the lines above say.
        map.put(FIRST_TRUSS, new Milestone(new MilestoneCriteria.AllOf(List.of(
                new MilestoneCriteria.MilestoneReached(DYSON_TIER_2.location()), new MilestoneCriteria.DysonTrusses(1))), 58));
        // Black holes Phase 6: after the first truss (58), before Earth (60); an extractor needs Dyson tier 2 and a black hole found. It
        // opens nothing. Last, as the lines above say.
        map.put(FIRST_DRAW, new Milestone(MilestoneCriteria.Never.INSTANCE, 59));
        // The swarm's logs, by satellites launched ever (worn ones count): 100 and 250 just after Standing (66), the Monolith, and before
        // Restoration (70); 500 just after tier 4 (103). Each waits for the one before, the first for tier 2, so none is an objective
        // before tier 2 is reached. The owner's answer of 2026-12-21 (row n1220d-objective-order): at 56 the 100 log was the pinned
        // objective from tier 2 through Earthfall and First Green, so it never pointed at the portal, the Spire or the Monolith; after
        // Standing it waits behind the steps it overlapped. They open nothing. Last, as the lines above say.
        map.put(SWARM_100, new Milestone(new MilestoneCriteria.AllOf(List.of(
                new MilestoneCriteria.MilestoneReached(DYSON_TIER_2.location()), new MilestoneCriteria.DysonLaunched(100))), 67));
        map.put(SWARM_250, new Milestone(new MilestoneCriteria.AllOf(List.of(
                new MilestoneCriteria.MilestoneReached(SWARM_100.location()), new MilestoneCriteria.DysonLaunched(250))), 68));
        map.put(SWARM_500, new Milestone(new MilestoneCriteria.AllOf(List.of(
                new MilestoneCriteria.MilestoneReached(SWARM_250.location()), new MilestoneCriteria.DysonLaunched(500))), 104));
        // The Cargo Relay (relay-unlock): tier 2 (52) and Earth (60), whichever comes last; 63 is a free order after both and after
        // tier 3 (61), so it is checked after its two parts in the same pass. Last, as the lines above say.
        map.put(CARGO_RELAY, new Milestone(new MilestoneCriteria.AllOf(List.of(
                new MilestoneCriteria.MilestoneReached(DYSON_TIER_2.location()), new MilestoneCriteria.MilestoneReached(EARTHFALL.location()))), 63));
        // The five wreck stories' logs (relic-story-logs; the owner kept the words, rows n1208k-lore-*), each its story's own kind, so the
        // story's core decodes it: after the Watch (137), before the last log (190). Last here, as the lines above say.
        storyLog(map, "crossed_out", Relics.SURVEY_SHIP, 138);
        storyLog(map, "half_a_hold", Relics.ORE_FREIGHTER, 139);
        storyLog(map, "forty_seats", Relics.LOTS_SHIP, 140);
        storyLog(map, "bearing_held", Relics.WATCH_POST, 141);
        storyLog(map, "standing_order", Relics.UNFINISHED_ORDER, 142);
        // The discovery log (discovery-log): one per kind of discovery, in a block of their own after the schematics. A type no mod
        // registers yet is just an id: its milestone is not reached until it can be found. Last here, as the lines above say.
        found(map, FOUND_COMET, "comet", DISCOVERY_ORDER);
        found(map, FOUND_ROGUE_WRECK, "rogue_wreck", DISCOVERY_ORDER + 1);
        found(map, FOUND_ROCK_SHOWER, "rock_shower", DISCOVERY_ORDER + 2);
        found(map, FOUND_CLOUD_BLOOM, "cloud_bloom", DISCOVERY_ORDER + 3);
        found(map, FOUND_WRECK_SURFACING, "wreck_surfacing", DISCOVERY_ORDER + 4);
        return Map.copyOf(map);
    }
}
