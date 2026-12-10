package com.voidreclaimer.control;

import com.voidreclaimer.api.control.GridInfo;
import com.voidreclaimer.api.control.GridRow;
import com.voidreclaimer.api.event.GridGatherEvent;
import com.voidreclaimer.asteroid.AsteroidTugBlockEntity;
import com.voidreclaimer.asteroid.RockJoints;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.MagClampBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.AssemblyCells;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationHeart;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;

/**
 * A grid's rows for the Control Panel (Grid part 1): the block entities of the ship's own blocks, read from its loaded plot chunks only
 * ({@link Ships#entitiesOf}), so nothing is loaded to list them, less those in {@code #void_reclaimer:control_panel_hidden}, in {@link
 * GridRows}' order and cap. A loose rock the ship holds, by an Asteroid Tug or a Mag Clamp of its own whose joint holds now, is listed with
 * the ship's rows (Grid part 1c, the owner's answer {@code cp-rocks}): its block entities join the ship's, read the same way, so a rock
 * that is not loaded is not listed and nothing is loaded for it ({@link #heldRocks}). A whole ship that is no rock, held by a Mag Clamp of
 * the ship's own whose joint holds now (a shuttle a station's clamp holds, a wreck; never a station assembled as a ship), is listed under
 * the holder too (row {@code n1203s-grid-clamped-ship}, {@link #heldShips}): its own block entities only, read the same way, after the
 * holder's own rows and its rocks', each held ship in the order of its id, all under the one cap, so a docked ship never pushes the
 * holder's own rows past it. A ship that ship holds in turn is not followed. One walk serves everyone who asks within {@link #MAX_AGE}
 * ticks, as the wear census does ({@code blockwear/WearCensus}), so a big station is walked once a second however many players and screens
 * ask. {@link #gather} gives one player every row the look lists, uncut, as api rows through {@link GridGatherEvent}, on a copy, so one
 * player's listeners never change the shared look, and cuts at the cap only after the listeners. A ship's look is retaken at once when a
 * tug or clamp joins or lets go ({@link RockJoints#changes}), so a vessel let go leaves the list the tick it goes.
 *
 * <p>A station still standing in the world (Grid part 1b, the owner's answer {@code cp-no-ship}) has no plot: its blocks are the ones a
 * fill from its heart reaches ({@link AssemblyCells#flood}, the 18 face-and-edge neighbours, the same cells its assembly would take), at
 * most {@link StationHeart#maxBlocks()}, through loaded chunks only: a cell whose chunk is not loaded now is not solid to the fill, so the
 * fill stops there and loads nothing ({@link #worldCells}). Its block entities then go the ship's way, and the look is kept per heart for
 * {@link #MAX_AGE} ticks as a ship's is. A fill that stopped at the heart's limit goes on along the station's carriers (Grid part 2a, the
 * owner's answer {@code n1203g-cp2-joins-scope}, {@link CarrierWalk}): the blocks in {@code #void_reclaimer:grid_carriers} that touch its
 * cells on a face, the carriers those touch, at most {@link CarrierWalk#LIMIT}, through loaded chunks only, and the blocks the carriers touch
 * on a face, whose block entities join the grid. The walk also follows joins across a gap (Grid part 2b, {@link GridJoins}, the registered
 * {@code api.control.GridJoin}s: a Create chain conveyor's chains): a place a block entity on the station or the walk is joined to, if its
 * chunk is loaded now, is walked as a carrier is. A fill under its limit took every block touching the station already, so there the walk
 * finds only what joins across a gap reach. A ship's grid is its plot, which holds everything touching it, so carriers and joins change
 * nothing there.
 */
public final class GridCensus {
    /** The oldest look an ask is given, in ticks. */
    public static final int MAX_AGE = 20;
    private static final Map<ServerSubLevel, Look> LOOKS = new WeakHashMap<>();
    private static final Map<StationHeart, Look> HEART_LOOKS = new WeakHashMap<>();

