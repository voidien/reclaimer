package com.voidreclaimer.api.event;

import com.voidreclaimer.api.control.GridInfo;
import com.voidreclaimer.api.control.GridRow;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

/**
 * A grid's rows are gathered for one player's Control Panel: on the game bus, on the server thread, after the census has listed the
 * grid's own block entities. {@link #getRows()} is this player's own copy, in the census's order: an addon adds a row (its own block, a
 * machine joined to the grid in a way the census can't see) or drops one, and the change reaches this player's answer alone, never the
 * census another player or screen is given in the same second.
 *
 * <p>The grid lists at most 256 rows (the owner's answer {@code cp-grid-cap}): rows past that, as the list stands when every listener
 * has run, are cut and counted with the census's own cut. A null in the list is left out.
 */
public class GridGatherEvent extends Event {
    private final ServerPlayer player;
    private final GridInfo grid;
    private final List<GridRow> rows;

    public GridGatherEvent(ServerPlayer player, GridInfo grid, List<GridRow> rows) {
        this.player = player;
        this.grid = grid;
        this.rows = new ArrayList<>(rows);
    }

    /** Whose Control Panel the rows are for. */
    public ServerPlayer getPlayer() {
        return player;
    }

    /** Which grid is listed. */
    public GridInfo getGrid() {
        return grid;
    }

    /** The rows listed so far, mutable: add, drop or reorder them. */
    public List<GridRow> getRows() {
        return rows;
    }
}
