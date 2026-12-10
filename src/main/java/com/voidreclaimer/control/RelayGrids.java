package com.voidreclaimer.control;

import com.voidreclaimer.api.control.GridRow;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.registry.ModAttachments;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * Grid part 4: the grids your relays reach, listed below your own (the owner's answer {@code cp-relay-grids}: the ships of reached, lit
 * relays; at most {@link #MOST_GRIDS} far grids of {@link #MOST_ROWS} rows each). Every level's relay list ({@link Relays#of}) is read:
 * a lit relay aboard a ship whose place the body's signal reaches ({@link Signal#fromBody(ServerPlayer)}, gathered once for the whole
 * answer by the caller) names that ship; each ship once, by its strongest relay, the strongest first, then by ship id, at most
 * {@link #MOST_GRIDS}. A ship that is loaded and can be a grid ({@link Grids#isGridShip}) is listed by the player's own gather
 * ({@link GridCensus#gather}, the look a census old, after {@code GridGatherEvent}), so it lists only what its loaded chunks hold; one that
 * is not loaded is a header alone, named by its relay's place (the relay list keeps no ship name), and nothing is loaded for it. The
 * player's own grid's ship is never a relay grid. Server thread only, as the census is.
 */
public final class RelayGrids {
    /** The most far grids one answer lists. */
    public static final int MOST_GRIDS = 8;
    /** The most rows one far grid lists. */
    public static final int MOST_ROWS = 64;

    private RelayGrids() {}

    /**
     * A reached lit relay aboard a ship: its level, its row and how strong the body's signal is at its place.
     */
    public record Reached(ResourceKey<Level> dimension, RelayList.Entry relay, double strength) {
        public UUID ship() {
            return relay.ship().orElseThrow();
        }
    }

    /**
     * One far grid: the relay that reaches it, the ship's grid as the player is listed it when the ship is loaded ({@code null} when it
     * is not), and the name its header carries: the ship's own, else its relay's place.
     */
    public record Grid(Reached via, @Nullable GridCensus.Gathered gathered, String name) {
        public boolean loaded() {
            return gathered != null;
        }
    }

    /** One far grid's rows as listed: the rows kept, after those listed above it and the caps, and how many were cut. */
    public record Listed(Grid grid, List<GridRow> rows, int cut) {
        public Listed {
            rows = List.copyOf(rows);
        }
    }

    /**
     * Every lit relay aboard a ship that {@code signal} reaches, in every level, each ship once by its strongest relay, the strongest
     * first, then by ship id, at most {@link #MOST_GRIDS}, less the ship {@code skip} (the player's own grid's). Reads the saved lists
     * only: loads nothing.
     */
    public static List<Reached> reached(ServerPlayer player, Signal.FromBody signal, @Nullable UUID skip) {
        List<Reached> reached = new ArrayList<>();
        for (ServerLevel level : player.server.getAllLevels()) {
            if (!level.hasData(ModAttachments.RELAYS)) {
                continue;
            }
            for (RelayList.Entry entry : Relays.of(level).relays()) {
                if (!entry.lit() || entry.ship().isEmpty() || entry.ship().get().equals(skip)) {
                    continue;
                }
                var reading = signal.at(level.dimension(), entry.position());
                if (reading.reachable()) {
                    reached.add(new Reached(level.dimension(), entry, reading.strength()));
                }
            }
        }
        return strongest(reached, Reached::ship, Reached::strength, MOST_GRIDS);
    }

    /**
     * {@code all}, each ship once by its strongest member, the strongest first, then by ship id, at most {@code most}. Pure: the unit
     * test reads it.
     */
    static <T> List<T> strongest(List<T> all, Function<T, UUID> ship, ToDoubleFunction<T> strength, int most) {
        Map<UUID, T> best = new LinkedHashMap<>();
        for (T one : all) {
            best.merge(ship.apply(one), one, (old, now) -> strength.applyAsDouble(now) > strength.applyAsDouble(old) ? now : old);
        }
        List<T> ordered = new ArrayList<>(best.values());
        ordered.sort(Comparator.<T>comparingDouble(strength).reversed().thenComparing(ship));
        return ordered.size() > most ? List.copyOf(ordered.subList(0, most)) : ordered;
    }

    /** The far grids {@code reached} names: a loaded ship's as {@code player} is listed it, an unloaded one's header alone. */
    public static List<Grid> grids(ServerPlayer player, List<Reached> reached) {
        List<Grid> grids = new ArrayList<>(reached.size());
        for (Reached via : reached) {
            ServerLevel level = player.server.getLevel(via.dimension());
            SubLevelContainer ships = level == null ? null : SubLevelContainer.getContainer(level);
            GridCensus.Gathered gathered = null;
            if (ships != null && ships.getSubLevel(via.ship()) instanceof ServerSubLevel ship && Grids.isGridShip(ship)) {
                gathered = GridCensus.gather(player, new Grids.GridRef(level, ship));
            }
            String name = gathered == null ? null : gathered.grid().name().orElse(null);
            grids.add(new Grid(via, gathered, name == null ? place(via.relay()) : name));
        }
        return grids;
    }

    /** A relay's place as a header names a ship it cannot read: its block in the world, {@code "x, y, z"}. */
    public static String place(RelayList.Entry relay) {
        BlockPos at = BlockPos.containing(relay.position());
        return String.format(Locale.ROOT, "%d, %d, %d", at.getX(), at.getY(), at.getZ());
    }

    /**
     * {@code grids}' rows as an answer lists them: in order, each grid's rows less those whose place is in {@code listed} (the rows above
     * it: the player's own grid and the far grids before), at most {@link #MOST_ROWS} a grid and {@code budget} for them all (what the
     * answer's {@code MOST_ROWS} leaves after the player's own grid and far screens list); the places kept join {@code listed}.
     */
    public static List<Listed> listed(List<Grid> grids, Set<GlobalPos> listed, int budget) {
        List<Listed> out = new ArrayList<>(grids.size());
        int left = Math.max(0, budget);
        for (Grid grid : grids) {
            if (grid.gathered() == null) {
                out.add(new Listed(grid, List.of(), 0));
                continue;
            }
            List<GridRow> fresh = grid.gathered().rows().stream().filter(row -> !listed.contains(row.place())).toList();
            int kept = kept(fresh.size(), left);
            List<GridRow> rows = fresh.subList(0, kept);
            rows.forEach(row -> listed.add(row.place()));
            left -= kept;
            out.add(new Listed(grid, rows, grid.gathered().cut() + fresh.size() - kept));
        }
        return out;
    }

    /** How many of a far grid's {@code rows} it lists with {@code left} of the answer's rows still free: at most {@link #MOST_ROWS}. */
    static int kept(int rows, int left) {
        return Math.max(0, Math.min(Math.min(rows, MOST_ROWS), left));
    }

    /**
     * Whether the block at {@code place} could be on a far grid: aboard a loaded ship that is not {@code player}'s own grid's, while a lit
     * relay stands aboard some ship in some level. A write's cheap listed gate for a far grid ({@link ControlReach}), before the network is
     * read; {@link #lists} decides, in the network gate. Not the block's own ship's relay: a far grid lists its relay ship's whole gather,
     * the ships its Mag Clamps hold, the rocks it tows and a listener's rows too (the review of grid-relays, M1). Loads nothing.
     */
    public static boolean mayList(ServerPlayer player, ServerLevel level, BlockPos place) {
        ServerSubLevel ship = com.voidreclaimer.ship.Ships.shipAt(level, place);
        if (ship == null) {
            return false;
        }
        Grids.GridRef own = Grids.of(player);
        if (own != null && own.ship() == ship) {
            return false;
        }
        return anyLitAboard(player);
    }

    /** Whether any level's relay list holds a lit relay aboard a ship: with none, no far grid is listed. */
    private static boolean anyLitAboard(ServerPlayer player) {
        for (ServerLevel any : player.server.getAllLevels()) {
            if (any.hasData(ModAttachments.RELAYS) && Relays.of(any).relays().stream().anyMatch(entry -> entry.lit() && entry.ship().isPresent())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether a far grid lists a row of the census's own kind ({@link GridRow#BLOCK}) at {@code place} naming {@code block}, as {@code
     * player}'s answer would, read with {@code signal}: a write's last gate, beside the network's reach of the block itself.
     */
    public static boolean lists(ServerPlayer player, Signal.FromBody signal, GlobalPos place, ResourceLocation block) {
        for (Listed far : ControlRows.relayRows(player, signal)) {
            for (GridRow row : far.rows()) {
                if (row.kind().equals(GridRow.BLOCK) && row.place().equals(place) && row.block().equals(block)) {
                    return true;
                }
            }
        }
        return false;
    }
}
