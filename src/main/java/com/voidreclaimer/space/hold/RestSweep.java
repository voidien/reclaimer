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
 * gathering a block. Before, its boxes were swept against every block in their reach each tick, about 2 ms a tick for a Titan, though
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
    static final String ENDED_SAFETY = "a safety sweep, after " + RECHECK + " answers in a row";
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

    private RestSweep(List<BodyBoxes.Box> body, Vec3 asked, boolean claim, Pose3d pose, Stamps frame, AABB worldReach, Stamps world,
            @Nullable TurnedSweep.Swept swept) {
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
        Stamps frame = Stamps.of(level, frameReach);
        Stamps world = Stamps.of(level, Holds.worldAround(pose, worldReach));
        return frame == null || world == null ? null : new RestSweep(List.copyOf(body), asked, claim, new Pose3d(pose), frame, worldReach, world, swept);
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
        if (answers >= RECHECK) {
            return ENDED_SAFETY;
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
        if (!frame.same(level)) {
            return ENDED_FRAME_BLOCKS;
        }
        if (same(pose, this.pose)) {
            if (!world.same(level)) {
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
            if (!walk(level, box, (index, section) -> sections.add(section))) {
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

        /** Whether each section is still the one it was, loaded here, with the same count of sets. */
        boolean same(Level level) {
            return walk(level, box, (index, section) -> index < sections.length && section == sections[index]
                    && ((SectionChanges) section).void_reclaimer$changes() == changes[index]);
        }

        /** Whether every section {@code box}'s blocks lie in is loaded here and holds only air: none of its blocks is met. */
        static boolean air(Level level, AABB box) {
            return walk(level, box, (index, section) -> section.hasOnlyAir());
        }
    }

    private interface Visit {
        boolean at(int index, LevelChunkSection section);
    }

    /**
     * Visits each section the blocks {@link Holds#parts} would read in {@code box} lie in, in a fixed order; false where a visit says stop
     * or a chunk there is not loaded on this side (looked up without loading it).
     */
    private static boolean walk(Level level, AABB box, Visit visit) {
        int y0 = Math.max(level.getMinBuildHeight(), Mth.floor(box.minY));
        int y1 = Math.min(level.getMaxBuildHeight() - 1, Mth.floor(box.maxY));
        if (y0 > y1) {
            return true;
        }
        int x0 = SectionPos.blockToSectionCoord(Mth.floor(box.minX)), x1 = SectionPos.blockToSectionCoord(Mth.floor(box.maxX));
        int z0 = SectionPos.blockToSectionCoord(Mth.floor(box.minZ)), z1 = SectionPos.blockToSectionCoord(Mth.floor(box.maxZ));
        int sy0 = SectionPos.blockToSectionCoord(y0), sy1 = SectionPos.blockToSectionCoord(y1);
        int index = 0;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    return false;
                }
                for (int y = sy0; y <= sy1; y++) {
                    if (!visit.at(index++, chunk.getSection(chunk.getSectionIndexFromSectionY(y)))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
