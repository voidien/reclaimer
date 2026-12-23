package com.voidreclaimer.relic;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.relic.RelicDesign;
import com.voidreclaimer.api.relic.RelicShape;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.earth.RuinedEarthChunkGenerator;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModRegistries;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

/** The wrecks in the world: which design lies at a {@link RelicField.Spot}, what that comes to in blocks, and writing it into a chunk. */
public final class Relics {
    /** The built-in kinds of wreck, and of logs. */
    public static final ResourceLocation SHIP = VoidReclaimer.id("ship");
    public static final ResourceLocation MIND = VoidReclaimer.id("mind");
    /** Logs from the villagers themselves, in the shards a trusted village leaves. */
    public static final ResourceLocation VILLAGE = VoidReclaimer.id("village");
    /**
     * The five story wrecks' own kinds of log (relic-story-logs): each story's core decodes its own log, whichever of the ship's or the mind's
     * logs are decoded yet, so a story is a kind with one log. Their tooltips say what their ship or mind kind says, so a core names no story.
     */
    public static final ResourceLocation SURVEY_SHIP = VoidReclaimer.id("survey_ship");
    public static final ResourceLocation ORE_FREIGHTER = VoidReclaimer.id("ore_freighter");
    public static final ResourceLocation LOTS_SHIP = VoidReclaimer.id("lots_ship");
    public static final ResourceLocation WATCH_POST = VoidReclaimer.id("watch_post");
    public static final ResourceLocation UNFINISHED_ORDER = VoidReclaimer.id("unfinished_order");

