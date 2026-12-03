package com.voidreclaimer.control;

import com.voidreclaimer.asteroid.AsteroidTugBlockEntity;
import com.voidreclaimer.asteroid.RockJoints;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.MagClampBlockEntity;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * A grid's rows for the Control Panel (Grid part 1): the block entities of the ship's own blocks, read from its loaded plot chunks only
 * ({@link Ships#entitiesOf}), so nothing is loaded to list them, less those in {@code #void_reclaimer:control_panel_hidden}, in
 * {@link GridRows}' order and cap. A loose rock the ship holds, by an Asteroid Tug or a Mag Clamp of its own whose joint holds now, is listed
 * with the ship's rows (Grid part 1c, the owner's answer {@code cp-rocks}): its block entities join the ship's, read the same way, so a
 * rock that is not loaded is not listed and nothing is loaded for it ({@link #heldRocks}). One walk serves everyone who asks within {@link #MAX_AGE} ticks, as the wear census does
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
        return new Look(now, seen.size(), GridRows.of(seen, row -> hidden.contains(row.pos()), GridRows.CAP));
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
