package com.voidreclaimer.space.hold;

import com.voidreclaimer.body.BodyBoxes;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniondc;
import org.joml.Vector3dc;

/**
 * A parked big body at rest (known issue {@code measure-tick-costs}; the owner's answer of 2026-12-01, "skip the sweep while at rest"):
 * what one of its sweeps took in and gave back, kept while that sweep moved it nowhere, so the same sweep asked again is answered without
 * gathering a block. Before, its boxes were swept against every block in their reach each tick, about 2 ms a tick for a 61-block body, though
 * nothing moved.
 *
 * <p>The answer given again is the sweep's own, never a guess: it is given only while everything that sweep read is as it was. So it
 * ends, and the body is swept anew, when
 * <ul>
 * <li>its boxes differ: it moved or was moved in its frame, a part was fitted or taken off, its size or its yaw changed (each moves a box);
 * <li>the speed it asks differs (a knock, a push, another pull), or a move claim stands for its own move or the other way round;
 * <li>a block changed in any section its reach covers, the frame's own blocks and the world's ({@link SectionChanges}), or a section there
 *     was loaded, unloaded or replaced;
 * <li>its frame's pose differs, unless every section of the world's blocks in its reach, where the frame stood and where it stands now,
 *     holds only air: the frame's own blocks never move in its coordinates, so on a deck that moves or turns through empty space it rests on;
 * <li>it was answered {@link #RECHECK} times: a block whose shape follows its block entity and not its state changes no section, so it
 *     is swept anew now and then for that alone. Such are an opening shulker box, and a piston's moving block, whose shape follows its
 *     progress until the block it carries is set at the end: a body resting over a piston that pulls its block away falls a tick or two
 *     late.
 * </ul>
 * A new hold starts with none, and each side's hold keeps its own, so a client and its server answer alike. Not saved.
 */
final class RestSweep {
    /** Answers in a row before the body is swept anew for safety's sake (5 s of a body's ticks): one sweep in a hundred is still made. */
    static final int RECHECK = 100;

    /** Why a rest ended ({@link #miss}), as {@code debug held} says it: it was answered {@link #RECHECK} times. */
    static final String ENDED_SAFETY = endedSafety(RECHECK);

    /** Why a rest ended ({@link #miss}) that was answered its {@code limit} times. */
    static String endedSafety(int limit) {
        return "a safety sweep, after " + limit + " answers in a row";
    }

    /**
     * The answers a rest begun on game tick {@code begun} gives before its safety sweep when it did not begin right after one
     * ({@code Holds.bigSweep}): as many as bring that sweep, one tick after its last answer, onto a tick of the body's own slot, a game
     * time equal to its entity id modulo {@link #RECHECK}; from 1 to {@link #RECHECK}. Bodies that came to rest together (a world loaded,
     * a scene built) were else all swept anew on one tick once in {@link #RECHECK} (8 parked bodies: 2.8 ms on one client tick); a rest
     * begun after its safety sweep runs {@link #RECHECK}, so each keeps its own slot's distance from the others (the idea row
     * n1210p-idea-held-stagger-safety, the owner's Build it). Ids match on the client and the server; a client's game time a tick off
     * moves only when its sweep is made anew, never its answer.
     */
    static int slottedLimit(int entityId, long begun) {
        return 1 + (int) Math.floorMod(entityId - begun - 2, (long) RECHECK);
    }
    static final String ENDED_CLAIM = "a move claim stood for its own move, or its own move for a claim";
    static final String ENDED_SPEED = "the speed it asks changed (a knock, a push, another pull)";
    static final String ENDED_BOXES = "its boxes changed (it moved or was moved, a part was fitted or taken off, its size or yaw changed)";
    static final String ENDED_FRAME_BLOCKS = "a block changed in a section of its ship's blocks it reaches, or such a section was loaded or unloaded";
    static final String ENDED_WORLD_BLOCKS = "a block changed in a section of the world's blocks it reaches, or such a section was loaded or unloaded";
    static final String ENDED_FRAME_MOVED = "its ship moved or turned with the world's blocks in its reach";

    private final List<BodyBoxes.Box> body;
    private final Vec3 asked;
    private final boolean claim;
    private final Pose3d pose;
    private final Stamps frame;
    private final AABB worldReach;
    private final Stamps world;
    /** What the sweep gave back; null for a push, which gave back nothing but that it pushed nowhere. */
    @Nullable
    final TurnedSweep.Swept swept;
    private int answers;
    /** The answers this rest gives before its safety sweep: {@link #RECHECK}, or fewer for one not begun after a safety sweep ({@link #slottedLimit}). */
    private final int limit;
    /** For {@code debug held} only: the section whose change ended this rest, set by {@link #miss} as it ends; null before, or for another reason. */
    @Nullable
    private Woke woke;

    private RestSweep(List<BodyBoxes.Box> body, Vec3 asked, boolean claim, Pose3d pose, Stamps frame, AABB worldReach, Stamps world,
            @Nullable TurnedSweep.Swept swept, int limit) {
        this.limit = limit;
        this.body = body;
        this.asked = asked;
        this.claim = claim;
        this.pose = pose;
        this.frame = frame;
        this.worldReach = worldReach;
        this.world = world;
        this.swept = swept;
    }

