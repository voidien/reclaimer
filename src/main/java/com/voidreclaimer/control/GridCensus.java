package com.voidreclaimer.control;

import com.voidreclaimer.api.control.GridInfo;
import com.voidreclaimer.api.control.GridRow;
import com.voidreclaimer.api.event.GridGatherEvent;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;

/**
 * A grid's rows for the Control Panel (Grid part 1): the block entities of the ship's own blocks, read from its loaded plot chunks only
 * ({@link Ships#entitiesOf}), so nothing is loaded to list them, less those in {@code #void_reclaimer:control_panel_hidden}, in
 * {@link GridRows}' order and cap. One walk serves everyone who asks within {@link #MAX_AGE} ticks, as the wear census does
 * ({@code blockwear/WearCensus}), so a big station is walked once a second however many players and screens ask. {@link #gather} gives
 * one player the look's rows as api rows through {@link GridGatherEvent}, on a copy, so one player's listeners never change the shared
 * look.
 */
public final class GridCensus {
    /** The oldest look an ask is given, in ticks. */
    public static final int MAX_AGE = 20;
    private static final Map<ServerSubLevel, Look> LOOKS = new WeakHashMap<>();

    private GridCensus() {}

    /** One look through a grid: when, how many block entities it walked, and the rows it lists. */
    public record Look(long tick, int seen, GridRows.Rows rows) {}

    /** What one player is listed for a grid: which grid, its rows after {@link GridGatherEvent}'s listeners, and how many the cap cut. */
    public record Gathered(GridInfo grid, List<GridRow> rows, int cut) {
        public Gathered {
            rows = List.copyOf(rows);
        }
    }

    /**
     * {@code grid}'s rows for {@code player}: the shared look ({@link #of(Grids.GridRef)}) as api rows, handed to {@link GridGatherEvent}
     * on a copy, then the list as the listeners left it, nulls dropped and cut at {@link GridRows#CAP}, what that cuts counted with the
     * look's own cut. Server thread only.
     */
    public static Gathered gather(ServerPlayer player, Grids.GridRef grid) {
        Look look = of(grid);
        ServerLevel level = grid.level();
        List<GridRow> rows = new ArrayList<>(look.rows().rows().size());
        for (GridRows.Row row : look.rows().rows()) {
            rows.add(GridRow.block(GlobalPos.of(level.dimension(), row.pos()), row.block()));
        }
        String name = grid.ship().getName();
        GridInfo info = new GridInfo(StationAssembly.isStation(grid.ship()) ? GridInfo.STATION : GridInfo.SHIP,
                name == null || name.isBlank() ? Optional.empty() : Optional.of(name), level.dimension());
        List<GridRow> listed = NeoForge.EVENT_BUS.post(new GridGatherEvent(player, info, rows)).getRows().stream().filter(Objects::nonNull)
                .toList();
        int kept = Math.min(listed.size(), GridRows.CAP);
        return new Gathered(info, listed.subList(0, kept), look.rows().cut() + listed.size() - kept);
    }

    /** {@code grid}'s look, taken now unless the last one is younger than {@link #MAX_AGE} ticks. Server thread only. */
    public static Look of(Grids.GridRef grid) {
        return of(grid.level(), grid.ship(), MAX_AGE);
    }

    /** {@code ship}'s look, taken now unless the last one is younger than {@code maxAge} ticks. Server thread only. */
    public static Look of(ServerLevel level, ServerSubLevel ship, int maxAge) {
        long now = level.getGameTime();
        Look look = LOOKS.get(ship);
        if (look == null || now - look.tick() >= maxAge || now < look.tick()) {
            look = look(level, ship, now);
            LOOKS.put(ship, look);
        }
        return look;
    }

    private static Look look(ServerLevel level, ServerSubLevel ship, long now) {
        List<BlockEntity> entities = Ships.entitiesOf(level, ship);
        List<GridRows.Row> seen = new ArrayList<>(entities.size());
        Set<BlockPos> hidden = new HashSet<>();
        for (BlockEntity entity : entities) {
            GridRows.Row row = new GridRows.Row(entity.getBlockPos(), BuiltInRegistries.BLOCK.getKey(entity.getBlockState().getBlock()));
            seen.add(row);
            if (entity.getBlockState().is(ModBlocks.CONTROL_PANEL_HIDDEN)) {
                hidden.add(row.pos());
            }
        }
        return new Look(now, seen.size(), GridRows.of(seen, row -> hidden.contains(row.pos()), GridRows.CAP));
    }
}
