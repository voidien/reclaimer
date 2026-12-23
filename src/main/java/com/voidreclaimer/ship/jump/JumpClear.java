package com.voidreclaimer.ship.jump;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Where a jumping vessel arrives (jump drive PR 4; the Jump Drive page: "a clear spot is found within about 256 blocks off stations, or
 * the jump is refused"): the target itself if its hull's box, grown by a margin, touches no block and no other vessel, else the nearest
 * such spot on rings round it out to the reach. Only spots whose chunks are loaded are tried, which the spool's ticket sees to round the
 * target ({@link Jumps}). A station is a vessel or blocks, so a spot clear of both is off every station.
 */
public final class JumpClear {
    /** The directions each ring tries, nearest the straight ones first: the 26 round a cube's middle. */
    private static final List<Vec3> DIRECTIONS = directions();

    private JumpClear() {}

    /**
     * The spots to try, in order, for a vessel whose box is {@code size} across at its widest: {@code target} first, then rings a size
     * apart (at least 8 blocks) out to {@code reach}, each in 26 directions. Pure.
     */
    public static List<Vec3> candidates(Vec3 target, double size, double reach) {
        List<Vec3> out = new ArrayList<>();
        out.add(target);
        double step = Math.max(8.0, size);
        for (double r = step; r <= reach + 1.0e-9; r += step) {
            for (Vec3 direction : DIRECTIONS) {
                out.add(target.add(direction.scale(r)));
            }
        }
        return out;
    }

    /**
     * The first clear spot for {@code ship}'s middle near {@code target}, or null. {@code box} is the vessel's hull box in the world now
     * and {@code middle} its middle (its pose's place); each spot is that box moved by the same offset. Only spots {@code allowed} says
     * may be landed on are tried (in range, out of a black hole's pull), and {@code taken} are the boxes of vessels that arrived this tick,
     * whose own boxes may not show it yet.
     */
    @Nullable
    public static Vec3 find(ServerLevel level, ServerSubLevel ship, AABB box, Vec3 middle, Vec3 target, double margin, double reach,
                            Predicate<Vec3> allowed, List<AABB> taken) {
        return find(level, List.of(ship), box, middle, target, margin, reach, allowed, taken);
    }

    /**
     * As {@link #find(ServerLevel, ServerSubLevel, AABB, Vec3, Vec3, double, double, Predicate, List)} for hulls that arrive together
     * ({@link JoinedHulls}): {@code box} is the one round them all, and none of {@code hulls} stands in its own way.
     */
    @Nullable
    public static Vec3 find(ServerLevel level, Collection<ServerSubLevel> hulls, AABB box, Vec3 middle, Vec3 target, double margin, double reach,
                            Predicate<Vec3> allowed, List<AABB> taken) {
        double size = Math.max(box.getXsize(), Math.max(box.getYsize(), box.getZsize())) + 2.0 * margin;
        for (Vec3 spot : candidates(target, size, reach)) {
            if (!allowed.test(spot)) {
                continue;
            }
            AABB moved = box.move(spot.subtract(middle)).inflate(margin);
            if (taken.stream().noneMatch(moved::intersects) && clear(level, hulls, moved)) {
                return spot;
            }
        }
        return null;
    }

    /**
     * How many chunks each way round where {@code middle} arrives must be loaded for {@code box} (in the world now, round {@code middle})
     * and {@code margin} round it to lie in loaded chunks there, with one to spare so what lands ticks; at least {@code least}, at most
     * {@code most}. Pure.
     */
    public static int chunksRound(AABB box, Vec3 middle, double margin, int least, int most) {
        return Math.max(least, Math.min(most, chunksNeeded(box, middle, margin)));
    }

    /** As {@link #chunksRound} with no least and no most: a vessel that needs more than a jump holds would land where nothing ticks. Pure. */
    static int chunksNeeded(AABB box, Vec3 middle, double margin) {
        double x = Math.max(middle.x - box.minX, box.maxX - middle.x);
        double z = Math.max(middle.z - box.minZ, box.maxZ - middle.z);
        return (int) Math.ceil((Math.max(x, z) + margin) / 16.0) + 1;
    }

    /**
     * Whether {@code box} lies in chunks loaded now (not only asked for: a chunk is never loaded here, so the server thread never waits),
     * inside the world's height, and touches no block and no vessel but {@code self}.
     */
    public static boolean clear(ServerLevel level, ServerSubLevel self, AABB box) {
        return clear(level, List.of(self), box);
    }

    /** As {@link #clear(ServerLevel, ServerSubLevel, AABB)}, touching no vessel but {@code selves}, which may be none. */
    public static boolean clear(ServerLevel level, Collection<ServerSubLevel> selves, AABB box) {
        int minX = (int) Math.floor(box.minX);
        int minY = (int) Math.floor(box.minY);
        int minZ = (int) Math.floor(box.minZ);
        int maxX = (int) Math.floor(box.maxX);
        int maxY = (int) Math.floor(box.maxY);
        int maxZ = (int) Math.floor(box.maxZ);
        if (minY < level.getMinBuildHeight() || maxY >= level.getMaxBuildHeight() || !loaded(level, minX, minZ, maxX, maxZ)) {
            return false;
        }
        for (ServerSubLevel other : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (!selves.contains(other) && !other.isRemoved() && touches(other.boundingBox(), box)) {
                return false;
            }
        }
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int sx = SectionPos.blockToSectionCoord(minX); sx <= SectionPos.blockToSectionCoord(maxX); sx++) {
            for (int sz = SectionPos.blockToSectionCoord(minZ); sz <= SectionPos.blockToSectionCoord(maxZ); sz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(sx, sz);
                if (chunk == null) {
                    return false;
                }
                for (int sy = SectionPos.blockToSectionCoord(minY); sy <= SectionPos.blockToSectionCoord(maxY); sy++) {
                    LevelChunkSection section = chunk.getSection(chunk.getSectionIndexFromSectionY(sy));
                    if (section.hasOnlyAir()) {
                        continue;
                    }
                    for (int x = Math.max(minX, SectionPos.sectionToBlockCoord(sx)); x <= Math.min(maxX, SectionPos.sectionToBlockCoord(sx, 15)); x++) {
                        for (int y = Math.max(minY, SectionPos.sectionToBlockCoord(sy)); y <= Math.min(maxY, SectionPos.sectionToBlockCoord(sy, 15)); y++) {
                            for (int z = Math.max(minZ, SectionPos.sectionToBlockCoord(sz)); z <= Math.min(maxZ, SectionPos.sectionToBlockCoord(sz, 15)); z++) {
                                if (!section.getBlockState(x & 15, y & 15, z & 15).isAir()) {
                                    return false;
                                }
                            }
                        }
                    }
                }
            }
        }
        return true;
    }

    /**
     * Whether every chunk under {@code box} ticks its blocks now ({@code shouldTickBlocksAt}), not only is loaded: a chunk at the border of
     * a ticket's area (a jump's far end, a player's view) is loaded and does not tick, so a vessel landed there would not move on (black
     * holes Phase 5, the orbit catch-up's wait for its landing).
     */
    public static boolean ticking(ServerLevel level, AABB box) {
        for (int cx = SectionPos.blockToSectionCoord(Mth.floor(box.minX)); cx <= SectionPos.blockToSectionCoord(Mth.floor(box.maxX)); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(Mth.floor(box.minZ)); cz <= SectionPos.blockToSectionCoord(Mth.floor(box.maxZ)); cz++) {
                if (!level.shouldTickBlocksAt(ChunkPos.asLong(cx, cz))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Whether every chunk under the blocks {@code minX..maxX}, {@code minZ..maxZ} is loaded now. */
    static boolean loaded(ServerLevel level, int minX, int minZ, int maxX, int maxZ) {
        for (int cx = SectionPos.blockToSectionCoord(minX); cx <= SectionPos.blockToSectionCoord(maxX); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(minZ); cz <= SectionPos.blockToSectionCoord(maxZ); cz++) {
                if (level.getChunkSource().getChunkNow(cx, cz) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean touches(BoundingBox3dc other, AABB box) {
        return other.minX() <= box.maxX && other.maxX() >= box.minX && other.minY() <= box.maxY && other.maxY() >= box.minY
                && other.minZ() <= box.maxZ && other.maxZ() >= box.minZ;
    }

    private static List<Vec3> directions() {
        List<Vec3> out = new ArrayList<>();
        for (int axes = 1; axes <= 3; axes++) {
            for (int x = -1; x <= 1; x++) {
                for (int y = -1; y <= 1; y++) {
                    for (int z = -1; z <= 1; z++) {
                        if (Math.abs(x) + Math.abs(y) + Math.abs(z) == axes) {
                            out.add(new Vec3(x, y, z).normalize());
                        }
                    }
                }
            }
        }
        return List.copyOf(out);
    }
}
