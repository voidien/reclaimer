package com.voidreclaimer.station;

import com.voidreclaimer.ship.AboardEntities;
import com.voidreclaimer.ship.MovingParts;
import com.voidreclaimer.ship.RecordedChanges;
import com.voidreclaimer.network.StationPreviewPayload;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Turns the blocks round a station's heart (a Station Core or Station Anchor) into a station (a Sable ship) and sets a station down again as blocks.
 *
 * <p>Assembly is Sable's own: a flood fill over the 18 face-and-edge neighbours from the core
 * ({@code SubLevelAssemblyHelper.gatherConnectedBlocks}), then {@code assembleBlocks}, which moves blocks, block
 * entities and hanging entities into a new plot. Setting down has no Sable API; Aeronautics' "Simulated" jar has one
 * ({@code SimAssemblyHelper.disassembleSubLevel}) which moves blocks turned by whole quarter turns about Y only, so the
 * ship must be level and is snapped to the nearest quarter turn. The emptied ship is removed by Sable on its next tick.
 */
public final class StationAssembly {
    /** What a call did, for messages and the peripheral. */
    public enum Result { ASSEMBLED, DISASSEMBLED, ALREADY_ASSEMBLED, NOT_ASSEMBLED, NOTHING, TOO_BIG, NOT_LEVEL, BLOCKED, DOCKED, OUTSIDE_WORLD, FAILED }

    /** The station's mark in Sable's per-ship user data. */
    static final String STATION_TAG = "void_reclaimer_station";
    /** In a station's user data: the id of the heart that assembled it. */
    static final String HEART_TAG = "station_core";

    private StationAssembly() {}

    /**
     * Sneak-use at a heart, in two steps (UI 6.1). The first previews: the player is told what it would gather or where it would land,
     * and sees it outlined, with what stops it. A second sneak-use on the same heart while that preview is armed checks again and does
     * it: assemble if the heart sits in the world, set down if it is a station. A failed preview arms nothing, and a preview of the other
     * job (the heart was assembled or set down in between) previews again.
     *
     * @return what the second step did, or null when this use only previewed
     */
    public static Result use(StationHeart heart, ServerPlayer player) {
        long now = player.serverLevel().getGameTime();
        boolean setDown = heart.ship() != null;
        if (PreviewArming.SERVER.take(player.getUUID(), heart.id(), setDown, now)) {
            Result result = setDown ? disassemble(heart) : assemble(heart);
            PacketDistributor.sendToPlayer(player, StationPreviewPayload.CLEAR);
            player.displayClientMessage(message(heart, result), true);
            return result;
        }
        Check check = check(heart);
        if (check.ok()) {
            PreviewArming.SERVER.arm(player.getUUID(), heart.id(), check.setDown(), now);
        }
        PacketDistributor.sendToPlayer(player, StationPreviewPayload.of(check.setDown(), check.cells(), check.problems()));
        player.displayClientMessage(preview(heart, check, player.getEyePosition(), player.getYRot(), player.level().getMaxBuildHeight()), true);
        return null;
    }

    /** {@code n} blocks, as "1 block" or "12 blocks". */
    static Component blocks(int n) {
        return Component.translatable(n == 1 ? "message.void_reclaimer.station.preview.blocks_one" : "message.void_reclaimer.station.preview.blocks", n);
    }

    /**
     * The words for a preview: what it would do and how to go ahead, or what stops it, how many and where. Never names a colour; the
     * keys are passed as key names, so they read as the player has bound them.
     *
     * @param eye  the player's eyes, to say where the nearest problem is
     * @param yaw  where the player faces
     * @param top  the level's build limit, to say whether the outside of the world is above or below
     */
    public static Component preview(StationHeart heart, Check check, Vec3 eye, float yaw, int top) {
        String key = "message.void_reclaimer.station.preview.";
        Component sneak = Component.keybind("key.sneak");
        Component use = Component.keybind("key.use");
        Component line = switch (check.outcome()) {
            case ASSEMBLED -> Component.translatable(key + "assemble", blocks(check.blocks()), check.limit(), sneak, use);
            case DISASSEMBLED -> Component.translatable(key + "set_down", sneak, use);
            case TOO_BIG -> Component.translatable(key + "too_big", blocks(check.limit()));
            case NOT_LEVEL -> Component.translatable(key + "not_level", Math.round(check.tilt()), Math.round(StationMath.LEVEL_TOLERANCE_DEGREES));
            case BLOCKED -> {
                Bearing nearest = nearest(check.problems(), eye, yaw);
                yield Component.translatable(key + (check.problems().size() == 1 ? "blocked.one" : "blocked"), blocks(check.problems().size()),
                        blocks(nearest.distance()), Component.translatable(nearest.way().key()));
            }
            case OUTSIDE_WORLD -> Component.translatable(key + (check.problems().get(0).getY() >= top ? "outside_above" : "outside_below"),
                    blocks(check.problems().size()));
            default -> message(heart, check.outcome());
        };
        return line.copy().withStyle(check.ok() ? ChatFormatting.AQUA : ChatFormatting.GOLD);
    }

