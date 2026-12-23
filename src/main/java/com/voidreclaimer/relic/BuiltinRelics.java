package com.voidreclaimer.relic;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.relic.RelicDesign;
import com.voidreclaimer.api.relic.RelicShape;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.registry.ModBlocks;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The shapes and designs the mod ships. Small wrecks lie everywhere, and the bigger, richer ones start further out. */
public final class BuiltinRelics {
    public static final DeferredRegister<RelicShape> SHAPES = DeferredRegister.create(VoidReclaimerRegistries.RELIC_SHAPE, VoidReclaimer.MOD_ID);
    public static final DeferredHolder<RelicShape, RelicShape> SHIP_HULL = SHAPES.register("ship_hull", ShipHull::new);
    public static final DeferredHolder<RelicShape, RelicShape> MIND_ARRAY = SHAPES.register("mind_array", MindArray::new);
    /** The graveyard (relic-graveyard): a flagship and a fleet of hulls round it, one relic. */
    public static final DeferredHolder<RelicShape, RelicShape> GRAVEYARD = SHAPES.register("graveyard", Graveyard::new);

    /** How far from spawn each size starts. */
    private static final double SMALL = 0.0;
    private static final double MEDIUM = 2_500.0;
    private static final double LARGE = 6_000.0;
    private static final double HUGE = 12_000.0;
    private static final float WRECKED = 0.35f;
    private static final float CRASHED = 0.5f;
    /** Lightly, for what is worth seeing whole: a template is a shape someone drew. */
    private static final float SCARRED = 0.15f;

    public static final ResourceKey<LootTable> SMALL_LOOT = loot("small");
    public static final ResourceKey<LootTable> MEDIUM_LOOT = loot("medium");
    public static final ResourceKey<LootTable> LARGE_LOOT = loot("large");
    public static final ResourceKey<LootTable> HUGE_LOOT = loot("huge");
    public static final ResourceKey<LootTable> SHIP_SHARDS = loot("prize/ship_shards");
    public static final ResourceKey<LootTable> MIND_SHARDS = loot("prize/mind_shards");
    /** The Dyson ruins' lockers (dyson-ruins): a dead satellite's solar parts, a truss piece's frame parts, a shell plate's shielding. */
    public static final ResourceKey<LootTable> DYSON_SATELLITE_PRIZE = loot("prize/dyson_satellite");
    public static final ResourceKey<LootTable> DYSON_TRUSS_PRIZE = loot("prize/dyson_truss");
    public static final ResourceKey<LootTable> DYSON_SHELL_PRIZE = loot("prize/dyson_shell");
    /** A derelict of the AI's own swarm (swarm-derelicts): part of the parts a worn satellite was built from. */
    public static final ResourceKey<LootTable> DERELICT_SATELLITE_LOOT = loot("derelict_satellite");
    /** Where the earlier minds' unfinished swarm lies, in blocks from spawn: a band nearer home. Their failed shell's plates drift from {@link #SHELL_FROM} out. */
    public static final double SWARM_FROM = 6_000;
    public static final double SWARM_TO = 14_000;
    public static final double SHELL_FROM = 25_000;
    public static final ResourceKey<LootTable> SHIP_MEDIUM_PRIZE = loot("prize/ship_medium");
    public static final ResourceKey<LootTable> MIND_MEDIUM_PRIZE = loot("prize/mind_medium");
    public static final ResourceKey<LootTable> SHIP_LARGE_PRIZE = loot("prize/ship_large");
    public static final ResourceKey<LootTable> MIND_LARGE_PRIZE = loot("prize/mind_large");
    public static final ResourceKey<LootTable> SHIP_HUGE_PRIZE = loot("prize/ship_huge");
    public static final ResourceKey<LootTable> MIND_HUGE_PRIZE = loot("prize/mind_huge");
    /** A crawlspace's cache: components, and now and then a schematic (row n1207c-crawlspaces). */
    public static final ResourceKey<LootTable> CACHE_LOOT = loot("cache");
    /** A locked room's cache (wreck-locked-room): what a crawlspace's holds, rolled from that same table. */
    public static final ResourceKey<LootTable> LOCKED_ROOM_LOOT = loot("locked_room");

    private BuiltinRelics() {}

    private static ResourceKey<LootTable> loot(String size) {
        return ResourceKey.create(Registries.LOOT_TABLE, VoidReclaimer.id("relic/" + size));
    }