    /** Beyond this a chunk can't hold any of its region's wreck, so nothing is worked out for it. */
    private static final int REACH = 190;
    private static final int REMEMBERED = 8;
    private static final Map<Long, List<Placed>> BUILT = Collections.synchronizedMap(new LinkedHashMap<>(REMEMBERED * 2, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, List<Placed>> eldest) {
            return size() > REMEMBERED;
        }
    });

    /** A design with its name. */
    public record Entry(ResourceLocation id, RelicDesign design) {}

    /**
     * One block of a wreck, in the world.
     *
     * @param tag what a template saved of its block entity, or null
     * @param loot the loot it holds in place of its design's, as a crawlspace's cache does, or null
     */
    public record Placed(BlockPos at, BlockState state, @Nullable CompoundTag tag,
                         @Nullable net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> loot) {
        public Placed(BlockPos at, BlockState state, @Nullable CompoundTag tag) {
            this(at, state, tag, null);
        }
    }

    private Relics() {}

    /** The designs of this world, in an order that doesn't depend on how they loaded. */
    public static List<Entry> designs(RegistryAccess access) {
        return access.registryOrThrow(VoidReclaimerRegistries.RELIC).entrySet().stream()
                .map(entry -> new Entry(entry.getKey().location(), entry.getValue()))
                .sorted(Comparator.comparing(Entry::id)).toList();
    }

    /** The designs that lie in {@code level}'s relic regions: those of its dimension, but for the derelicts ({@link #derelicts}). */
    public static List<Entry> designs(ServerLevel level) {
        return designs(level.registryAccess()).stream().filter(entry -> entry.design().dimension().equals(level.dimension())
                && !isDerelict(level.registryAccess(), entry)).toList();
    }

    /** The designs of {@code level} that a worn swarm satellite comes down as (tag {@code #void_reclaimer:derelicts}), in id order. */
    public static List<Entry> derelicts(ServerLevel level) {
        return designs(level.registryAccess()).stream().filter(entry -> entry.design().dimension().equals(level.dimension())
                && isDerelict(level.registryAccess(), entry)).toList();
    }

    /** Whether {@code entry} is in {@code #void_reclaimer:derelicts}, and so lies only where a derelict drifted down. */
    public static boolean isDerelict(RegistryAccess access, Entry entry) {
        return access.registryOrThrow(VoidReclaimerRegistries.RELIC)
                .getHolder(net.minecraft.resources.ResourceKey.create(VoidReclaimerRegistries.RELIC, entry.id()))
                .map(holder -> holder.is(com.voidreclaimer.registry.ModTags.DERELICTS)).orElse(false);
    }

    /** The design that lies at {@code spot}, {@code distance} blocks from spawn, or null if none can. */
    @Nullable
    public static Entry designOf(RelicField.Spot spot, double distance, List<Entry> designs) {
        return designOf(spot.seed(), distance, designs, Config.RELIC_GRAVEYARD_SHARE.get(), Config.RELIC_GRAVEYARD_MIN_DISTANCE.get());
    }

    /**
     * The same, pure: a region that {@link Graveyards#holds holds a graveyard} gets one of the graveyard designs that lie there, and any other
     * region one of the rest. With no graveyard design at that distance the region gets one of the rest after all.
     */
    @Nullable
    public static Entry designOf(long seed, double distance, List<Entry> designs, double graveyardShare, double graveyardFrom) {
        List<Entry> here = designs.stream().filter(entry -> entry.design().liesAt(distance)).toList();
        if (Graveyards.holds(seed, distance, graveyardShare, graveyardFrom)) {
            List<Entry> fleets = here.stream().filter(Relics::isGraveyard).toList();
            if (!fleets.isEmpty()) {
                return RelicPick.pick(seed, fleets, entry -> entry.id().hashCode(), entry -> entry.design().weight());
            }
        }
        return RelicPick.pick(seed, here.stream().filter(entry -> !isGraveyard(entry)).toList(), entry -> entry.id().hashCode(), entry -> entry.design().weight());
    }

    /** Whether {@code entry} is built from the graveyard shape, and so lies only where a graveyard falls. */
    public static boolean isGraveyard(Entry entry) {
        return entry.design().shape().built().filter(Graveyards.SHAPE::equals).isPresent();
    }

    /**
     * The blocks of a built wreck that a look hunts for (relic-build-says-where, the owner's "Build it" on n1212b-idea-relic-build-says-where):
     * its crawlspace's cache (the block holding the design's crawlspace loot), its locked room's cache and the lower block of that room's
     * door, and each of its heavy parts, in build order. {@link #landmarkName} says which is which.
     */
    public static List<Placed> landmarks(Entry entry, List<Placed> blocks) {
        Set<BlockPos> doors = new HashSet<>();
        blocks.stream().filter(block -> block.state().is(ModBlocks.WRECK_DOOR.get())).forEach(block -> doors.add(block.at()));
        return blocks.stream().filter(block -> isHeavy(entry, block) || landmarkName(entry, block) != null && !(doors.contains(block.at()) && doors.contains(block.at().below())))
                .toList();
    }

    private static boolean isHeavy(Entry entry, Placed block) {
        return entry.design().heavyParts().stream().anyMatch(part -> block.state().is(part.getBlock()));
    }

    /** What a landmark is, in a debug line's words; null for a heavy part, which its block's name says, and for a block that is none. */
    @Nullable
    public static String landmarkName(Entry entry, Placed block) {
        if (block.loot() != null) {
            return entry.design().crawlspace().filter(block.loot()::equals).isPresent() ? "crawlspace cache"
                    : entry.design().lockedRoom().filter(block.loot()::equals).isPresent() ? "locked room cache" : null;
        }
        return block.state().is(ModBlocks.WRECK_DOOR.get()) ? "locked room door" : null;
    }

    /** {@link #build}, kept for the last few wrecks asked for. */
    public static List<Placed> blocks(MinecraftServer server, RelicField.Spot spot, Entry entry) {
        return BUILT.computeIfAbsent(spot.seed() ^ entry.design().hashCode(), key -> build(server, spot, entry));
    }

    /** Every block of a wreck, the same every time for the same spot. */
    public static List<Placed> build(MinecraftServer server, RelicField.Spot spot, Entry entry) {
        RelicDesign design = entry.design();
        long seed = spot.seed() ^ entry.id().hashCode();
        Rotation rotation = Rotation.values()[Math.floorMod(turns(server, spot, entry), Rotation.values().length)];
        if (design.shape().template().isPresent()) {
            return lit(spot, RelicTemplates.build(server.getStructureManager(), design.shape().template().get(), design.damage(), spot.at(), rotation, RandomSource.create(seed)));
        }
        RelicShape shape = design.shape().built().map(ModRegistries.RELIC_SHAPES::get).orElse(null);
        if (shape == null) {
            return List.of();
        }
        WreckLayout layout = WreckLayout.of(shape, design.shape().minLength(), design.shape().maxLength(), design.damage(),
                design.crawlspace().isPresent(), design.heavyParts().size(), seed);
        List<Placed> placed = new ArrayList<>(layout.cells().size());
        Map<BlockPos, String> parts = new HashMap<>();
        for (RelicShape.Cell cell : layout.cells()) {
            BlockState state = design.palette().get(cell.part());
            if (state != null) {
                BlockPos at = spot.at().offset(cell.at().rotate(rotation));
                placed.add(new Placed(at, state.rotate(rotation), null));
                parts.put(at, cell.part());
            }
        }
        Set<BlockPos> crawl = new HashSet<>();
        if (layout.crawl() != null) {
            layout.crawl().path().forEach(at -> crawl.add(spot.at().offset(at.rotate(rotation))));
            placed.add(new Placed(spot.at().offset(layout.crawl().cache().rotate(rotation)), ModBlocks.RELIC_LOCKER.get().defaultBlockState(), null, design.crawlspace().get()));
        }
        for (int part = 0; part < layout.heavy().size(); part++) {
            placed.add(new Placed(spot.at().offset(layout.heavy().get(part).rotate(rotation)), design.heavyParts().get(part).rotate(rotation), null));
        }
        List<Placed> wreck = lit(spot, placed);
        return design.lockedRoom().isPresent() ? withLockedRoom(wreck, parts, crawl, design, rotation, seed) : wreck;
    }

    /**
     * {@code wreck} with a {@link LockedRoom} cut into it, or as it is when it has no place for one. Last of all, out of the finished wreck,
     * lights and heavy parts too, so all else of it is block for block the wreck without one.
     *
     * @param parts which part of its shape each block of the wreck is; a block not among them (a light, a heavy part, a cache) stays
     * @param crawl the open cells of its crawlspace
     */
    private static List<Placed> withLockedRoom(List<Placed> wreck, Map<BlockPos, String> parts, Set<BlockPos> crawl, RelicDesign design, Rotation rotation, long seed) {
        BlockState wall = design.palette().getOrDefault(RelicShape.HULL, design.palette().get(RelicShape.TRIM));
        if (wall == null) {
            return wreck;
        }
        Map<BlockPos, String> all = new HashMap<>(parts);
        wreck.forEach(block -> all.putIfAbsent(block.at(), ""));
        LockedRoom.Cut room = LockedRoom.cut(all, crawl, RandomSource.create(seed + LockedRoom.SEED));
        if (room == null) {
            return wreck;
        }
        List<Placed> made = new ArrayList<>();
        // Its empty cells are written too: a wreck buried in an asteroid has rock where its shape has nothing.
        room.open().forEach(at -> made.add(new Placed(at, Blocks.AIR.defaultBlockState(), null)));
        room.walls().forEach(at -> made.add(new Placed(at, wall.rotate(rotation), null)));
        BlockState door = ModBlocks.WRECK_DOOR.get().defaultBlockState().setValue(WreckDoorBlock.FACING, room.out());
        made.add(new Placed(room.door(), door, null));
        made.add(new Placed(room.door().above(), door, null));
        made.add(new Placed(room.cache(), ModBlocks.RELIC_LOCKER.get().defaultBlockState(), null, design.lockedRoom().orElseThrow()));
        Set<BlockPos> its = new HashSet<>();
        made.forEach(block -> its.add(block.at()));
        List<Placed> with = new ArrayList<>(wreck.size() + made.size());
        wreck.stream().filter(block -> !its.contains(block.at())).forEach(with::add);
        with.addAll(made);
        return with;
    }

    /** {@code blocks} with the wreck's working lights, if it keeps any ({@link WreckLights}, {@code relics.litShare}). */
    static List<Placed> lit(RelicField.Spot spot, List<Placed> blocks) {
        if (!WreckLights.lit(spot.seed(), Config.RELIC_LIT_SHARE.get())) {
            return blocks;
        }
        Set<BlockPos> taken = new HashSet<>();
        List<BlockPos> solid = new ArrayList<>();
        for (Placed block : blocks) {
            taken.add(block.at());
            if (!block.state().isAir()) {
                solid.add(block.at());
            }
        }
        List<Placed> withLights = new ArrayList<>(blocks);
        for (WreckLights.Light light : WreckLights.place(spot.seed(), solid, taken)) {
            withLights.add(new Placed(light.at(), lightBlock(light.kind()).defaultBlockState(), null));
        }
        return withLights;
    }

    /** The block of a {@link WreckLights} kind. */
    public static Block lightBlock(int kind) {
        return switch (kind) {
            case 0 -> ModBlocks.WRECK_NAV_LIGHT.get();
            case 1 -> ModBlocks.WRECK_EMERGENCY_LIGHT.get();
            default -> ModBlocks.WRECK_SPARKS.get();
        };
    }

    /**
     * The quarter turns a wreck is built with: its spot's, or, for a design in {@code #void_reclaimer:faces_black_hole}, those that point
     * its north end at the nearest black hole of its dimension within {@link RelicFacing#RINGS} of the black holes' regions. From the
     * black holes' field alone (the world's seed and the config, never a saved mass), so every chunk of the wreck agrees.
     */
    static int turns(MinecraftServer server, RelicField.Spot spot, Entry entry) {
        boolean watches = server.registryAccess().registryOrThrow(VoidReclaimerRegistries.RELIC)
                .getHolder(net.minecraft.resources.ResourceKey.create(VoidReclaimerRegistries.RELIC, entry.id()))
                .map(holder -> holder.is(com.voidreclaimer.registry.ModTags.FACES_BLACK_HOLE)).orElse(false);
        ServerLevel level = watches ? server.getLevel(entry.design().dimension()) : null;
        com.voidreclaimer.blackhole.BlackHoleField holes = level == null ? null : com.voidreclaimer.blackhole.BlackHoles.fieldOf(level);
        com.voidreclaimer.blackhole.BlackHoleField.Spot hole = holes == null ? null : holes.nearest(spot.at().getX() + 0.5, spot.at().getZ() + 0.5, RelicFacing.RINGS);
        return hole == null ? spot.turns() : RelicFacing.turnsToward(hole.centre().x - (spot.at().getX() + 0.5), hole.centre().z - (spot.at().getZ() + 0.5));
    }

    /** Writes the blocks of a wreck that {@code within} allows, with its lockers' loot and its core's kind. */
    public static void write(ServerLevelAccessor level, Entry entry, List<Placed> blocks, Predicate<BlockPos> within) {
        BlockPos prize = prizeLocker(blocks);
        for (Placed block : blocks) {
            if (within.test(block.at())) {
                level.setBlock(block.at(), block.state(), Block.UPDATE_CLIENTS);
                if (block.state().hasBlockEntity()) {
                    if (block.tag() != null && level.getBlockEntity(block.at()) instanceof BlockEntity entity) {
                        entity.loadWithComponents(block.tag(), level.registryAccess());
                    }
                    RandomizableContainer.setBlockEntityLootTable(level, level.getRandom(), block.at(), block.loot() != null ? block.loot()
                            : block.at().equals(prize) ? entry.design().prize().orElse(entry.design().loot()) : entry.design().loot());
                    if (level.getBlockEntity(block.at()) instanceof RelicCoreBlockEntity core) {
                        core.setKind(entry.design().kind());
                    }
                }
            }
        }
    }

    /** The one locker of a wreck that holds its prize: the first, which is the same in every chunk, since each has the whole list. */
    @Nullable
    private static BlockPos prizeLocker(List<Placed> blocks) {
        return blocks.stream().filter(block -> block.loot() == null && holdsLoot(block.state())).map(Placed::at).findFirst().orElse(null);
    }

    /** Whether a block takes a loot table, as a locker does, and as a chest in a pack's template would. */
    private static boolean holdsLoot(BlockState state) {
        return state.hasBlockEntity() && state.getBlock() instanceof EntityBlock block && block.newBlockEntity(BlockPos.ZERO, state) instanceof RandomizableContainer;
    }

    /** Writes this chunk's share of its region's wreck. */
    public static void place(WorldGenLevel level, ChunkAccess chunk, @Nullable RelicField field) {
        if (field == null) {
            return;
        }
        ChunkPos pos = chunk.getPos();
        RelicField.Spot spot = field.in(field.regionOf(pos.getMinBlockX()), field.regionOf(pos.getMinBlockZ()));
        if (spot == null || Math.abs(spot.at().getX() - pos.getMiddleBlockX()) > REACH || Math.abs(spot.at().getZ() - pos.getMiddleBlockZ()) > REACH) {
            return;
        }
        Entry entry = designOf(spot, field.distance(spot.at()), designs(level.getLevel()));
        if (entry != null) {
            write(level, entry, blocks(level.getServer(), spot, entry),
                    at -> at.getX() >> 4 == pos.x && at.getZ() >> 4 == pos.z);
        }
    }

    /** Where the wrecks of {@code level} lie, or null if it has none. */
    @Nullable
    public static RelicField fieldOf(ServerLevel level) {
        var generator = level.getChunkSource().getGenerator();
        return generator instanceof AsteroidChunkGenerator space ? space.relics(level) : generator instanceof RuinedEarthChunkGenerator earth ? earth.relics() : null;
    }
}