    /** Where the problem nearest {@code eye} lies. */
    static Bearing nearest(List<BlockPos> problems, Vec3 eye, float yaw) {
        Vec3 best = null;
        for (BlockPos problem : problems) {
            Vec3 at = Vec3.atCenterOf(problem).subtract(eye);
            if (best == null || at.lengthSqr() < best.lengthSqr()) {
                best = at;
            }
        }
        return Bearing.of(best == null ? Vec3.ZERO : best, yaw);
    }

    /**
     * What sneak-use at a heart would do now, without doing it (UI 6.1): assemble when the heart sits in the world, set the station
     * down when it is one.
     *
     * @param setDown  whether it would set the station down rather than assemble it
     * @param outcome  what the action would return: {@link Result#ASSEMBLED} or {@link Result#DISASSEMBLED} when it would work
     * @param blocks   the blocks it would gather, or the station's blocks when setting down
     * @param limit    the most blocks the heart assembles
     * @param cells    in world coordinates: what would be gathered, or where the station's blocks would land
     * @param problems in world coordinates: where the fill stopped ({@link Result#TOO_BIG}), the landing blocks in the way
     *                 ({@link Result#BLOCKED}), those outside the world ({@link Result#OUTSIDE_WORLD}) or the clamps holding a ship
     *                 ({@link Result#DOCKED}); empty otherwise
     * @param tilt     how far the station leans from level, in degrees; 0 while the heart sits in the world
     */
    public record Check(boolean setDown, Result outcome, int blocks, int limit, List<BlockPos> cells, List<BlockPos> problems, double tilt) {
        public Check {
            cells = List.copyOf(cells);
            problems = List.copyOf(problems);
        }

        static Check failed(boolean setDown, Result outcome, int limit) {
            return new Check(setDown, outcome, 0, limit, List.of(), List.of(), 0.0);
        }

        /** Whether the action would work. */
        public boolean ok() {
            return outcome == Result.ASSEMBLED || outcome == Result.DISASSEMBLED;
        }
    }

    /** What sneak-use at {@code heart} would do now: {@link #checkAssembly} or {@link #checkSetDown}. Changes nothing. */
    public static Check check(StationHeart heart) {
        return heart.ship() == null ? checkAssembly(heart) : checkSetDown(heart);
    }

    /** What assembling would gather now. */
    public static Check checkAssembly(StationHeart heart) {
        return gather(heart).check();
    }

    /** A fill from the heart and what it means; {@code result} is null when there is nothing to assemble. */
    private record Gathered(Check check, SubLevelAssemblyHelper.GatherResult result) {}