    /** Built when asked, since it needs the blocks. */
    public static Map<ResourceKey<RelicDesign>, RelicDesign> all() {
        Map<ResourceKey<RelicDesign>, RelicDesign> designs = new LinkedHashMap<>();
        // Small, with no core: their logs are shards in their lockers.
        design(designs, "skiff", Relics.SHIP, 10, SMALL, SMALL_LOOT, SHIP_SHARDS, ship(false), SHIP_HULL, 10, 20);
        design(designs, "probe", Relics.MIND, 10, SMALL, SMALL_LOOT, MIND_SHARDS, mind(false), MIND_ARRAY, 10, 18);
        design(designs, "transport", Relics.SHIP, 6, MEDIUM, MEDIUM_LOOT, SHIP_MEDIUM_PRIZE, ship(true), SHIP_HULL, 24, 38);
        design(designs, "node", Relics.MIND, 6, MEDIUM, MEDIUM_LOOT, MIND_MEDIUM_PRIZE, mind(true), MIND_ARRAY, 20, 34);
        design(designs, "ark", Relics.SHIP, 4, LARGE, LARGE_LOOT, SHIP_LARGE_PRIZE, ship(true), SHIP_HULL, 48, 62);
        design(designs, "overseer", Relics.MIND, 4, LARGE, LARGE_LOOT, MIND_LARGE_PRIZE, mind(true), MIND_ARRAY, 44, 60);
        design(designs, "great_ark", Relics.SHIP, 2, HUGE, HUGE_LOOT, SHIP_HUGE_PRIZE, ship(true), SHIP_HULL, 100, 130);
        // The fleet of those who fled, lost together (relic-graveyard): it lies only where Graveyards says a graveyard falls (config
        // relics.graveyardShare and graveyardMinDistance), so its own weight and distance leave that to the config.
        design(designs, "graveyard", Relics.SHIP, 1, SMALL, LARGE_LOOT, SHIP_LARGE_PRIZE, ship(true), GRAVEYARD, 50, 80);
        design(designs, "great_mind", Relics.MIND, 2, HUGE, HUGE_LOOT, MIND_HUGE_PRIZE, mind(true), MIND_ARRAY, 96, 120);
        // The unclear ones: an AI's shell on a ship's frame, and a ship's plates on an AI's. Only their logs say which they are.
        design(designs, "hulk", Relics.MIND, 2, MEDIUM, MEDIUM_LOOT, MIND_MEDIUM_PRIZE, mind(true), SHIP_HULL, 24, 38);
        design(designs, "lattice", Relics.SHIP, 2, MEDIUM, MEDIUM_LOOT, SHIP_MEDIUM_PRIZE, ship(true), MIND_ARRAY, 20, 34);
        // Drawn by hand, as a Structure Block would save them: the sort of thing a shape built from parts can't be. tools/relic_templates/ has their text.
        template(designs, "escape_pod", Relics.SHIP, 5, SMALL, SMALL_LOOT, SHIP_SHARDS, 9);
        template(designs, "comms_buoy", Relics.MIND, 5, SMALL, SMALL_LOOT, MIND_SHARDS, 16);
        // The earlier minds' two stories (relic-stories-minds): a station still watching one dark place, and a platform stopped mid-job.
        // Each story's core holds its own log (relic-story-logs), so its kind is the story's.
        template(designs, "watch_post", Relics.WATCH_POST, 2, MEDIUM, MEDIUM_LOOT, MIND_MEDIUM_PRIZE, 12);
        template(designs, "unfinished_order", Relics.UNFINISHED_ORDER, 3, MEDIUM, MEDIUM_LOOT, MIND_MEDIUM_PRIZE, 17);
        template(designs, "cargo_section", Relics.SHIP, 3, MEDIUM, MEDIUM_LOOT, SHIP_MEDIUM_PRIZE, 21);
        // Three stories of the villagers who fled, told by their props (relic-stories-ships): the survey ship, the ore freighter, the lots ship.
        template(designs, "survey_ship", Relics.SURVEY_SHIP, 3, MEDIUM, MEDIUM_LOOT, SHIP_MEDIUM_PRIZE, 18);
        template(designs, "ore_freighter", Relics.ORE_FREIGHTER, 3, MEDIUM, MEDIUM_LOOT, SHIP_MEDIUM_PRIZE, 24);
        template(designs, "lots_ship", Relics.LOTS_SHIP, 2, LARGE, LARGE_LOOT, SHIP_LARGE_PRIZE, 28);
        // The ships that never got off.
        crashed(designs, "crashed_skiff", 3, SMALL_LOOT, SHIP_SHARDS, ship(false), 12, 20);
        crashed(designs, "crashed_transport", 2, MEDIUM_LOOT, SHIP_MEDIUM_PRIZE, ship(true), 24, 36);
        // The earlier minds' Dyson ruins (dyson-ruins): their unfinished swarm's dead satellites and truss pieces in a band nearer home, and
        // their failed shell's plates far out. Each holds one locker of the parts it was built from.
        templateIn(designs, "dead_satellite", 4, SWARM_FROM, SWARM_TO, SMALL_LOOT, DYSON_SATELLITE_PRIZE, 11);
        templateIn(designs, "truss_piece", 3, SWARM_FROM, SWARM_TO, SMALL_LOOT, DYSON_TRUSS_PRIZE, 15);
        templateIn(designs, "shell_plate", 3, SHELL_FROM, RelicDesign.ANY_DISTANCE, MEDIUM_LOOT, DYSON_SHELL_PRIZE, 15);
        // A worn satellite of the AI's own swarm come down (swarm-derelicts). In #void_reclaimer:derelicts, so no relic region holds one:
        // dyson/SwarmDerelicts sets it where it drifts down. Its one locker is the prize, which falls back to the design's loot.
        designs.put(ResourceKey.create(VoidReclaimerRegistries.RELIC, VoidReclaimer.id("derelict_satellite")), new RelicDesign(RelicDesign.DEEP_SPACE, Relics.MIND, 1,
                SMALL, RelicDesign.ANY_DISTANCE, SCARRED, DERELICT_SATELLITE_LOOT, Optional.empty(), Map.of(),
                RelicDesign.Shape.ofTemplate(VoidReclaimer.id("relic/derelict_satellite"), 13)));
        designs.replaceAll((key, design) -> design.withSignal(signalOf(key.location().getPath(), design.kind())));
        heavy(designs, "transport", ModBlocks.ENGINE_ASSEMBLY.get());
        heavy(designs, "ark", ModBlocks.ENGINE_ASSEMBLY.get(), ModBlocks.REACTOR_HOUSING.get());
        heavy(designs, "great_ark", ModBlocks.ENGINE_ASSEMBLY.get(), ModBlocks.ENGINE_ASSEMBLY.get(), ModBlocks.REACTOR_HOUSING.get(), ModBlocks.CARGO_CRANE.get());
        crawlspace(designs, "transport");
        crawlspace(designs, "ark");
        crawlspace(designs, "great_ark");
        lockedRoom(designs, "transport");
        lockedRoom(designs, "ark");
        lockedRoom(designs, "great_ark");
        // Drawn in their templates (template-locked-room): the room behind the aft bulkhead of the three story ships.
        lockedRoom(designs, "survey_ship");
        lockedRoom(designs, "ore_freighter");
        lockedRoom(designs, "lots_ship");
        return designs;
    }

