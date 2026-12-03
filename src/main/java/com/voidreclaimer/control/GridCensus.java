package com.voidreclaimer.control;

import com.voidreclaimer.api.control.GridInfo;
import com.voidreclaimer.api.control.GridRow;
import com.voidreclaimer.api.event.GridGatherEvent;
import com.voidreclaimer.asteroid.AsteroidTugBlockEntity;
import com.voidreclaimer.asteroid.RockJoints;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.MagClampBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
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
 * {@link GridRows}' order and cap. A loose rock the ship holds, by an Asteroid Tug or a Mag Clamp of its own whose joint holds now, is listed
 * with the ship's rows (Grid part 1c, the owner's answer {@code cp-rocks}): its block entities join the ship's, read the same way, so a
 * rock that is not loaded is not listed and nothing is loaded for it ({@link #heldRocks}). One walk serves everyone who asks within {@link #MAX_AGE} ticks, as the wear census does
 * ({@code blockwear/WearCensus}), so a big station is walked once a second however many players and screens ask. {@link #gather} gives
 * one player every row the look lists, uncut, as api rows through {@link GridGatherEvent}, on a copy, so one player's listeners never
 * change the shared look, and cuts at the cap only after the listeners.
 */
public final class GridCensus {
    /** The oldest look an ask is given, in ticks. */
    public static final int MAX_AGE = 20;
    private static final Map<ServerSubLevel, Look> LOOKS = new WeakHashMap<>();

    private GridCensus() {}

    /**
     * One look through a grid: when, how many block entities it walked, the rows it lists (cut at {@link GridRows#CAP}), and every row it
     * would list without the cap, in the same order, as api rows for {@link #gather}.
     */
    public record Look(long tick, int seen, GridRows.Rows rows, List<GridRow> listed) {
        public Look {
            listed = List.copyOf(listed);
        }
    }

    /** What one player is listed for a grid: which grid, its rows after {@link GridGatherEvent}'s listeners, and how many the cap cut. */
    public record Gathered(GridInfo grid, List<GridRow> rows, int cut) {
        public Gathered {
            rows = List.copyOf(rows);
        }
    }

    /**
     * {@code grid}'s rows for {@code player}: every row of the shared look ({@link #of(Grids.GridRef)}), uncut, handed to
     * {@link GridGatherEvent} on a copy, then the list as the listeners left it, nulls dropped and cut once at {@link GridRows#CAP}, so
     * rows a listener drops make room for rows the cap would have cut, and the cut counts what is past the cap then. Server thread only.
     */
    public static Gathered gather(ServerPlayer player, Grids.GridRef grid) {
        Look look = of(grid);
        String name = grid.ship().getName();
        GridInfo info = new GridInfo(StationAssembly.isStation(grid.ship()) ? GridInfo.STATION : GridInfo.SHIP,
                name == null || name.isBlank() ? Optional.empty() : Optional.of(name), grid.level().dimension());
        List<GridRow> listed = NeoForge.EVENT_BUS.post(new GridGatherEvent(player, info, look.listed())).getRows().stream()
                .filter(Objects::nonNull).toList();
        int kept = Math.min(listed.size(), GridRows.CAP);
        return new Gathered(info, listed.subList(0, kept), listed.size() - kept);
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
        List<BlockEntity> entities = new ArrayList<>(Ships.entitiesOf(level, ship));
        for (ServerSubLevel rock : heldRocks(level, ship, entities)) {
            entities.addAll(Ships.entitiesOf(level, rock));
        }
        List<GridRows.Row> seen = new ArrayList<>(entities.size());
        Set<BlockPos> hidden = new HashSet<>();
        for (BlockEntity entity : entities) {
            GridRows.Row row = new GridRows.Row(entity.getBlockPos(), BuiltInRegistries.BLOCK.getKey(entity.getBlockState().getBlock()));
            seen.add(row);
            if (entity.getBlockState().is(ModBlocks.CONTROL_PANEL_HIDDEN)) {
                hidden.add(row.pos());
            }
        }
        List<GridRows.Row> shown = GridRows.sorted(seen, row -> hidden.contains(row.pos()));
        List<GridRow> listed = new ArrayList<>(shown.size());
        for (GridRows.Row row : shown) {
            listed.add(GridRow.block(GlobalPos.of(level.dimension(), row.pos()), row.block()));
        }
        return new Look(now, seen.size(), GridRows.cut(shown, GridRows.CAP), listed);
    }

    /**
     * The loose rocks ({@link RockJoints#isRock}) {@code ship} holds now: each named by an Asteroid Tug or a Mag Clamp among {@code
     * entities} (the ship's own block entities) whose joint holds, which it does only while both are loaded, and found among the loaded
     * ships, never loaded for this. A ship that is not a rock, held by a Mag Clamp, is not listed: the answer covers rocks only. Each rock
     * once, in the order its holders were walked.
     */
    static Set<ServerSubLevel> heldRocks(ServerLevel level, ServerSubLevel ship, List<BlockEntity> entities) {
        Set<ServerSubLevel> rocks = new LinkedHashSet<>();
        SubLevelContainer ships = null;
        for (BlockEntity entity : entities) {
            UUID held = entity instanceof AsteroidTugBlockEntity tug && tug.jointHolds() ? tug.rock()
                    : entity instanceof MagClampBlockEntity clamp && clamp.jointHolds() ? clamp.held() : null;
            if (held == null) {
                continue;
            }
            if (ships == null) {
                ships = SubLevelContainer.getContainer(level);
            }
            if (ships != null && ships.getSubLevel(held) instanceof ServerSubLevel rock && rock != ship && !rock.isRemoved() && RockJoints.isRock(rock)) {
                rocks.add(rock);
            }
        }
        return rocks;
    }
}
