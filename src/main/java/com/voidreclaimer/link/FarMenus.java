package com.voidreclaimer.link;

import com.voidreclaimer.api.link.FarScreenCheck;
import com.voidreclaimer.api.link.FarScreenHost;
import com.voidreclaimer.api.link.FarScreenMenu;
import com.voidreclaimer.control.ControlReach;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Far machine screens, the server half (`docs/design/plans.md`, "Next, far machine screens", PR 2): a machine on the player's list
 * ({@link FarScreens}), or a far-screens machine's block row of their grid (far-open-grid), opened from wherever the network reaches their body ({@link Signal#fromBody}). A menu opened so is controls only:
 * it has no player inventory slots, takes no slot clicks and moves nothing by shift-click, so no item goes to or from the body. It stays
 * open while the block is there and the network still reaches it, read once a second, and holds the machine's chunk loaded meanwhile.
 *
 * <p>A block entity opts in as a {@link FarScreenHost}, and its menu as a {@link FarScreenMenu} (in {@code api.link}, for addons too): the
 * menu reads {@link #opening} in its server constructor and {@link #read} in its client one, after its position, which the host writes
 * with {@link #write}. A menu looks its block up through itself, never through {@code player.level()}: a far machine can be in another
 * dimension.
 */
public final class FarMenus {
    /** How often an open far menu reads the network again, in ticks. */
    static final int EVERY_TICKS = 20;
    /** Holds a far machine's chunk while its screen is open: renewed every read, so it lapses on its own a few seconds after. */
    private static final TicketType<ChunkPos> SCREEN = TicketType.create("void_reclaimer_far_screen", Comparator.comparingLong(ChunkPos::toLong), 3 * EVERY_TICKS);
    /** The ticket that holds a far screen's chunks, for {@code debug far held} (debug/FarHeldReadout). */
    public static TicketType<ChunkPos> screenTicket() {
        return SCREEN;
    }

    /** Enough for the block entity to tick while its screen is open. */
    private static final int TICKET_RADIUS = 2;
    /** A chunk of a machine's Storage Link Cable run is held alone: loaded (full status) but not ticking. */
    private static final int RUN_RADIUS = 0;
    /** The place a far open is making a menu for, while {@link #open} has it made; read by the menu's server constructor. */
    private static final ThreadLocal<GlobalPos> OPENING = new ThreadLocal<>();

    private FarMenus() {}

    /** What a far menu keeps: where its machine is, and what the network last said, read once a second. On the client, nothing. */
    public static final class Check implements FarScreenCheck {
        static final Check CLIENT = new Check(null);
        @Nullable
        private final GlobalPos place;
        private long readAt = Long.MIN_VALUE;
        private boolean reached = true;

        Check(@Nullable GlobalPos place) {
            this.place = place;
        }

        /**
         * Whether the menu stays open: the block is loaded and still {@code there}, and the network reached it when last read. On the
         * client, always.
         */
        @Override
        public boolean stillValid(Player player, Predicate<BlockEntity> there) {
            if (place == null || !(player instanceof ServerPlayer server)) {
                return true;
            }
            ServerLevel level = server.server.getLevel(place.dimension());
            // A removed ship's plot lingers with its block entities in place: its blocks are nowhere in the world now, it has no world
            // place to read the network at, and Sable refuses a block update there, which a button would send (the review of 2026-11-17).
            if (level == null || !level.isLoaded(place.pos()) || Ships.lingering(level, place.pos())) {
                return false;
            }
            // The menu's own test never meets a missing block: an addon's may cast what it is handed (the review of 2026-11-17).
            BlockEntity found = level.getBlockEntity(place.pos());
            if (found == null || found.isRemoved() || !there.test(found)) {
                return false;
            }
            long now = server.server.getTickCount();
            if (now >= readAt) {
                readAt = now + EVERY_TICKS;
                reached = reaches(server, level, place.pos());
                // A plot's chunks are its ship's, loaded with it: only a place in the world is held.
                if (reached && !Ships.inPlots(level, place.pos())) {
                    hold(level, place.pos());
                }
            }
            return reached;
        }
    }

    /** In a menu's server constructor: the check for a menu being opened from afar for {@code player}, or null for one opened by hand. */
    @Nullable
    public static Check opening(Player player) {
        GlobalPos place = OPENING.get();
        return place == null || !(player instanceof ServerPlayer) ? null : new Check(place);
    }

    /** In a menu's client constructor, after its position: whether it was opened from afar. */
    @Nullable
    public static Check read(FriendlyByteBuf buffer) {
        return buffer.readBoolean() ? Check.CLIENT : null;
    }

    /** In a host's {@code writeClientSideData}, after the position: whether {@code menu} was opened from afar. */
    public static void write(AbstractContainerMenu menu, FriendlyByteBuf buffer) {
        buffer.writeBoolean(menu instanceof FarScreenMenu far && far.far() != null);
    }

    /** Whether {@code menu} was opened from afar: then it takes no slot click and moves nothing. */
    public static boolean far(AbstractContainerMenu menu) {
        return menu instanceof FarScreenMenu far && far.far() != null;
    }

    /**
     * The gates a far open passes, in order, as {@code debug far N} names them (the owner's idea n1117i-debug-far): several say only
     * "can't be opened from afar" to the player, which an addon maker could not tell apart.
     */
    public static final List<String> GATES = List.of(
            "the body is alive and not spectating",
            "the machine is on the player's list, or a block row of their grid naming a block in #void_reclaimer:far_screens",
            "its dimension is loaded, and the ship it stands on",
            "it is a block row of the ship the body is aboard, or the network reaches it from the body",
            "its block is in #void_reclaimer:far_screens, and through a grid row the one the row named",
            "its block entity is a FarScreenHost",
            "the host's farRefusal() lets it open",
            "the menu it opened read FarScreenMenu.opening",
            "that menu holds none of the body's slots");

    /** What a far open came to: why it did not open, or null when it did, and the gate of {@link #GATES} it stopped at (their count when it opened). */
    public record Opened(@Nullable Component refusal, int stoppedAt) {
        static Opened at(int gate, Component refusal) {
            return new Opened(refusal, gate);
        }

        static Opened at(int gate, String key) {
            return new Opened(Component.translatable("message.void_reclaimer.far_screen." + key), gate);
        }
    }

    /**
     * Opens the screen of the machine at {@code place} for {@code player} from wherever they are. It must be on their list or a block row of
     * their grid naming a block in the tag and standing there ({@code control/ControlReach.gridBlock}; opening it there does not put it on
     * the list), loaded or
     * loadable (a machine aboard a ship only while that ship is loaded: its chunks are the ship's), in {@code #void_reclaimer:far_screens},
     * a {@link FarScreenHost}, and reached by the network; and its menu must have read {@link #opening} and hold none of the body's slots.
     * Returns why it did not open, or null when it did.
     */
    @Nullable
    public static Component open(ServerPlayer player, GlobalPos place) {
        return attempt(player, place).refusal();
    }

    /** Whether the block {@code id} names is in {@code #void_reclaimer:far_screens}; false for an id no block has. */
    static boolean farScreenBlock(ResourceLocation id) {
        return BuiltInRegistries.BLOCK.getOptional(id).map(block -> block.defaultBlockState().is(ModBlocks.FAR_SCREENS)).orElse(false);
    }

    /** {@link #open}, saying which of {@link #GATES} it stopped at. */
    public static Opened attempt(ServerPlayer player, GlobalPos place) {
        if (player.isSpectator() || !player.isAlive()) {
            return Opened.at(0, "cannot_open");
        }
        // A block row of the player's own grid opens too, without joining the list (far-open-grid): asked only when the list has it not, and
        // only a row naming a block in the tag, so a grid row of any other block (a chest) is refused here, before anything is loaded (the
        // review of far-open-grid: a refused open after the hold below kept chunks loaded, and a client can send it every tick).
        ResourceLocation gridBlock = null;
        if (!FarScreenPlaces.checked(player).has(place)) {
            gridBlock = ControlReach.gridBlock(player, place, FarMenus::farScreenBlock);
            if (gridBlock == null) {
                return Opened.at(1, "not_listed");
            }
        }
        ServerLevel level = player.server.getLevel(place.dimension());
        BlockPos pos = place.pos();
        if (level == null) {
            return Opened.at(2, "not_loaded");
        }
        boolean plot = Ships.inPlots(level, pos);
        if (plot && (!level.isLoaded(pos) || Ships.shipAt(level, pos) == null)) {
            return Opened.at(2, "not_loaded");
        }
        // Reach first: a place in the world needs no chunk for it, and a refused open must load nothing (a client can send this again
        // and again).
        // A block of the ship the body is aboard is in reach without the network (n1211w-idea-cp-reach-aboard), as the Control tab shows it.
        if (!ControlReach.aboard(player, place, FarMenus::farScreenBlock) && !reaches(player, level, pos)) {
            return Opened.at(3, "out_of_reach");
        }
        if (!plot) {
            // Loaded now, on the server thread, and held while the screen is open.
            hold(level, pos);
            level.getChunk(pos);
        }
        BlockState state = level.getBlockState(pos);
        // Through a grid row, the block standing there must be the one the row named (a listener's row naming another block opens nothing).
        if (!state.is(ModBlocks.FAR_SCREENS) || gridBlock != null && !gridBlock.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()))) {
            return Opened.at(4, "cannot_open");
        }
        if (!(level.getBlockEntity(pos) instanceof FarScreenHost host)) {
            return Opened.at(5, "cannot_open");
        }
        Component refusal = host.farRefusal();
        if (refusal != null) {
            return Opened.at(6, refusal);
        }
        OPENING.set(place);
        try {
            player.openMenu(host);
        } finally {
            OPENING.remove();
        }
        AbstractContainerMenu menu = player.containerMenu;
        boolean readOpening = far(menu);
        // Controls only, held here for every host: a far menu that kept the body's slots (an addon's that copied its hand open) is not
        // left open (the review of 2026-11-17).
        if (readOpening && menu.slots.stream().noneMatch(slot -> slot.container == player.getInventory())) {
            return new Opened(null, GATES.size());
        }
        // A host whose menu did not read {@link #opening} opened one by hand, with the body's slots: not left open either.
        if (menu != player.inventoryMenu) {
            player.closeContainer();
        }
        return Opened.at(readOpening ? 8 : 7, "cannot_open");
    }

    /**
     * The player's list ({@link FarScreenPlaces#checked}) as the client's list shows it: each row's machine, how far, and whether the
     * network reaches it from the body now, read as {@link #open} reads it; a machine aboard a ship that is not loaded, or in a dimension
     * that is not, has no place to read it at. Nothing is loaded for it.
     */
    public static List<FarScreenRow> rows(ServerPlayer player) {
        Signal.FromBody signal = Signal.fromBody(player);
        List<FarScreenRow> rows = new ArrayList<>();
        for (FarScreens.Row row : FarScreenPlaces.checked(player).rows()) {
            rows.add(row(player, signal, row.place(), row.kind()));
        }
        return rows;
    }

    /**
     * One row of {@link #rows}: the block at {@code place}, of {@code kind} as last seen, read with {@code signal}, the body's signal read
     * once for every row of one ask ({@link Signal#fromBody(ServerPlayer)}). Public for the Control Panel's rows ({@code
     * control/ControlRows}), which read a grid's blocks the far list's way. Loads nothing.
     */
    public static FarScreenRow row(ServerPlayer player, Signal.FromBody signal, GlobalPos place, Optional<ResourceLocation> kind) {
        ServerLevel level = player.server.getLevel(place.dimension());
        BlockPos pos = place.pos();
        net.minecraft.world.phys.Vec3 at = level == null || (Ships.inPlots(level, pos) && (!level.isLoaded(pos) || Ships.lingering(level, pos))) ? null
                : Ships.worldCentre(level, pos);
        if (at == null) {
            return new FarScreenRow(place, kind, FarScreenRow.NOT_HERE, FarScreenRow.NOT_LOADED, 0f);
        }
        RelayGraph.Reading reading = signal.at(level.dimension(), at);
        double distance = level.dimension() == player.level().dimension() ? at.distanceTo(player.position()) : FarScreenRow.NOT_HERE;
        return new FarScreenRow(place, kind, distance, reading.reachable() ? FarScreenRow.READY : FarScreenRow.OUT_OF_REACH,
                (float) reading.strength());
    }

    /**
     * Whether the network reaches the block at {@code pos} from {@code player}'s body: aboard a ship, where the ship has it now. Public for
     * the Control Panel's writes from afar ({@code control/ControlReach}), which share the far list's reach.
     */
    public static boolean reaches(ServerPlayer player, ServerLevel level, BlockPos pos) {
        net.minecraft.world.phys.Vec3 at = Ships.worldCentre(level, pos);
        return at != null && Signal.fromBody(player, level.dimension(), at).reachable();
    }

    /**
     * Holds the machine's chunks, and those of the Storage Link Cable run it reads from: a run may be {@code fabricator.cableBlocks}
     * long, past the machine's own chunks, and its walk stops at a chunk that is not loaded, so a container at the far end was not
     * counted from afar (known issue, 2026-11-17). For a machine that reads a run (a Fabricator or a Blueprint Printer), each chunk a
     * cable of the run, or a block beside one, stands in is held too: loaded, never ticking (the run's machines do not start working
     * while the screen is open, the reviewer's finding of 2026-11-28). The next chunk along is beside the last cable found, so each read
     * (every {@link #EVERY_TICKS}) finds the run a chunk further, until it has all of it: about two seconds for 64 cables, and half a
     * minute for the most a run may have, 512. Every ticket lapses on its own once the screen closes, as the machine's does.
     */
    private static void hold(ServerLevel level, BlockPos pos) {
        ChunkPos chunk = new ChunkPos(pos);
        level.getChunkSource().addRegionTicket(SCREEN, chunk, TICKET_RADIUS, chunk);
        // Asked of a loaded machine only, so a hold at an open loads nothing more than it did.
        if (!level.isLoaded(pos) || !com.voidreclaimer.fabricator.StorageLinks.readsRuns(level.getBlockState(pos))) {
            return;
        }
        java.util.Set<Long> held = new java.util.HashSet<>();
        for (BlockPos cable : com.voidreclaimer.fabricator.StorageLinks.cablesAt(level, pos).cables()) {
            holdRun(level, chunk, cable, held);
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                holdRun(level, chunk, cable.relative(side), held);
            }
        }
    }

    /** Holds the chunk of {@code at}, loaded and not ticking, unless the machine's own ticket already loads it. */
    private static void holdRun(ServerLevel level, ChunkPos machine, BlockPos at, java.util.Set<Long> held) {
        ChunkPos chunk = new ChunkPos(at);
        if (machine.getChessboardDistance(chunk) > TICKET_RADIUS && held.add(chunk.toLong())) {
            level.getChunkSource().addRegionTicket(SCREEN, chunk, RUN_RADIUS, chunk);
        }
    }
}
