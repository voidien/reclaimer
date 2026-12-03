package com.voidreclaimer.control;

import com.voidreclaimer.link.FarMenus;
import com.voidreclaimer.link.FarScreenPlaces;
import com.voidreclaimer.ship.Ships;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The Control Panel's reach check: the one gate list every write from afar (a rename, a setting, a pin) passes before it acts, so each
 * write asks the same things in the same order, as a far open does ({@link FarMenus#GATES}). The place must not be a removed ship's lingering
 * plot, must be loaded and stay unloaded if it is not (a write never loads a chunk: a client can send one again and again), still hold the
 * block the row named (with its block entity), be on the player's grid ({@link Grids}, {@link GridCensus#gather}) or far screens list
 * ({@link FarScreenPlaces#checked}), and be reached by the network from the body ({@link FarMenus#reaches}), read once a write and last, after
 * every cheaper gate. No owner check: anyone the block is listed for, and in reach, may write to it, a LAN guest included (the owner's
 * answer {@code cp-who-writes}). A refusal names the gate it stopped at, so a test, a debug command or an addon maker can tell apart the
 * gates that say the same words to the player. Server thread only.
 */
public final class ControlReach {
    /** The gates a write from afar passes, in order: {@link Reached#stoppedAt} is an index into this list, its size when it was reached. */
    public static final List<String> GATES = List.of(
            "the body is alive and not spectating",
            "the block's dimension is loaded",
            "it is not in a removed ship's lingering plot",
            "its chunk is loaded (aboard a ship, the ship's), never loaded for this",
            "the block there is the one the row named, with its block entity",
            "it is on the player's grid or far screens list",
            "the network reaches it from the body, read once");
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
        Place at = new Place(player, place, block);
        int gate = walk(at);
        if (gate < GATES.size()) {
            return new Reached(gate, Component.translatable(key(gate)), null, null);
        }
        return new Reached(gate, null, at.level, at.found);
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
        private BlockEntity found;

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

        /** {@code isLoaded} only asks the chunk map: a chunk that is not loaded stays so. */
        @Override
        public boolean chunkLoaded() {
            return level.isLoaded(pos);
        }

        @Override
        public boolean same() {
            if (!BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).equals(block)) {
                return false;
            }
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity == null || entity.isRemoved()) {
                return false;
            }
            found = entity;
            return true;
        }

        /**
         * On the far screens list (cheap), else among the rows the player's grid lists them, after
         * {@link com.voidreclaimer.api.event.GridGatherEvent}'s listeners and the cap.
         */
        @Override
        public boolean listed() {
            if (FarScreenPlaces.checked(player).has(place)) {
                return true;
            }
            Grids.GridRef grid = Grids.of(player);
            return grid != null && GridCensus.gather(player, grid).rows().stream().anyMatch(row -> row.place().equals(place));
        }

        @Override
        public boolean reaches() {
            return FarMenus.reaches(player, level, pos);
        }
    }
}