    private GridCensus() {}

    /**
     * One look through a grid: when, how many block entities it walked, the rows it lists (cut at {@link GridRows#CAP}), every row it
     * would list without the cap, in the same order, as api rows for {@link #gather}, and how many blocks the fill from a world station's
     * heart reached ({@code 0} for a ship, whose block entities are read from its plot without walking its blocks), and the count of joins
     * made or dropped ({@link RockJoints#changes}) when it was taken: a ship's look lists what its tugs and clamps hold, so a join or a
     * let-go since retakes it at once, however young it is; then how many carriers a world station's walk followed past its fill
     * and the places joined across a gap it took ({@link CarrierWalk}; {@code 0} for a ship), and whether the walk
     * stopped at {@link CarrierWalk#LIMIT} with more beyond.
     */
    public record Look(long tick, int seen, GridRows.Rows rows, List<GridRow> listed, int reached, int changes, int carriers, boolean carriersCut) {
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
        String name = grid.ship() != null ? grid.ship().getName() : grid.heart().stationName();
        ResourceLocation kind = grid.ship() == null ? GridInfo.WORLD_STATION : StationAssembly.isStation(grid.ship()) ? GridInfo.STATION : GridInfo.SHIP;
        GridInfo info = new GridInfo(kind, name == null || name.isBlank() ? Optional.empty() : Optional.of(name), grid.level().dimension());
        List<GridRow> listed = NeoForge.EVENT_BUS.post(new GridGatherEvent(player, info, look.listed())).getRows().stream()
                .filter(Objects::nonNull).toList();
        int kept = Math.min(listed.size(), GridRows.CAP);
        return new Gathered(info, listed.subList(0, kept), listed.size() - kept);
    }

    /** {@code grid}'s look, taken now unless the last one is younger than {@link #MAX_AGE} ticks. Server thread only. */
    public static Look of(Grids.GridRef grid) {
        return grid.ship() != null ? of(grid.level(), grid.ship(), MAX_AGE) : of(grid.level(), grid.heart(), MAX_AGE);
    }

