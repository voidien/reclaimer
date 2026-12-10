package com.voidreclaimer.api.event;

import com.voidreclaimer.api.control.GridInfo;
import com.voidreclaimer.api.control.GridRow;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

/**
 * A grid's rows are gathered for one player's Control Panel: on the game bus, on the server thread, after the census has listed the
 * grid's own block entities. {@link #getRows()} is this player's own copy of every row the census lists, before the grid's cap, in the
 * census's order: an addon adds a row (its own block, a
 * machine joined to the grid in a way the census can't see) or drops one, and the change reaches this player's answer alone, never the
 * census another player or screen is given in the same second.
 *
 * <p>The grid lists at most 256 rows (the owner's answer {@code cp-grid-cap}), cut once, after every listener has run: rows past 256 as
 * the list stands then are cut and counted, so a row a listener drops makes room for one the cap would have cut, and a listener sees and
 * may drop rows past 256 too. A null in the list is left out.
 *
 * <p>A ship grid's rows are not only its own blocks': they include the block entities of the loose rocks it holds (by an Asteroid Tug or
 * a Mag Clamp) and of the whole ships its Mag Clamps hold (one step, never a station assembled as a ship, loaded ones only), in groups:
 * the ship's own rows and its rocks' first, then each held ship's rows, the held ships by id. A row does not say which vessel it is on,
 * so a listener that counts a grid's own machines should not take every row as {@link #getGrid()}'s.
 *
 * <p>A row is not only shown. A row of the census's own kind ({@link GridRow#BLOCK}) is a key: a Control Panel write from afar (a rename, a
 * setting, a pin) goes through it when it names the very block standing at its place, and a far screen opens through it when it names a
 * block in {@code #void_reclaimer:far_screens} that stands at its place, without the place joining the player's far screens list. So a
 * listener that adds such a row makes that block a target of the player's writes and, for a far-screens machine, of their far opens. An
 * addon's row of its own kind is shown, never written to or opened through. The event fires for every such check too, not only when the
 * Control tab asks, so a listener should not count its calls as the tab's.
 *
 * <p>It fires for far grids too (Grid part 4, {@code control/RelayGrids}): for each of the at most 8 ships the player's relays reach, once
 * an answer and once a write to a block on one (a write runs the whole answer's plan). {@link #getGrid()} does not tell a far grid from the
 * player's own. A far grid keeps at most 64 rows: the 256 cap cuts first, after the listeners, then the far grid's 64. A listener's
 * {@link GridRow#BLOCK} row on a far grid is a write key as on the player's own (the far grid's screens are not opened through it).
 */
public class GridGatherEvent extends Event {
    private final ServerPlayer player;
    private final GridInfo grid;
    private final List<GridRow> rows;

    public GridGatherEvent(ServerPlayer player, GridInfo grid, List<GridRow> rows) {
        this.player = Objects.requireNonNull(player, "player");
        this.grid = Objects.requireNonNull(grid, "grid");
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
