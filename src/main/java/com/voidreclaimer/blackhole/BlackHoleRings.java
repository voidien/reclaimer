package com.voidreclaimer.blackhole;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.blackhole.BlackHoleKind;
import com.voidreclaimer.api.relic.RelicDesign;
import com.voidreclaimer.api.relic.RelicShape;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.relic.BuiltinRelics;
import com.voidreclaimer.relic.Relics;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * Writes the broken rings of the earlier minds round deep space's black holes ({@link BlackHoleRing}) as chunks are made: each chunk
 * its own share, so the ring is whole once its chunks are. Its blocks are a mind wreck's (casing, arrays, a locker, a data core of the
 * mind kind), salvaged as any wreck's are; its locker holds a medium mind wreck's prize.
 */
public final class BlackHoleRings {
    /** What the ring is written as: a mind wreck's loot, prize and core kind. Not a registered design: the ring lies by its hole, not in a relic region. */
    public static final Relics.Entry RING = new Relics.Entry(VoidReclaimer.id("black_hole_ring"), new RelicDesign(RelicDesign.DEEP_SPACE, Relics.MIND, 1, 0.0,
            RelicDesign.ANY_DISTANCE, 0f, BuiltinRelics.MEDIUM_LOOT, Optional.of(BuiltinRelics.MIND_MEDIUM_PRIZE), Map.of(),
            new RelicDesign.Shape(BuiltinRelics.MIND_ARRAY.getId(), 1, 1)));

    private BlackHoleRings() {}

    /** The ring round the black hole nearest {@code x, z} in {@code level}, or null if that hole has none or the level has no holes. */
    @Nullable
    public static BlackHoleRing.Ring near(ServerLevel level, double x, double z) {
        BlackHoleField field = BlackHoles.fieldOf(level);
        BlackHoleField.Spot spot = field == null ? null : field.nearest(x, z, 1);
        BlackHoleKind kind = spot == null ? null : level.registryAccess().registryOrThrow(VoidReclaimerRegistries.BLACK_HOLE_KIND).get(spot.kind());
        return kind == null ? null : BlackHoleRing.of(level.getSeed(), spot.regionX(), spot.regionZ(), spot.centre().x, spot.centre().y, spot.centre().z,
                kind.radius(), Config.BLACK_HOLE_RING_SHARE.get());
    }

    /** The ring's blocks in the columns {@code minX..maxX}, {@code minZ..maxZ}. */
    public static List<Relics.Placed> blocks(BlackHoleRing.Ring ring, int minX, int minZ, int maxX, int maxZ) {
        List<Relics.Placed> placed = new ArrayList<>();
        for (BlackHoleRing.Cell cell : BlackHoleRing.cells(ring, minX, minZ, maxX, maxZ)) {
            placed.add(new Relics.Placed(new BlockPos(cell.x(), cell.y(), cell.z()), state(cell.part()), null));
        }
        return placed;
    }

    private static BlockState state(String part) {
        return switch (part) {
            case RelicShape.ARRAY -> ModBlocks.RELIC_ARRAY.get().defaultBlockState();
            case RelicShape.CORE -> ModBlocks.RELIC_CORE.get().defaultBlockState();
            case RelicShape.LOCKER -> ModBlocks.RELIC_LOCKER.get().defaultBlockState();
            default -> ModBlocks.RELIC_CASING.get().defaultBlockState();
        };
    }

    /** Writes this chunk's share of the ring round its nearest black hole, if that hole has one. */
    public static void place(WorldGenLevel level, ChunkAccess chunk) {
        ChunkPos pos = chunk.getPos();
        BlackHoleRing.Ring ring = near(level.getLevel(), pos.getMiddleBlockX(), pos.getMiddleBlockZ());
        if (ring == null || !ring.reaches(pos.getMinBlockX(), pos.getMinBlockZ(), pos.getMaxBlockX(), pos.getMaxBlockZ())) {
            return;
        }
        List<Relics.Placed> blocks = blocks(ring, pos.getMinBlockX(), pos.getMinBlockZ(), pos.getMaxBlockX(), pos.getMaxBlockZ());
        if (!blocks.isEmpty()) {
            Relics.write(level, RING, blocks, at -> true);
        }
    }
}