    /**
     * What a sweep of {@code body} by {@code asked} gave back ({@code swept}), for the frame at {@code pose}: it read the frame's own blocks
     * in {@code frameReach} and the world's in {@code worldReach}, both boxes in the frame's coordinates. Null where a chunk it read is not
     * loaded on this side: that sweep is never answered again.
     */
    @Nullable
    static RestSweep of(Level level, List<BodyBoxes.Box> body, Vec3 asked, boolean claim, Pose3dc pose, AABB frameReach, AABB worldReach,
            @Nullable TurnedSweep.Swept swept) {
        return of(level, body, asked, claim, pose, frameReach, worldReach, swept, RECHECK);
    }

    /** As {@link #of(Level, List, Vec3, boolean, Pose3dc, AABB, AABB, TurnedSweep.Swept)}, answering {@code limit} times before its safety sweep. */
    @Nullable
    static RestSweep of(Level level, List<BodyBoxes.Box> body, Vec3 asked, boolean claim, Pose3dc pose, AABB frameReach, AABB worldReach,
            @Nullable TurnedSweep.Swept swept, int limit) {
        Stamps frame = Stamps.of(level, frameReach);
        Stamps world = Stamps.of(level, Holds.worldAround(pose, worldReach));
        return frame == null || world == null ? null
                : new RestSweep(List.copyOf(body), asked, claim, new Pose3d(pose), frame, worldReach, world, swept, limit);
    }

    /**
     * Whether the same sweep, asked again now, would give back what it did: everything it read is as it was (the class's list). Counts an
     * answer when it would.
     */
    boolean holds(Level level, List<BodyBoxes.Box> body, Vec3 asked, boolean claim, Pose3dc pose) {
        return miss(level, body, asked, claim, pose) == null;
    }

    /**
     * Why the same sweep, asked again now, would not give back what it did (one of the {@code ENDED_} reasons, the first of the class's
     * list that differs), or null where it would: then counts an answer, as {@link #holds} does. The reason only tells {@code debug held}
     * why a rest ended ({@code HoldReadout}); the answer is the same either way.
     */
    @Nullable
    String miss(Level level, List<BodyBoxes.Box> body, Vec3 asked, boolean claim, Pose3dc pose) {
        if (answers >= limit) {
            return endedSafety(limit);
        }
        if (claim != this.claim) {
            return ENDED_CLAIM;
        }
        if (!asked.equals(this.asked)) {
            return ENDED_SPEED;
        }
        if (!body.equals(this.body)) {
            return ENDED_BOXES;
        }
        int at = frame.differs(level);
        if (at >= 0) {
            woke = frame.woke(level, true, at);
            return ENDED_FRAME_BLOCKS;
        }
        if (same(pose, this.pose)) {
            at = world.differs(level);
            if (at >= 0) {
                woke = world.woke(level, false, at);
                return ENDED_WORLD_BLOCKS;
            }
        } else if (!world.air || !Stamps.air(level, Holds.worldAround(pose, worldReach))) {
            return ENDED_FRAME_MOVED;
        }
        answers++;
        return null;
    }

    /** How many times in a row this rest answered for the sweep. */
    int answers() {
        return answers;
    }

    /** The answers this rest gives before its safety sweep. */
    int limit() {
        return limit;
    }

    /** Whether this rest gave all its answers, so its next sweep is (or was) its safety sweep. */
    boolean spent() {
        return answers >= limit;
    }

    /** The section whose change ended this rest ({@link #miss}), or null: none did, or it has not ended. Read by {@code debug held} only. */
    @Nullable
    Woke woke() {
        return woke;
    }

    /**
     * A section a rest read, for {@code debug held} (n1201g-held-rest-sections): of its ship's blocks or the world's ({@code ship}), at
     * section coordinates {@code x y z}, its count of sets as the rest kept it and now ({@link #NOT_LOADED} where its chunk is not loaded
     * here, {@link #REPLACED} where the section was loaded anew).
     */
    record Woke(boolean ship, int x, int y, int z, int kept, int now) {
        boolean at(boolean ship, int x, int y, int z) {
            return this.ship == ship && this.x == x && this.y == y && this.z == z;
        }
    }

    /** {@link Woke#now} for a section whose chunk is not loaded here. */
    static final int NOT_LOADED = -1;
    /** {@link Woke#now} for a section loaded anew since the rest read it. */
    static final int REPLACED = -2;

    /** Each section this rest reads, its ship's first, then the world's where it stood, with its kept and current counts. Read only. */
    List<Woke> sections(Level level) {
        List<Woke> out = new ArrayList<>();
        frame.each(level, true, out);
        world.each(level, false, out);
        return out;
    }

    private static boolean same(Pose3dc a, Pose3dc b) {
        return same(a.position(), b.position()) && same(a.scale(), b.scale()) && same(a.rotationPoint(), b.rotationPoint())
                && same(a.orientation(), b.orientation());
    }

