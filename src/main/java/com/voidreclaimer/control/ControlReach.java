package com.voidreclaimer.control;

import com.voidreclaimer.api.control.GridRow;
import com.voidreclaimer.link.FarMenus;
import com.voidreclaimer.link.FarScreenPlaces;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.ship.Ships;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * The Control Panel's reach check: the one gate list every write from afar (a rename, a setting, a pin) passes before it acts, so each
 * write asks the same things in the same order, as a far open does ({@link FarMenus#GATES}). The place must not be a removed ship's lingering
 * plot, must be loaded and stay unloaded if it is not (a write never loads a chunk: a client can send one again and again), still hold the
 * block the row named (with its block entity), be on the player's grid ({@link Grids}, {@link GridCensus#gather}), far screens list
 * ({@link FarScreenPlaces#checked}) or a far grid one of the player's relays reaches ({@link RelayGrids}, Grid part 4: the listed gate
 * lets a block aboard a loaded ship not the player's own by while a lit relay stands aboard a ship, and the network gate's one read checks the answer lists it), and be reached by the network from the body ({@link FarMenus#reaches}), read once a write and last, after
 * every cheaper gate; a block of the ship the player is aboard ({@link #aboard}) is in reach without that read (row
 * {@code n1211w-idea-cp-reach-aboard}). No owner check here (a Backup Core's rename adds its owner's, {@code network/RenameBlockPayload}): anyone the block is listed for, and in reach, may write to it, a LAN guest included (the owner's
 * answer {@code cp-who-writes}). A refusal names the gate it stopped at, so a test, a debug command or an addon maker can tell apart the
 * gates that say the same words to the player. Server thread only, and refused loudly off it: a payload handled on the network thread
 * would read no block entity there and be refused as "gone" with nothing to say why.
 *
 * <p>A grid row lets a write through only as the census's own kind ({@link GridRow#BLOCK}) naming the same block: an addon's row of its
 * own kind from {@link com.voidreclaimer.api.event.GridGatherEvent} is shown, never written to through it, and a row up to a census old
 * that named another block at the place (a chest swapped for a block the grid hides) lets nothing through (the review of control-reach,
 * 2026-12-03).
 */
public final class ControlReach {
    /** The gates a write from afar passes, in order: {@link Reached#stoppedAt} is an index into this list, its size when it was reached. */
    public static final List<String> GATES = List.of(
            "the body is alive and not spectating",
            "the block's dimension is loaded",
            "it is not in a removed ship's lingering plot",
            "its chunk is loaded (aboard a ship, the ship's), never loaded for this",
            "the block there is the one the row named, with its block entity",
            "it is on the player's grid, far screens list or a far grid a relay reaches",
            "it is on the ship the body is aboard, or the network reaches it from the body, read once");
    public static final int ALIVE = 0;
    public static final int DIMENSION = 1;
    public static final int LINGERING = 2;
    public static final int CHUNK = 3;
    public static final int SAME = 4;
    public static final int LISTED = 5;
    public static final int NETWORK = 6;
    /** The last part of each gate's refusal key, under {@code message.void_reclaimer.control.}, in {@link #GATES}' order. */
    static final List<String> KEYS = List.of("out_of_reach", "not_loaded", "not_loaded", "not_loaded", "gone", "not_listed", "out_of_reach");

    private ControlReach() {}

    /** What one write's check came to: the gate it stopped at ({@link #GATES}' size when reached), and, when reached, the block it may write. */
    public record Reached(int stoppedAt, @Nullable Component refusal, @Nullable ServerLevel level, @Nullable BlockEntity block) {
        /** Whether the write may act: every gate passed. */
        public boolean reached() {
            return refusal == null;
        }

        /** The gate it stopped at, in {@link #GATES}' words, or "reached". */
        public String gate() {
            return stoppedAt < GATES.size() ? GATES.get(stoppedAt) : "reached";
        }
    }

    /** What each gate reads, one method a gate, so the order can be tested with no game ({@code ControlReachTest}). */
    interface Asks {
        boolean alive();

        boolean dimensionLoaded();

        boolean lingering();

        boolean chunkLoaded();

        boolean same();

        boolean listed();

        boolean reaches();
    }

    /** The gate of {@link #GATES} {@code asks} stops at, asking each in order and none after the first that fails; their count when all pass. */
    static int walk(Asks asks) {
        if (!asks.alive()) {
            return ALIVE;
        }
        if (!asks.dimensionLoaded()) {
            return DIMENSION;
        }
        if (asks.lingering()) {
            return LINGERING;
        }
        if (!asks.chunkLoaded()) {
            return CHUNK;
        }
        if (!asks.same()) {
            return SAME;
        }
        if (!asks.listed()) {
            return LISTED;
        }
        if (!asks.reaches()) {
            return NETWORK;
        }
        return GATES.size();
    }

    /** The refusal key of {@code gate}. */
    static String key(int gate) {
        return "message.void_reclaimer.control." + KEYS.get(gate);
    }

    /**
     * Whether {@code player} may write from afar to the block at {@code place}, which their row named as {@code block} (its block id): every
     * gate of {@link #GATES}, in order. Loads nothing, and reads the network once, only when every other gate passed. Server thread only.
     */
    public static Reached check(ServerPlayer player, GlobalPos place, ResourceLocation block) {
        if (!player.server.isSameThread()) {
            throw new IllegalStateException("ControlReach.check off the server thread: a write from afar is checked on the server thread only");
        }
        Place at = new Place(player, place, block);
        int gate = walk(at);
        if (gate < GATES.size()) {
            return new Reached(gate, Component.translatable(key(gate)), null, null);
        }
        return new Reached(gate, null, at.level, at.found);
    }

    /**
     * Whether a row of the census's own kind ({@link GridRow#BLOCK}) at {@code place}, naming {@code block}, is among the rows
     * {@code player}'s grid lists, after {@link com.voidreclaimer.api.event.GridGatherEvent}'s listeners and the cap: a write's listed gate.
     * An addon's row of its own kind lets nothing through: it is shown, never written to or opened through. Loads nothing. Server thread only.
     */
    public static boolean onGrid(ServerPlayer player, GlobalPos place, ResourceLocation block) {
        return gridBlock(player, place, block::equals) != null;
    }

    /**
     * The block id of the first row of the census's own kind at {@code place} among the rows {@code player}'s grid lists (as {@link #onGrid}
     * reads them) whose block {@code names} takes, or null when there is none. Asked by a far open ({@code link/FarMenus.attempt},
     * far-open-grid) with the blocks in {@code #void_reclaimer:far_screens}, so a grid row of any other block stops before the open loads
     * anything, and the open then checks that the block standing there is the one the row named. Loads nothing. Server thread only.
     */
    @Nullable
    public static ResourceLocation gridBlock(ServerPlayer player, GlobalPos place, Predicate<ResourceLocation> names) {
        return gridBlock(player, Grids.of(player), place, names);
    }

    /**
     * Whether {@code place} is a row of the census's own kind, naming a block {@code names} takes, on the grid {@code player} is in
     * ({@link Grids#of}: the ship they are on, held in or on a rock it holds, or the world station whose heart stands within its range of
     * them): in reach without the network, as the body is there (rows {@code n1211w-idea-cp-reach-aboard} and, for a station's grid,
     * {@code n1212b-q-station-reach}, the owner's answer of 2026-12-12). The Control tab shows such a row in reach
     * ({@link com.voidreclaimer.link.FarScreenRow#aboard}), and a far open of one passes its reach gate. Loads nothing. Server thread only.
     */
    public static boolean aboard(ServerPlayer player, GlobalPos place, Predicate<ResourceLocation> names) {
        Grids.GridRef grid = Grids.of(player);
        return grid != null && gridBlock(player, grid, place, names) != null;
    }

    @Nullable
    private static ResourceLocation gridBlock(ServerPlayer player, @Nullable Grids.GridRef grid, GlobalPos place, Predicate<ResourceLocation> names) {
        if (grid == null) {
            return null;
        }
        for (GridRow row : GridCensus.gather(player, grid).rows()) {
            if (row.kind().equals(GridRow.BLOCK) && row.place().equals(place) && names.test(row.block())) {
                return row.block();
            }
        }
        return null;
    }

    /** The gates' reads for one write, keeping the level and block entity they found. */
    private static final class Place implements Asks {
        private final ServerPlayer player;
        private final GlobalPos place;
        private final BlockPos pos;
        private final ResourceLocation block;
        @Nullable
        private ServerLevel level;
        @Nullable
        private LevelChunk chunk;
        @Nullable
        private BlockEntity found;
        /** Whether the listed gate passed only as a far grid's row may (Grid part 4): the network gate then checks it is one. */
        private boolean viaRelay;
        /** Whether the listed gate found it on the ship the player is aboard ({@link ControlReach#aboard}): the network gate then passes. */
        private boolean aboard;

        Place(ServerPlayer player, GlobalPos place, ResourceLocation block) {
            this.player = player;
            this.place = place;
            this.pos = place.pos();
            this.block = block;
        }

        @Override
        public boolean alive() {
            return player.isAlive() && !player.isSpectator();
        }

        @Override
        public boolean dimensionLoaded() {
            level = player.server.getLevel(place.dimension());
            return level != null;
        }

        /**
         * A removed ship's plot: Sable's plots are asked, no chunk. Its chunks can stay loaded a while with their block entities in place, but
         * its blocks are nowhere, and Sable refuses a change there.
         */
        @Override
        public boolean lingering() {
            return Ships.lingering(level, pos);
        }

        /**
         * {@code getChunkNow} gives a chunk only once it is fully loaded, and never loads or waits for one, as the grid census reads its
         * cells ({@link GridCensus#worldCells}): {@code isLoaded} would also pass a chunk whose ticket is up but which is still loading, and
         * the block reads after it would hold the server thread until it was done. The chunk is kept for the block gate's reads.
         */
        @Override
        public boolean chunkLoaded() {
            if (level.isOutsideBuildHeight(pos)) {
                return false;
            }
            chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
            return chunk != null;
        }

        /** Read from the chunk the chunk gate found, never through the level, which could wait for a chunk. */
        @Override
        public boolean same() {
            if (!BuiltInRegistries.BLOCK.getKey(chunk.getBlockState(pos).getBlock()).equals(block)) {
                return false;
            }
            BlockEntity entity = chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.IMMEDIATE);
            if (entity == null || entity.isRemoved()) {
                return false;
            }
            found = entity;
            return true;
        }

        /**
         * On the far screens list (cheap; {@link FarScreenPlaces#checked} drops a row whose block is gone or whose plot another ship took),
         * else among the rows the player's grid lists them, after {@link com.voidreclaimer.api.event.GridGatherEvent}'s listeners and the
         * cap: a {@link GridRow#BLOCK} row at the place naming this very block, so an addon's row of another kind, or a census row that
         * named the block swapped out since, lets nothing through.
         */
        @Override
        public boolean listed() {
            boolean far = FarScreenPlaces.checked(player).has(place);
            Grids.GridRef grid = Grids.of(player);
            // On the far list too, the census is asked, to learn whether the grid the player is in (aboard a ship or at a station) has it.
            if (grid != null && gridBlock(player, grid, place, block::equals) != null) {
                aboard = true;
                return true;
            }
            if (far) {
                return true;
            }
            viaRelay = RelayGrids.mayList(player, level, pos);
            return viaRelay;
        }

        /**
         * The network's reach of the block, read once ({@link Signal#fromBody(ServerPlayer)}); for a block let past the listed gate only as
         * a far grid's row may be, that same read also finds the far grids the answer lists ({@link RelayGrids#lists}: its relay reached,
         * within the grids' and rows' caps), and the block must be on one.
         */
        @Override
        public boolean reaches() {
            if (aboard) {
                return true;
            }
            if (!viaRelay) {
                return FarMenus.reaches(player, level, pos);
            }
            Vec3 at = Ships.worldCentre(level, pos);
            if (at == null) {
                return false;
            }
            Signal.FromBody signal = Signal.fromBody(player);
            return signal.at(level.dimension(), at).reachable() && RelayGrids.lists(player, signal, place, block);
        }
    }
}
