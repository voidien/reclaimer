package com.voidreclaimer.control;

import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * Finds a block by its {@link BlockIdentity} id after it moved: a ship assembled round it, or taken apart under it (the owner's answer
 * {@code cp-pin-identity}). In this order: the block entity at the last place, if it still holds the id (the usual case, and the only one
 * read while a block stays put); else the one holding it nearest the last world point, within {@link #REACH}, in the world or in any
 * loaded ship whose plot holds that point under the ship's pose. Loaded chunks only ({@code getChunkNow}): a search never loads or
 * waits for one, so a block in an unloaded chunk is "not found" for now, and found again once its chunk loads; a last place in the world
 * whose chunk is not loaded is not searched round at all ({@link #searches}). A removed ship's
 * lingering plot is never searched. A second block entity holding the same id (a copy from a schematic or a Blueprint Printer) gets a fresh
 * id when found, the one at or nearest the last place keeping it ({@link #choose}). Server thread only.
 */
public final class BlockFinder {
    /** How far from the last world point a moved block is looked for, in blocks. */
    public static final double REACH = 16.0;

    private BlockFinder() {}

    /** A block found: its block entity, its place (in a ship's plot when aboard) and where that is in the world now. */
    public record Found(BlockEntity blockEntity, BlockPos place, Vec3 world) {}

    /** A block entity seen holding the id, at {@code place}, at {@code world} in the world. */
    public record Seen<T>(T thing, BlockPos place, Vec3 world) {}

    /** Of the block entities seen holding one id: the one that keeps it, if any, and the copies, which get a fresh id. */
    public record Choice<T>(Optional<Seen<T>> keeper, List<Seen<T>> copies) {}

    /**
     * The block entity holding {@code id}, or empty when no loaded one does. {@code lastWorldPoint} is where the block was in the world
     * when last found; null reads the last place's centre (a place in the world). A found block's place and world point are what the
     * reference keeps for next time.
     */
    public static Optional<Found> find(ServerLevel level, UUID id, BlockPos lastPlace, @Nullable Vec3 lastWorldPoint) {
        BlockEntity at = loadedAt(level, lastPlace);
        if (at != null && BlockIdentity.holds(at, id)) {
            Vec3 world = Ships.worldCentre(level, lastPlace);
            return Optional.of(new Found(at, lastPlace, world == null ? Vec3.atCenterOf(lastPlace) : world));
        }
        boolean inPlot = Ships.inPlots(level, lastPlace);
        if (!searches(inPlot, LoadedNow.loaded(level, lastPlace))) {
            return Optional.empty();
        }
        Vec3 near = lastWorldPoint != null ? lastWorldPoint : inPlot ? null : Vec3.atCenterOf(lastPlace);
        if (near == null) {
            return Optional.empty();
        }
        List<Seen<BlockEntity>> holding = new ArrayList<>();
        inWorld(level, id, near, holding);
        inShips(level, id, near, holding);
        Choice<BlockEntity> choice = choose(lastPlace, near, REACH, holding);
        for (Seen<BlockEntity> copy : choice.copies()) {
            BlockIdentity.renew(copy.thing());
        }
        return choice.keeper().map(seen -> new Found(seen.thing(), seen.place(), seen.world()));
    }

    /**
     * Whether a block not at its last place is looked for nearby. A last place in the world whose chunk is not loaded is "not found for
     * now": the block may still stand there, and a copy holding the same id within reach (a creative pick, {@code /clone}, a schematic
     * print) must not take the reference meanwhile (found in the {@code block-identity} review). A last place in a ship's plot is looked
     * for whether or not its chunk is loaded: a ship set down leaves its plot, and its blocks are then in the world near the last point.
     */
    static boolean searches(boolean lastPlaceInPlot, boolean lastPlaceLoaded) {
        return lastPlaceInPlot || lastPlaceLoaded;
    }

    /**
     * Which of {@code holding} keeps the id: the one at {@code lastPlace}, else the one nearest {@code lastWorld} (ties by place, so the
     * choice never depends on the order the chunks were read in). Only those at the last place or within {@code reach} of the last
     * world point count; the others among them are copies.
     */
    public static <T> Choice<T> choose(BlockPos lastPlace, Vec3 lastWorld, double reach, List<Seen<T>> holding) {
        List<Seen<T>> counted = new ArrayList<>();
        for (Seen<T> seen : holding) {
            if (seen.place().equals(lastPlace) || seen.world().distanceToSqr(lastWorld) <= reach * reach) {
                counted.add(seen);
            }
        }
        Optional<Seen<T>> keeper = counted.stream().filter(seen -> seen.place().equals(lastPlace)).findFirst()
                .or(() -> counted.stream().min(Comparator.<Seen<T>>comparingDouble(seen -> seen.world().distanceToSqr(lastWorld))
                        .thenComparing(Seen::place)));
        List<Seen<T>> copies = new ArrayList<>(counted);
        keeper.ifPresent(copies::remove);
        return new Choice<>(keeper, copies);
    }

    /** The block entity at {@code pos} if its chunk is loaded now and it is not in a removed ship's lingering plot; never loads. */
    @Nullable
    private static BlockEntity loadedAt(ServerLevel level, BlockPos pos) {
        if (Ships.lingering(level, pos)) {
            return null;
        }
        BlockEntity found = LoadedNow.blockEntity(level, pos);
        return found == null || found.isRemoved() ? null : found;
    }

    /** The world's loaded block entities holding {@code id} within {@link #REACH} of {@code near}, the plots' chunks left out. */
    private static void inWorld(ServerLevel level, UUID id, Vec3 near, List<Seen<BlockEntity>> out) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        forChunks(near, cell -> {
            if (container != null && container.inBounds(cell)) {
                return;
            }
            LevelChunk chunk = level.getChunkSource().getChunkNow(cell.x, cell.z);
            if (chunk != null) {
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    Vec3 world = Vec3.atCenterOf(entity.getBlockPos());
                    if (!entity.isRemoved() && BlockIdentity.holds(entity, id) && world.distanceToSqr(near) <= REACH * REACH) {
                        out.add(new Seen<>(entity, entity.getBlockPos(), world));
                    }
                }
            }
        });
    }

    /**
     * The loaded ships' block entities holding {@code id} within {@link #REACH} of {@code near}: for each ship, the chunks of its own plot
     * round {@code near} taken back under its pose.
     */
    private static void inShips(ServerLevel level, UUID id, Vec3 near, List<Seen<BlockEntity>> out) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        for (SubLevel sub : List.copyOf(container.getAllSubLevels())) {
            if (!(sub instanceof ServerSubLevel ship) || ship.isRemoved()) {
                continue;
            }
            Vec3 local = ship.logicalPose().transformPositionInverse(near);
            forChunks(local, cell -> {
                if (!container.inBounds(cell) || container.getPlot(cell) != ship.getPlot()) {
                    return;
                }
                LevelChunk chunk = level.getChunkSource().getChunkNow(cell.x, cell.z);
                if (chunk != null) {
                    for (BlockEntity entity : chunk.getBlockEntities().values()) {
                        if (entity.isRemoved() || !BlockIdentity.holds(entity, id)) {
                            continue;
                        }
                        Vec3 point = ship.logicalPose().transformPosition(Vec3.atCenterOf(entity.getBlockPos()));
                        if (point.distanceToSqr(near) <= REACH * REACH) {
                            out.add(new Seen<>(entity, entity.getBlockPos(), point));
                        }
                    }
                }
            });
        }
    }

    /** Each chunk column the box of {@link #REACH} round {@code centre} touches. */
    private static void forChunks(Vec3 centre, java.util.function.Consumer<ChunkPos> each) {
        int minX = SectionPos.blockToSectionCoord((int) Math.floor(centre.x - REACH));
        int maxX = SectionPos.blockToSectionCoord((int) Math.floor(centre.x + REACH));
        int minZ = SectionPos.blockToSectionCoord((int) Math.floor(centre.z - REACH));
        int maxZ = SectionPos.blockToSectionCoord((int) Math.floor(centre.z + REACH));
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                each.accept(new ChunkPos(x, z));
            }
        }
    }
}