    /** A world-standing station's look, from its heart, taken now unless the last one is younger than {@code maxAge} ticks. Server thread only. */
    public static Look of(ServerLevel level, StationHeart heart, int maxAge) {
        long now = level.getGameTime();
        Look look = HEART_LOOKS.get(heart);
        if (look == null || now - look.tick() >= maxAge || now < look.tick()) {
            int max = heart.maxBlocks();
            Set<BlockPos> cells = worldCells(level, heart.getBlockPos(), max);
            CarrierWalk.Walk walk = carriers(level, cells);
            List<BlockEntity> entities = new ArrayList<>();
            Set<BlockPos> places = new LinkedHashSet<>(cells);
            places.addAll(walk.carriers());
            places.addAll(walk.touched());
            for (BlockPos cell : places) {
                LevelChunk chunk = level.isOutsideBuildHeight(cell) ? null
                        : level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(cell.getX()), SectionPos.blockToSectionCoord(cell.getZ()));
                BlockEntity entity = chunk == null ? null : chunk.getBlockEntity(cell);
                if (entity != null && !entity.isRemoved()) {
                    entities.add(entity);
                }
            }
            look = look(level, List.of(entities), now, cells.size(), RockJoints.changes(), walk.carriers().size(), walk.truncated());
            HEART_LOOKS.put(heart, look);
        }
        return look;
    }

    /**
     * The carriers ({@code #void_reclaimer:grid_carriers}) a world station's {@code cells} lead to, the places their block entities are joined
     * to across a gap ({@link GridJoins}), and what those touch ({@link CarrierWalk}), through loaded chunks only: a place whose chunk is not
     * loaded now ({@code getChunkNow}) carries nothing and is never joined to, and a block entity is read without being made, so the walk
     * stops at the loaded area's edge and loads nothing. Server thread only.
     */
    static CarrierWalk.Walk carriers(ServerLevel level, Set<BlockPos> cells) {
        Long2ObjectOpenHashMap<LevelChunk> chunks = new Long2ObjectOpenHashMap<>();
        java.util.function.Function<BlockPos, LevelChunk> chunkAt = at -> {
            if (level.isOutsideBuildHeight(at)) {
                return null;
            }
            int x = SectionPos.blockToSectionCoord(at.getX());
            int z = SectionPos.blockToSectionCoord(at.getZ());
            long key = ChunkPos.asLong(x, z);
            LevelChunk chunk = chunks.get(key);
            if (chunk == null && !chunks.containsKey(key)) {
                chunk = level.getChunkSource().getChunkNow(x, z);
                chunks.put(key, chunk);
            }
            return chunk;
        };
        return CarrierWalk.walk(cells, at -> {
            LevelChunk chunk = chunkAt.apply(at);
            return chunk != null && chunk.getBlockState(at).is(ModBlocks.GRID_CARRIERS);
        }, at -> {
            LevelChunk chunk = chunkAt.apply(at);
            BlockEntity entity = chunk == null ? null : chunk.getBlockEntity(at, LevelChunk.EntityCreationType.CHECK);
            if (entity == null || entity.isRemoved()) {
                return List.of();
            }
            return GridJoins.of(entity).stream().filter(joined -> chunkAt.apply(joined) != null).toList();
        }, CarrierWalk.LIMIT);
    }

    /**
     * The cells a fill from {@code heart} reaches through blocks that are not air, at most {@code max}, as {@link AssemblyCells#flood} gives
     * them: a cell in a chunk that is not loaded now ({@code getChunkNow}, which never loads or waits for one) counts as empty, so the fill
     * stops at the loaded area's edge. Server thread only.
     */
    public static Set<BlockPos> worldCells(ServerLevel level, BlockPos heart, int max) {
        Long2ObjectOpenHashMap<LevelChunk> chunks = new Long2ObjectOpenHashMap<>();
        Predicate<BlockPos> solid = at -> {
            if (level.isOutsideBuildHeight(at)) {
                return false;
            }
            int x = SectionPos.blockToSectionCoord(at.getX());
            int z = SectionPos.blockToSectionCoord(at.getZ());
            long key = ChunkPos.asLong(x, z);
            LevelChunk chunk = chunks.get(key);
            if (chunk == null && !chunks.containsKey(key)) {
                chunk = level.getChunkSource().getChunkNow(x, z);
                chunks.put(key, chunk);
            }
            if (chunk == null) {
                return false;
            }
            BlockState state = chunk.getBlockState(at);
            return !state.isAir();
        };
        return AssemblyCells.flood(heart, max, solid);
    }

    /**
     * {@code ship}'s look, taken now unless the last one is younger than {@code maxAge} ticks and no tug or clamp has joined or let go of
     * anything since ({@link RockJoints#changes}, as {@code Grids#holderOf} reads it): a rock or ship let go is off the list, and so out of
     * a write's reach ({@link ControlReach}), the tick it is let go (the review of {@code n1203s-grid-clamped-ship}). Server thread only.
     */
    public static Look of(ServerLevel level, ServerSubLevel ship, int maxAge) {
        long now = level.getGameTime();
        int changes = RockJoints.changes();
        Look look = LOOKS.get(ship);
        if (look == null || now - look.tick() >= maxAge || now < look.tick() || look.changes() != changes) {
            List<BlockEntity> own = Ships.entitiesOf(level, ship);
            List<BlockEntity> entities = new ArrayList<>(own);
            for (ServerSubLevel rock : heldRocks(level, ship, own)) {
                entities.addAll(Ships.entitiesOf(level, rock));
            }
            List<List<BlockEntity>> groups = new ArrayList<>();
            groups.add(entities);
            for (ServerSubLevel held : heldShips(level, ship, own)) {
                groups.add(Ships.entitiesOf(level, held));
            }
            look = look(level, groups, now, 0, changes, 0, false);
            LOOKS.put(ship, look);
        }
        return look;
    }

    /**
     * The look of {@code groups} of block entities: each group's rows in {@link GridRows#ORDER}, the groups one after another
     * ({@link GridRows#sortedGroups}), then cut once at the cap.
     */
    private static Look look(ServerLevel level, List<List<BlockEntity>> groups, long now, int reached, int changes, int carriers, boolean carriersCut) {
        List<List<GridRows.Row>> seenGroups = new ArrayList<>(groups.size());
        int seen = 0;
        Set<BlockPos> hidden = new HashSet<>();
        for (List<BlockEntity> entities : groups) {
            List<GridRows.Row> group = new ArrayList<>(entities.size());
            for (BlockEntity entity : entities) {
                GridRows.Row row = new GridRows.Row(entity.getBlockPos(), BuiltInRegistries.BLOCK.getKey(entity.getBlockState().getBlock()));
                group.add(row);
                if (entity.getBlockState().is(ModBlocks.CONTROL_PANEL_HIDDEN)) {
                    hidden.add(row.pos());
                }
            }
            seen += group.size();
            seenGroups.add(group);
        }
        List<GridRows.Row> shown = GridRows.sortedGroups(seenGroups, row -> hidden.contains(row.pos()));
        List<GridRow> listed = new ArrayList<>(shown.size());
        for (GridRows.Row row : shown) {
            listed.add(GridRow.block(GlobalPos.of(level.dimension(), row.pos()), row.block()));
        }
        return new Look(now, seen, GridRows.cut(shown, GridRows.CAP), listed, reached, changes, carriers, carriersCut);
    }

    /**
     * The loose rocks ({@link RockJoints#isRock}) {@code ship} holds now: each named by an Asteroid Tug or a Mag Clamp among {@code
     * entities} (the ship's own block entities) whose joint holds, which it does only while both are loaded, and found among the loaded
     * ships, never loaded for this. A ship that is not a rock, held by a Mag Clamp, is not one of these: {@link #heldShips} lists it. Each
     * rock once, in the order its holders were walked.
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

    /**
     * The ships that are no rock and no station ({@link Grids#isGridShip}, {@link StationAssembly#isStation}: a shuttle, a wreck) {@code
     * ship} holds now by a Mag Clamp among {@code entities} (the ship's own block entities) whose joint holds, which it does only while
     * both are loaded, found among the loaded ships, never loaded for this (row {@code n1203s-grid-clamped-ship}). Each once, in the order
     * of its id, so the rows of two held ships keep one order however the clamps were walked. Only the ship's own clamps are read: a ship a
     * held ship holds in turn is not listed (row {@code n1203s-grid-clamped-ship-chain}). A station assembled as a ship is never a held
     * ship (row {@code n1203s-grid-clamped-ship-direction}): a shuttle whose own clamp grips a station is given none of the station's
     * blocks, so gripping one never widens what a player may write to from afar.
     */
    static List<ServerSubLevel> heldShips(ServerLevel level, ServerSubLevel ship, List<BlockEntity> entities) {
        Set<ServerSubLevel> held = new LinkedHashSet<>();
        SubLevelContainer ships = null;
        for (BlockEntity entity : entities) {
            if (!(entity instanceof MagClampBlockEntity clamp) || !clamp.jointHolds() || clamp.held() == null) {
                continue;
            }
            if (ships == null) {
                ships = SubLevelContainer.getContainer(level);
            }
            if (ships != null && ships.getSubLevel(clamp.held()) instanceof ServerSubLevel other && other != ship && Grids.isGridShip(other)
                    && !StationAssembly.isStation(other)) {
                held.add(other);
            }
        }
        List<ServerSubLevel> ordered = new ArrayList<>(held);
        ordered.sort(Comparator.comparing(ServerSubLevel::getUniqueId));
        return ordered;
    }
}