    private static Gathered gather(StationHeart heart) {
        int limit = heart.maxBlocks();
        if (!(heart.getLevel() instanceof ServerLevel level)) {
            return new Gathered(Check.failed(false, Result.FAILED, limit), null);
        }
        if (heart.ship() != null) {
            return new Gathered(Check.failed(false, Result.ALREADY_ASSEMBLED, limit), null);
        }
        BlockPos pos = heart.getBlockPos();
        SubLevelAssemblyHelper.GatherResult gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, level, limit, null);
        switch (gathered.assemblyState()) {
            case NO_BLOCKS -> { return new Gathered(Check.failed(false, Result.NOTHING, limit), null); }
            case TOO_MANY_BLOCKS -> { return new Gathered(tooBig(level, pos, limit, gathered), null); }
            default -> { }
        }
        if (gathered.blocks() == null || gathered.blocks().size() < 2) {
            return new Gathered(Check.failed(false, Result.NOTHING, limit), null);
        }
        List<BlockPos> cells = new ArrayList<>(gathered.blocks());
        return new Gathered(new Check(false, Result.ASSEMBLED, cells.size(), limit, cells, List.of(), 0.0), gathered);
    }

    /** A hull past the heart's limit: the cells the fill reached, and the ones where it stopped with more beyond. */
    private static Check tooBig(ServerLevel level, BlockPos pos, int limit, SubLevelAssemblyHelper.GatherResult gathered) {
        java.util.function.Predicate<BlockPos> solid = at -> !level.getBlockState(at).isAir();
        // Sable may not hand back what it reached when it gives up; the same capped fill finds it then.
        Collection<BlockPos> reached = gathered.blocks() == null || gathered.blocks().isEmpty()
                ? AssemblyCells.flood(pos, limit, solid) : gathered.blocks();
        List<BlockPos> stopped = AssemblyCells.frontier(reached, solid);
        return new Check(false, Result.TOO_BIG, reached.size(), limit, new ArrayList<>(reached), stopped, 0.0);
    }

    /** What setting the station down would do now: where each block would land, and which landing blocks are a problem. */
    public static Check checkSetDown(StationHeart heart) {
        int limit = heart.maxBlocks();
        if (!(heart.getLevel() instanceof ServerLevel level)) {
            return Check.failed(true, Result.FAILED, limit);
        }
        ServerSubLevel ship = heart.ship();
        if (ship == null) {
            return Check.failed(true, Result.NOT_ASSEMBLED, limit);
        }
        double tilt = StationMath.tiltDegrees(ship.logicalPose().orientation());
        List<BlockPos> blocks = blocksOf(level, ship);
        if (!StationMath.isLevel(ship.logicalPose().orientation(), StationMath.LEVEL_TOLERANCE_DEGREES)) {
            return new Check(true, Result.NOT_LEVEL, blocks.size(), limit, List.of(), List.of(), tilt);
        }
        if (blocks.isEmpty()) {
            return new Check(true, Result.NOTHING, 0, limit, List.of(), List.of(), tilt);
        }
        // A clamp keeps its visitor's blocks by where they lie in this ship's plot, which the world cannot honour (as at the portal).
        List<BlockPos> clamps = new ArrayList<>();
        for (BlockPos block : blocks) {
            if (level.getBlockEntity(block) instanceof DockHolder clamp && clamp.dockedShip().isDocked()) {
                clamps.add(BlockPos.containing(ship.logicalPose().transformPosition(Vec3.atCenterOf(block))));
            }
        }
        if (!clamps.isEmpty()) {
            return new Check(true, Result.DOCKED, blocks.size(), limit, List.of(), clamps, tilt);
        }
        SubLevelAssemblyHelper.AssemblyTransform transform = landing(level, heart, ship);
        List<BlockPos> cells = new ArrayList<>(blocks.size());
        List<BlockPos> outside = new ArrayList<>();
        List<BlockPos> inTheWay = new ArrayList<>();
        for (BlockPos block : blocks) {
            BlockPos where = transform.apply(block).immutable();
            cells.add(where);
            // Past the top or bottom of the world every block reads as air, and one set there is lost.
            if (level.isOutsideBuildHeight(where)) {
                outside.add(where);
                continue;
            }
            BlockState there = level.getBlockState(where);
            if (!there.isAir() && !there.canBeReplaced()) {
                inTheWay.add(where);
            }
        }
        if (!outside.isEmpty()) {
            return new Check(true, Result.OUTSIDE_WORLD, blocks.size(), limit, cells, outside, tilt);
        }
        if (!inTheWay.isEmpty()) {
            return new Check(true, Result.BLOCKED, blocks.size(), limit, cells, inTheWay, tilt);
        }
        return new Check(true, Result.DISASSEMBLED, blocks.size(), limit, cells, List.of(), tilt);
    }

    /** How the station's blocks map into the world when it is set down: about its heart, snapped to the nearest quarter turn. */
    private static SubLevelAssemblyHelper.AssemblyTransform landing(ServerLevel level, StationHeart heart, ServerSubLevel ship) {
        int turns = StationMath.quarterTurns(ship.logicalPose().orientation());
        BlockPos anchor = heart.getBlockPos();
        BlockPos target = BlockPos.containing(ship.logicalPose().transformPosition(Vec3.atCenterOf(anchor)));
        return new SubLevelAssemblyHelper.AssemblyTransform(anchor, target, turns, StationMath.blockRotation(turns), level);
    }

    /** Everything connected to the core becomes one station named after it. */
    public static Result assemble(StationHeart core) {
        Gathered gathered = gather(core);
        if (!gathered.check().ok() || !(core.getLevel() instanceof ServerLevel level)) {
            return gathered.check().outcome();
        }
        // Sable's assembly moves blocks and what hangs on them. What a bearing or piston of the station moves is set down first, and gathered with the
        // rest; the glue and what stands on the station are taken along here, as Simulated's own assembly does.
        if (MovingParts.stopAt(level, gathered.result().blocks())) {
            gathered = gather(core);
            if (!gathered.check().ok()) {
                return gathered.check().outcome();
            }
        }
        BlockPos pos = core.getBlockPos();
        String name = core.stationName();
        var carried = AboardEntities.pickUpFrom(level, gathered.result().blocks(), pos);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, pos, gathered.result().blocks(), gathered.result().boundingBox());
        AboardEntities.setDown(level, carried, ship == null ? pos : ship.getPlot().getCenterBlock(), 0);
        if (ship == null || ship.getMassTracker() == null || ship.getMassTracker().isInvalid()) {
            return Result.FAILED;
        }
        ship.setName(name);
        mark(ship, core);
        return Result.ASSEMBLED;
    }

    /** Writes into {@code ship} that it is a station and which heart assembled it; {@link #assemble} does, and a test's own deck. */
    public static void mark(ServerSubLevel ship, StationHeart heart) {
        CompoundTag data = ship.getUserDataTag() == null ? new CompoundTag() : ship.getUserDataTag();
        data.putBoolean(STATION_TAG, true);
        data.putUUID(HEART_TAG, heart.id());
        ship.setUserDataTag(data);
    }

    /** Whether {@code ship} was assembled as a station, by any heart. */
    public static boolean isStation(ServerSubLevel ship) {
        CompoundTag data = ship.getUserDataTag();
        return data != null && data.getBoolean(STATION_TAG);
    }

    /** The id of the heart that assembled {@code ship} into a station, or null for a ship that is no station. */
    @Nullable
    public static UUID heartOf(ServerSubLevel ship) {
        CompoundTag data = ship.getUserDataTag();
        return data != null && data.hasUUID(HEART_TAG) ? data.getUUID(HEART_TAG) : null;
    }

    /** The station's blocks go back into the world where the station is, turned to the nearest quarter turn. */
    public static Result disassemble(StationHeart core) {
        Check check = checkSetDown(core);
        if (!check.ok() || !(core.getLevel() instanceof ServerLevel level) || core.ship() == null) {
            return check.outcome();
        }
        ServerSubLevel ship = core.ship();
        int turns = StationMath.quarterTurns(ship.logicalPose().orientation());
        Rotation rotation = StationMath.blockRotation(turns);
        BlockPos anchor = core.getBlockPos();
        BlockPos target = BlockPos.containing(ship.logicalPose().transformPosition(Vec3.atCenterOf(anchor)));
        // The disassembly leaves block changes recorded as if an item had made them (RecordedChanges).
        RecordedChanges.isolated(level, () -> SimAssemblyHelper.disassembleSubLevel(level, ship, anchor, target, rotation, true));
        return Result.DISASSEMBLED;
    }

    /** Every non-air block of the ship, in its plot's coordinates. */
    public static List<BlockPos> blocksOf(ServerLevel level, ServerSubLevel ship) {
        List<BlockPos> out = new ArrayList<>();
        visitBlocks(ship, at -> out.add(at.immutable()));
        return out;
    }

    /**
     * How many blocks of the ship are not air: {@code blocksOf(level, ship).size()}, counted without the list and its position for each
     * block. The goggles of a Station Core or Anchor count their station with it every ten seconds (2026-12-01,
     * {@code station-count-walks-whole-plot}). It goes section by section through each plot chunk's box (2026-12-01,
     * {@code station-count-sections}): a section the box holds whole is counted from its palette ({@link #notAirIn}), a section the box
     * cuts is read cell by cell inside the box, straight from the section, and a section of only air is stepped over, as the walk does.
     */
    public static int countOf(ServerLevel level, ServerSubLevel ship) {
        int count = 0;
        for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
            LevelChunk chunk = holder.getChunk();
            // The holder's box is chunk-local in x and z, and y is absolute, as in visitBlocks.
            var box = holder.getBoundingBox();
            if (chunk != null && box != null) {
                count += countInBox(chunk, box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
            }
        }
        return count;
    }

    /** The cells of {@code chunk} inside the box (x and z chunk-local, y absolute) that are not air: what {@link #visitBlocks} finds there. */
    private static int countInBox(LevelChunk chunk, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        LevelChunkSection[] sections = chunk.getSections();
        boolean wholeColumn = minX == 0 && maxX == 15 && minZ == 0 && maxZ == 15;
        int count = 0;
        for (int sectionY = SectionPos.blockToSectionCoord(minY); sectionY <= SectionPos.blockToSectionCoord(maxY); sectionY++) {
            int index = chunk.getSectionIndexFromSectionY(sectionY);
            if (index < 0 || index >= sections.length || sections[index].hasOnlyAir()) {
                continue;
            }
            LevelChunkSection section = sections[index];
            int bottom = SectionPos.sectionToBlockCoord(sectionY);
            int fromY = Math.max(minY, bottom) - bottom, toY = Math.min(maxY, bottom + 15) - bottom;
            if (wholeColumn && fromY == 0 && toY == 15) {
                count += notAirIn(section);
                continue;
            }
            // Cut by the box: its cells inside, in the section's own order (x fastest), with x and z wrapped as the chunk wraps a position's.
            for (int y = fromY; y <= toY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    for (int x = minX; x <= maxX; x++) {
                        if (!section.getBlockState(x & 15, y, z & 15).isAir()) {
                            count++;
                        }
                    }
                }
            }
        }
        return count;
    }

    /**
     * The cells of a whole section that are not air, from its palette: each state it holds, with how many cells hold it (vanilla's
     * {@code PalettedContainer.count}; one step for a section of one state). The section's own count of its blocks
     * ({@code nonEmptyBlockCount}, which {@code hasOnlyAir} reads) cannot stand in for it: NeoForge counts by {@code isEmpty} (the three
     * vanilla airs) rather than {@code isAir}, and a section made from a saved chunk counts each block holding a fluid twice, an extra that
     * stays after the block goes, so it can differ from the walk.
     */
    private static int notAirIn(LevelChunkSection section) {
        int[] count = {0};
        section.getStates().count((state, cells) -> {
            if (!state.isAir()) {
                count[0] += cells;
            }
        });
        return count[0];
    }

    /**
     * Hands {@code visit} each non-air block of the ship, in its plot's coordinates: x, then y, then z through each plot chunk's box. A
     * section of the chunk that holds only air is stepped over whole, as the chunk itself reads air there, and one position is moved from
     * cell to cell: the walk read each of a sparse station's empty cells, each with a position of its own (2026-12-01,
     * {@code station-count-walks-whole-plot}). The position handed over moves on: keep {@code at.immutable()}.
     */
    private static void visitBlocks(ServerSubLevel ship, java.util.function.Consumer<BlockPos> visit) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
            LevelChunk chunk = holder.getChunk();
            // The holder's box is chunk-local in x and z (as Simulated reads it); y is absolute. A plot chunk the
            // ship spans without placing a block in it has no box.
            var box = holder.getBoundingBox();
            if (chunk == null || box == null) {
                continue;
            }
            LevelChunkSection[] sections = chunk.getSections();
            int originX = holder.getPos().getMinBlockX(), originZ = holder.getPos().getMinBlockZ();
            for (int x = box.minX(); x <= box.maxX(); x++) {
                for (int y = box.minY(); y <= box.maxY(); y++) {
                    int index = chunk.getSectionIndex(y);
                    if (index < 0 || index >= sections.length || sections[index].hasOnlyAir()) {
                        // The rest of this section's height reads as air too: on to the next section's first y.
                        y |= 15;
                        continue;
                    }
                    for (int z = box.minZ(); z <= box.maxZ(); z++) {
                        at.set(originX + x, y, originZ + z);
                        if (!chunk.getBlockState(at).isAir()) {
                            visit.accept(at);
                        }
                    }
                }
            }
        }
    }

    /** The player's message for {@code result}. */
    public static Component message(StationHeart core, Result result) {
        String key = "message.void_reclaimer.station." + result.name().toLowerCase(Locale.ROOT);
        ChatFormatting colour = result == Result.ASSEMBLED || result == Result.DISASSEMBLED ? ChatFormatting.AQUA : ChatFormatting.RED;
        return switch (result) {
            case ASSEMBLED -> Component.translatable(key, core.stationName()).withStyle(colour);
            case DISASSEMBLED -> Component.translatable(key, core.stationName()).withStyle(colour);
            case TOO_BIG -> Component.translatable(key, core.maxBlocks()).withStyle(colour);
            default -> Component.translatable(key).withStyle(colour);
        };
    }
}
