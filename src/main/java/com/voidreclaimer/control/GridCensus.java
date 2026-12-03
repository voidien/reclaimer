package com.voidreclaimer.control;

import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * A grid's rows for the Control Panel (Grid part 1): the block entities of the ship's own blocks, read from its loaded plot chunks only
 * ({@link Ships#entitiesOf}), so nothing is loaded to list them, less those in {@code #void_reclaimer:control_panel_hidden}, in
 * {@link GridRows}' order and cap. One walk serves everyone who asks within {@link #MAX_AGE} ticks, as the wear census does
 * ({@code blockwear/WearCensus}), so a big station is walked once a second however many players and screens ask.
 */
public final class GridCensus {
    /** The oldest look an ask is given, in ticks. */
    public static final int MAX_AGE = 20;
    private static final Map<ServerSubLevel, Look> LOOKS = new WeakHashMap<>();

    private GridCensus() {}

    /** One look through a grid: when, how many block entities it walked, and the rows it lists. */
    public record Look(long tick, int seen, GridRows.Rows rows) {}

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