    /**
     * The signal a built-in wreck sends (n1207d-signal-kinds; row n1208k-signal-by-wreck): industrial from the freighter's cargo section,
     * anomaly from the earlier minds, distress from the ships. The two unclear ones send what their frame would: the hulk (a mind on a
     * ship's frame) calls for help like a ship, and the lattice (a ship on a mind's frame) is an anomaly, so the signal never gives away
     * what only their logs say.
     */
    static ResourceLocation signalOf(String name, ResourceLocation kind) {
        return switch (name) {
            case "cargo_section", "ore_freighter" -> com.voidreclaimer.api.relic.RelicSignal.INDUSTRIAL;
            case "hulk" -> com.voidreclaimer.api.relic.RelicSignal.DISTRESS;
            case "lattice" -> com.voidreclaimer.api.relic.RelicSignal.ANOMALY;
            // The earlier minds' two stories hold logs of their own kind (relic-story-logs), but are minds' wrecks all the same.
            case "watch_post", "unfinished_order" -> com.voidreclaimer.api.relic.RelicSignal.ANOMALY;
            default -> kind.equals(Relics.MIND) ? com.voidreclaimer.api.relic.RelicSignal.ANOMALY : com.voidreclaimer.api.relic.RelicSignal.DISTRESS;
        };
    }

    private static void template(Map<ResourceKey<RelicDesign>, RelicDesign> designs, String name, ResourceLocation kind, int weight, double from,
                                 ResourceKey<LootTable> loot, ResourceKey<LootTable> prize, int length) {
        designs.put(ResourceKey.create(VoidReclaimerRegistries.RELIC, VoidReclaimer.id(name)), new RelicDesign(RelicDesign.DEEP_SPACE, kind, weight, from, RelicDesign.ANY_DISTANCE,
                SCARRED, loot, Optional.of(prize), Map.of(), RelicDesign.Shape.ofTemplate(VoidReclaimer.id("relic/" + name), length)));
    }

    /** An earlier mind's template design that lies only from {@code from} to {@code to} blocks from spawn. */
    private static void templateIn(Map<ResourceKey<RelicDesign>, RelicDesign> designs, String name, int weight, double from, double to,
                                   ResourceKey<LootTable> loot, ResourceKey<LootTable> prize, int length) {
        designs.put(ResourceKey.create(VoidReclaimerRegistries.RELIC, VoidReclaimer.id(name)), new RelicDesign(RelicDesign.DEEP_SPACE, Relics.MIND, weight, from, to,
                SCARRED, loot, Optional.of(prize), Map.of(), RelicDesign.Shape.ofTemplate(VoidReclaimer.id("relic/" + name), length)));
    }

