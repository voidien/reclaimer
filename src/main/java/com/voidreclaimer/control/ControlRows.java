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
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Control tab's rows for one player, as {@link ControlRowsPayload} sends them: the grid the player is on ({@link Grids#of}), its rows
 * as {@link GridCensus#gather} lists them for that player (after {@code GridGatherEvent} and the cap), then the player's far screens list
 * ({@link FarScreenPlaces#checked}) as the {@link ControlRowsPayload#REMOTE} section. Every row is read the far list's way ({@link
 * FarMenus#row}), with the body's signal read once for the whole answer ({@link Signal#fromBody(ServerPlayer)}), and keeps its kind ({@link
 * GridRow#kind}; a far list row is a {@link GridRow#BLOCK} one). A place both on the grid, as a block row of ours, and on the far list is
 * listed in the grid's section only; an addon's row of its own kind at a far machine's place leaves that machine in Remote. A spectator gets no section ({@link ControlRowsPayload#EMPTY}). Names and lines
 * of state are left empty here: the rows carry them from a later PR ({@code control-rows-state}). Loads nothing: the census and the far
 * list's rows read loaded chunks only. Server thread only.
 */
public final class ControlRows {
    private ControlRows() {}

    /** {@code player}'s rows now. */
    public static ControlRowsPayload of(ServerPlayer player) {
        if (player.isSpectator()) {
            return ControlRowsPayload.EMPTY;
        }
        Signal.FromBody signal = Signal.fromBody(player);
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
                rows.add(row(FarMenus.row(player, signal, row.place(), Optional.of(row.block())), row.kind()));
            }
            Optional<String> name = gathered.grid().name().map(text -> ControlRowsPayload.cap(text, ControlRowsPayload.TITLE_CHARS));
            sections.add(new ControlRowsPayload.Section(gathered.grid().kind(), name, rows, gathered.cut()));
        }
        List<ControlRowsPayload.Row> remote = new ArrayList<>();
        for (FarScreens.Row row : FarScreenPlaces.checked(player).rows()) {
            if (!onGrid.contains(row.place())) {
                remote.add(row(FarMenus.row(player, signal, row.place(), row.kind()), GridRow.BLOCK));
            }
        }
        sections.add(new ControlRowsPayload.Section(ControlRowsPayload.REMOTE, Optional.empty(), remote, 0));
        return new ControlRowsPayload(sections);
    }

    /** {@code read} as a Control row of {@code kind}, with no name and no lines of state yet. */
    private static ControlRowsPayload.Row row(FarScreenRow read, net.minecraft.resources.ResourceLocation kind) {
        return new ControlRowsPayload.Row(read.place(), read.kind(), kind, read.distance(), read.status(), read.strength(), Optional.empty(),
                List.of());
    }
}
