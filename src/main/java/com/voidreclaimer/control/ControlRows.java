package com.voidreclaimer.control;

import com.voidreclaimer.api.control.GridRow;
import com.voidreclaimer.link.FarMenus;
import com.voidreclaimer.link.FarScreenPlaces;
import com.voidreclaimer.link.FarScreenRow;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.network.ControlRowsPayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * The Control tab's rows for one player, as {@link ControlRowsPayload} sends them: the grid the player is on ({@link Grids#of}), its rows
 * as {@link GridCensus#gather} lists them for that player (after {@code GridGatherEvent} and the cap), then the player's far screens list
 * ({@link FarScreenPlaces#checked}) as the {@link ControlRowsPayload#REMOTE} section. Every row is read the far list's way ({@link
 * FarMenus#row}), with the body's signal read once for the whole answer ({@link Signal#fromBody(ServerPlayer)}), and keeps its kind ({@link
 * GridRow#kind}; a far list row is a {@link GridRow#BLOCK} one). A place both on the grid, as a block row of ours, and on the far list is
 * listed in the grid's section only; an addon's row of its own kind at a far machine's place leaves that machine in Remote. A spectator gets no section ({@link ControlRowsPayload#EMPTY}). A block row
 * whose chunk is loaded carries its block's own name ({@link BlockNames#name}) and lines of state ({@link BlockReadouts#rowLines}, read
 * for that block, never a nearest scan); a {@code not_loaded} row, a row whose chunk is not loaded and an addon's row of its own kind carry
 * neither. Such a row also carries its block's stable id when its block entity already has one ({@link BlockIdentity#existing}); reading
 * the rows never gives a block one ({@code control-rows-ids}). Loads nothing: the census, the far list's rows and the state read loaded chunks only. Server thread only.
 */
public final class ControlRows {
    private ControlRows() {}

    /** {@code player}'s rows now. */
    public static ControlRowsPayload of(ServerPlayer player) {
        return player.isSpectator() ? ControlRowsPayload.EMPTY : of(player, Signal.fromBody(player));
    }

    /** {@code player}'s rows now, read with {@code signal}, the body's signal the whole ask shares ({@link GridDrones#payload} too). */
    public static ControlRowsPayload of(ServerPlayer player, Signal.FromBody signal) {
        if (player.isSpectator()) {
            return ControlRowsPayload.EMPTY;
        }
        List<ControlRowsPayload.Section> sections = new ArrayList<>();
        Set<GlobalPos> onGrid = new HashSet<>();
        Grids.GridRef grid = Grids.of(player);
        if (grid != null) {
            GridCensus.Gathered gathered = GridCensus.gather(player, grid);
            List<ControlRowsPayload.Row> rows = new ArrayList<>();
            for (GridRow row : gathered.rows()) {
                // Only a block row of ours stands for its place: an addon's row of its own kind there leaves a far machine in Remote.
                if (row.kind().equals(GridRow.BLOCK)) {
                    onGrid.add(row.place());
                }
                rows.add(row(player, FarMenus.row(player, signal, row.place(), Optional.of(row.block())), row.kind()));
            }
            Optional<String> name = gathered.grid().name().map(text -> ControlRowsPayload.cap(text, ControlRowsPayload.TITLE_CHARS));
            sections.add(new ControlRowsPayload.Section(gathered.grid().kind(), name, rows, gathered.cut()));
        }
        List<ControlRowsPayload.Row> remote = new ArrayList<>();
        for (FarScreens.Row row : FarScreenPlaces.checked(player).rows()) {
            if (!onGrid.contains(row.place())) {
                remote.add(row(player, FarMenus.row(player, signal, row.place(), row.kind()), GridRow.BLOCK));
            }
        }
        sections.add(new ControlRowsPayload.Section(ControlRowsPayload.REMOTE, Optional.empty(), remote, 0));
        return new ControlRowsPayload(sections);
    }

    /**
     * {@code read} as a Control row of {@code kind}: a {@link GridRow#BLOCK} row that is not {@code not_loaded}, in a loaded chunk, with its
     * block's name, lines of state and existing id, cut to the payload's caps; any other row with neither. Takes the chunk with {@code getChunkNow}, so
     * it loads nothing (control/CLAUDE.md).
     */
    private static ControlRowsPayload.Row row(ServerPlayer player, FarScreenRow read, ResourceLocation kind) {
        Optional<String> name = Optional.empty();
        List<String> lines = List.of();
        Optional<UUID> id = Optional.empty();
        ServerLevel level = player.server.getLevel(read.place().dimension());
        BlockPos pos = read.place().pos();
        LevelChunk chunk = level == null || !kind.equals(GridRow.BLOCK) || read.status().equals(FarScreenRow.NOT_LOADED) ? null
                : level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk != null) {
            BlockEntity blockEntity = chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK);
            String named = blockEntity == null ? null : BlockNames.name(blockEntity);
            if (named != null && !named.isEmpty()) {
                name = Optional.of(ControlRowsPayload.cap(named, ControlRowsPayload.NAME_CHARS));
            }
            if (blockEntity != null) {
                id = BlockIdentity.existing(blockEntity);
            }
            List<String> state = BlockReadouts.rowLines(level, pos);
            lines = state.stream().limit(ControlRowsPayload.MOST_LINES).map(line -> ControlRowsPayload.cap(line, ControlRowsPayload.LINE_CHARS)).toList();
        }
        return new ControlRowsPayload.Row(read.place(), read.kind(), kind, read.distance(), read.status(), read.strength(), name, lines, id);
    }
}