    private static void crashed(Map<ResourceKey<RelicDesign>, RelicDesign> designs, String name, int weight, ResourceKey<LootTable> loot, ResourceKey<LootTable> prize,
                                Map<String, BlockState> palette, int shortest, int longest) {
        designs.put(ResourceKey.create(VoidReclaimerRegistries.RELIC, VoidReclaimer.id(name)), new RelicDesign(RuinedEarth.DIMENSION, Relics.SHIP, weight, SMALL, RelicDesign.ANY_DISTANCE, CRASHED, loot,
                Optional.of(prize), palette, new RelicDesign.Shape(SHIP_HULL.getId(), shortest, longest)));
    }

    /**
     * The heavy parts a ship design stands inside its hull (IDEA-008, row n1207c-heavy-what): a transport its engine, an ark its engine and
     * reactor, a great ark two engines, a reactor and a cargo crane. A skiff is too small for one, and the earlier minds' wrecks hold none.
     */
    private static void heavy(Map<ResourceKey<RelicDesign>, RelicDesign> designs, String name, net.minecraft.world.level.block.Block... parts) {
        ResourceKey<RelicDesign> key = ResourceKey.create(VoidReclaimerRegistries.RELIC, VoidReclaimer.id(name));
        designs.put(key, designs.get(key).withHeavyParts(java.util.Arrays.stream(parts).map(net.minecraft.world.level.block.Block::defaultBlockState).toList()));
    }

    /** A crawlspace only a Drone fits, to a cache: the ship designs from the transport up (row n1207c-crawlspaces). */
    private static void crawlspace(Map<ResourceKey<RelicDesign>, RelicDesign> designs, String name) {
        ResourceKey<RelicDesign> key = ResourceKey.create(VoidReclaimerRegistries.RELIC, VoidReclaimer.id(name));
        designs.put(key, designs.get(key).withCrawlspace(Optional.of(CACHE_LOOT)));
    }

    /** A locked room with a cache, which waking the wreck opens: the designs with a crawlspace (row n1222z-q-locked-room-designs), and the story ships. */
    private static void lockedRoom(Map<ResourceKey<RelicDesign>, RelicDesign> designs, String name) {
        ResourceKey<RelicDesign> key = ResourceKey.create(VoidReclaimerRegistries.RELIC, VoidReclaimer.id(name));
        designs.put(key, designs.get(key).withLockedRoom(Optional.of(LOCKED_ROOM_LOOT)));
    }

    private static void design(Map<ResourceKey<RelicDesign>, RelicDesign> designs, String name, ResourceLocation kind, int weight, double from,
                               ResourceKey<LootTable> loot, ResourceKey<LootTable> prize, Map<String, BlockState> palette, Supplier<RelicShape> shape, int shortest, int longest) {
        ResourceLocation built = ((DeferredHolder<?, ?>) shape).getId();
        designs.put(ResourceKey.create(VoidReclaimerRegistries.RELIC, VoidReclaimer.id(name)),
                new RelicDesign(RelicDesign.DEEP_SPACE, kind, weight, from, RelicDesign.ANY_DISTANCE, WRECKED, loot, Optional.of(prize), palette, new RelicDesign.Shape(built, shortest, longest)));
    }

    private static Map<String, BlockState> ship(boolean core) {
        Map<String, BlockState> palette = new LinkedHashMap<>();
        palette.put(RelicShape.HULL, ModBlocks.RELIC_HULL.get().defaultBlockState());
        palette.put(RelicShape.TRIM, ModBlocks.RELIC_CASING.get().defaultBlockState());
        palette.put(RelicShape.SEAT, ModBlocks.RELIC_SEAT.get().defaultBlockState());
        palette.put(RelicShape.ARRAY, ModBlocks.RELIC_ARRAY.get().defaultBlockState());
        return contents(palette, core);
    }

    private static Map<String, BlockState> mind(boolean core) {
        Map<String, BlockState> palette = new LinkedHashMap<>();
        palette.put(RelicShape.HULL, ModBlocks.RELIC_CASING.get().defaultBlockState());
        palette.put(RelicShape.TRIM, ModBlocks.RELIC_ARRAY.get().defaultBlockState());
        palette.put(RelicShape.SEAT, ModBlocks.RELIC_CASING.get().defaultBlockState());
        palette.put(RelicShape.ARRAY, ModBlocks.RELIC_ARRAY.get().defaultBlockState());
        return contents(palette, core);
    }

    private static Map<String, BlockState> contents(Map<String, BlockState> palette, boolean core) {
        palette.put(RelicShape.LOCKER, ModBlocks.RELIC_LOCKER.get().defaultBlockState());
        if (core) {
            palette.put(RelicShape.CORE, ModBlocks.RELIC_CORE.get().defaultBlockState());
        }
        return palette;
    }
}
