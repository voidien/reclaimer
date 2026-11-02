package com.voidreclaimer.relic;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.relic.RelicDesign;
import com.voidreclaimer.api.relic.RelicShape;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.earth.RuinedEarthChunkGenerator;
import com.voidreclaimer.registry.ModRegistries;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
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

    /** One block of a wreck, in the world. */
    public record Placed(BlockPos at, BlockState state) {}

    private Relics() {}

    /** The designs of this world, in an order that doesn't depend on how they loaded. */
    public static List<Entry> designs(RegistryAccess access) {
        return access.registryOrThrow(VoidReclaimerRegistries.RELIC).entrySet().stream()
                .map(entry -> new Entry(entry.getKey().location(), entry.getValue()))
                .sorted(Comparator.comparing(Entry::id)).toList();
    }

    /** The designs that lie in {@code level}. */
    public static List<Entry> designs(ServerLevel level) {
        return designs(level.registryAccess()).stream().filter(entry -> entry.design().dimension().equals(level.dimension())).toList();
    }

    /** The design that lies at {@code spot}, {@code distance} blocks from spawn, or null if none can. */
    @Nullable
    public static Entry designOf(RelicField.Spot spot, double distance, List<Entry> designs) {
        List<Entry> here = designs.stream().filter(entry -> entry.design().liesAt(distance)).toList();
        long total = here.stream().mapToLong(entry -> entry.design().weight()).sum();
        if (total <= 0) {
            return null;
        }
        long roll = Math.floorMod(RandomSource.create(spot.seed()).nextLong(), total);
        for (Entry entry : here) {
            roll -= entry.design().weight();
            if (roll < 0) {
                return entry;
            }
        }
        return null;
    }

    /** Every block of a wreck, the same every time for the same spot. */
    public static List<Placed> build(RelicField.Spot spot, Entry entry) {
        RelicDesign design = entry.design();
        RelicShape shape = ModRegistries.RELIC_SHAPES.get(design.shape().built());
        if (shape == null) {
            return List.of();
        }
        RandomSource random = RandomSource.create(spot.seed() ^ entry.id().hashCode());
        int shortest = Math.min(design.shape().minLength(), design.shape().maxLength());
        int length = shortest + random.nextInt(Math.abs(design.shape().maxLength() - design.shape().minLength()) + 1);
        List<RelicShape.Cell> cells = RelicDamage.apply(shape.build(random, length), design.damage(), length, random,
                part -> RelicShape.LOCKER.equals(part) || RelicShape.CORE.equals(part));
        Rotation rotation = Rotation.values()[Math.floorMod(spot.turns(), Rotation.values().length)];
        List<Placed> placed = new ArrayList<>(cells.size());
        for (RelicShape.Cell cell : cells) {
            BlockState state = design.palette().get(cell.part());
            if (state != null) {
                placed.add(new Placed(spot.at().offset(cell.at().rotate(rotation)), state.rotate(rotation)));
            }
        }
        return placed;
    }

    /** Writes the blocks of a wreck that {@code within} allows, with its lockers' loot and its core's kind. */
    public static void write(ServerLevelAccessor level, Entry entry, List<Placed> blocks, Predicate<BlockPos> within) {
        BlockPos prize = prizeLocker(entry, blocks);
        for (Placed block : blocks) {
            if (within.test(block.at())) {
                level.setBlock(block.at(), block.state(), Block.UPDATE_CLIENTS);
                if (block.state().hasBlockEntity()) {
                    RandomizableContainer.setBlockEntityLootTable(level, level.getRandom(), block.at(),
                            block.at().equals(prize) ? entry.design().prize().orElse(entry.design().loot()) : entry.design().loot());
                    if (level.getBlockEntity(block.at()) instanceof RelicCoreBlockEntity core) {
                        core.setKind(entry.design().kind());
                    }
                }
            }
        }
    }

    /** The one locker of a wreck that holds its prize: the first, so every chunk of the wreck agrees. */
    @Nullable
    private static BlockPos prizeLocker(Entry entry, List<Placed> blocks) {
        BlockState locker = entry.design().palette().get(RelicShape.LOCKER);
        if (locker == null) {
            return null;
        }
        return blocks.stream().filter(block -> block.state().is(locker.getBlock())).map(Placed::at).findFirst().orElse(null);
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
            write(level, entry, BUILT.computeIfAbsent(spot.seed() ^ entry.design().hashCode(), key -> build(spot, entry)),
                    at -> at.getX() >> 4 == pos.x && at.getZ() >> 4 == pos.z);
        }
    }

    /** Where the wrecks of {@code level} lie, or null if it has none. */
    @Nullable
    public static RelicField fieldOf(ServerLevel level) {
        var generator = level.getChunkSource().getGenerator();
        return generator instanceof AsteroidChunkGenerator space ? space.relics() : generator instanceof RuinedEarthChunkGenerator earth ? earth.relics() : null;
    }
}