    private static boolean same(Vector3dc a, Vector3dc b) {
        return a.x() == b.x() && a.y() == b.y() && a.z() == b.z();
    }

    private static boolean same(Quaterniondc a, Quaterniondc b) {
        return a.x() == b.x() && a.y() == b.y() && a.z() == b.z() && a.w() == b.w();
    }

    /**
     * The chunk sections a box of blocks lies in, each as it was (the object, so one loaded anew is another, and its count of sets), in the
     * order {@link #walk} visits them, and whether all of them hold only air. Read the box from the same level as {@link Holds#parts} does.
     */
    private record Stamps(AABB box, LevelChunkSection[] sections, int[] changes, boolean air) {
        @Nullable
        static Stamps of(Level level, AABB box) {
            List<LevelChunkSection> sections = new ArrayList<>();
            if (walk(level, box, (index, section) -> sections.add(section)) >= 0) {
                return null;
            }
            int[] changes = new int[sections.size()];
            boolean air = true;
            for (int i = 0; i < changes.length; i++) {
                changes[i] = ((SectionChanges) sections.get(i)).void_reclaimer$changes();
                air &= sections.get(i).hasOnlyAir();
            }
            return new Stamps(box, sections.toArray(LevelChunkSection[]::new), changes, air);
        }

        /**
         * The index of the first section that is not the one it was, loaded here, with the same count of sets, or -1 where each still is.
         */
        int differs(Level level) {
            return walk(level, box, (index, section) -> index < sections.length && section == sections[index]
                    && ((SectionChanges) section).void_reclaimer$changes() == changes[index]);
        }

        /** The section at {@code index}, its count as kept and as it is now. Called only as a rest ends, or by {@code debug held}. */
        Woke woke(Level level, boolean ship, int index) {
            SectionPos at = sectionAt(level, box, index);
            LevelChunk chunk = level.getChunkSource().getChunkNow(at.x(), at.z());
            int kept = index < changes.length ? changes[index] : 0;
            int now;
            if (chunk == null) {
                now = NOT_LOADED;
            } else {
                LevelChunkSection section = chunk.getSection(chunk.getSectionIndexFromSectionY(at.y()));
                now = index < sections.length && section == sections[index] ? ((SectionChanges) section).void_reclaimer$changes() : REPLACED;
            }
            return new Woke(ship, at.x(), at.y(), at.z(), kept, now);
        }

        void each(Level level, boolean ship, List<Woke> out) {
            for (int i = 0; i < sections.length; i++) {
                out.add(woke(level, ship, i));
            }
        }

        /** Whether every section {@code box}'s blocks lie in is loaded here and holds only air: none of its blocks is met. */
        static boolean air(Level level, AABB box) {
            return walk(level, box, (index, section) -> section.hasOnlyAir()) < 0;
        }
    }

    private interface Visit {
        boolean at(int index, LevelChunkSection section);
    }

    /**
     * Visits each section the blocks {@link Holds#parts} would read in {@code box} lie in, in a fixed order (along x, then z, then y
     * innermost; {@link #sectionAt}); -1 where every visit went on, else the index where a visit said stop, or of the first section of a
     * chunk there not loaded on this side (looked up without loading it).
     */
    private static int walk(Level level, AABB box, Visit visit) {
        int y0 = Math.max(level.getMinBuildHeight(), Mth.floor(box.minY));
        int y1 = Math.min(level.getMaxBuildHeight() - 1, Mth.floor(box.maxY));
        if (y0 > y1) {
            return -1;
        }
        int x0 = SectionPos.blockToSectionCoord(Mth.floor(box.minX)), x1 = SectionPos.blockToSectionCoord(Mth.floor(box.maxX));
        int z0 = SectionPos.blockToSectionCoord(Mth.floor(box.minZ)), z1 = SectionPos.blockToSectionCoord(Mth.floor(box.maxZ));
        int sy0 = SectionPos.blockToSectionCoord(y0), sy1 = SectionPos.blockToSectionCoord(y1);
        int index = 0;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    return index;
                }
                for (int y = sy0; y <= sy1; y++) {
                    if (!visit.at(index, chunk.getSection(chunk.getSectionIndexFromSectionY(y)))) {
                        return index;
                    }
                    index++;
                }
            }
        }
        return -1;
    }

    /** The section {@link #walk} visits at {@code index} in {@code box}. */
    private static SectionPos sectionAt(Level level, AABB box, int index) {
        int y0 = Math.max(level.getMinBuildHeight(), Mth.floor(box.minY));
        int y1 = Math.min(level.getMaxBuildHeight() - 1, Mth.floor(box.maxY));
        int z0 = SectionPos.blockToSectionCoord(Mth.floor(box.minZ)), z1 = SectionPos.blockToSectionCoord(Mth.floor(box.maxZ));
        int sy0 = SectionPos.blockToSectionCoord(y0), sy1 = SectionPos.blockToSectionCoord(y1);
        int ny = sy1 - sy0 + 1, nz = z1 - z0 + 1;
        return SectionPos.of(SectionPos.blockToSectionCoord(Mth.floor(box.minX)) + index / ny / nz, sy0 + index % ny, z0 + index / ny % nz);
    }
}
