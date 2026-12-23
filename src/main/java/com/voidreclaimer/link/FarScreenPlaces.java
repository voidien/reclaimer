package com.voidreclaimer.link;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.BlockFinder;
import com.voidreclaimer.control.BlockIdentity;
import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.control.LoadedNow;
import com.voidreclaimer.control.SetDowns;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Fills a player's {@link FarScreens}: a {@code #void_reclaimer:far_screens} machine joins when the player places it or opens it by
 * hand, with what it is. A row leaves only when a loaded chunk shows its block gone ({@link #checked}): a break event misses explosions,
 * ships and other breakers, and a chunk that is not loaded says nothing, as with the relay list. A loaded chunk also tells what a row's
 * machine is now, for a row saved before kinds were kept or a machine swapped for another. A row aboard a ship keeps the ship's id, and
 * leaves when a loaded chunk shows another ship in its plot: Sable hands a removed ship's plot out again, and the new ship's machine at
 * the same place is not the one listed (the review of control-reach, 2026-12-03). A row also keeps its machine's stable id
 * ({@code control/BlockIdentity}, given when a loaded chunk first shows the machine) and its own name, so it follows the machine into a
 * ship's plot when a ship is assembled round it and back out when the ship is set down (far-rows-follow, the owner's answer
 * {@code cp-pin-identity}), and a list can name it while its chunk is not loaded ({@code cp-unloaded-rows}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class FarScreenPlaces {
    private FarScreenPlaces() {
    }

    /** Ticks between resolutions of a player's far rows ({@link #onPlayerTick}). */
    public static final int EVERY = 20;

    /**
     * About once a second each player's rows are {@linkplain #checked resolved}, as {@code marks/HudPins} does its pins, so a row keeps up
     * with its machine while a ship carries it: a ship assembled round a listed machine and flown off before anything read the list, or
     * set down far from where the list last saw it, would leave the row behind ({@code BlockFinder} looks within {@code REACH} of the last
     * point seen; the review of far-rows-follow). Loads nothing.
     */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % EVERY == 0
                && !player.getData(ModAttachments.FAR_SCREENS).rows().isEmpty()) {
            checked(player);
        }
    }

    /**
     * A placing of several blocks at once comes as one event that names only the first of them ({@code getPlacedBlock}, {@code getPos}),
     * and NeoForge keeps the block changes of a use that did not succeed and tells them in front of the next placing in the level: a
     * machine set straight after such a use came as "void air at a ship's plot, void air again, then the Fabricator", and got no row
     * (seen 2026-11-27 in a shuffled test order). So every block of the event is read, and only one that stands there now as a far
     * screens machine joins: a stale change, or a block of the placing that is no machine, is passed over.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (event instanceof BlockEvent.EntityMultiPlaceEvent many) {
            for (BlockSnapshot placed : many.getReplacedBlockSnapshots()) {
                // A stale change can be far off (a ship's plot): reading an unloaded place would load its chunk.
                if (placed.getLevel() != level || !loadedNow(level, placed.getPos())) {
                    continue;
                }
                BlockState now = level.getBlockState(placed.getPos());
                if (now.is(ModBlocks.FAR_SCREENS)) {
                    note(player, level, GlobalPos.of(level.dimension(), placed.getPos().immutable()), Optional.of(BuiltInRegistries.BLOCK.getKey(now.getBlock())));
                }
            }
            return;
        }
        if (event.getPlacedBlock().is(ModBlocks.FAR_SCREENS)) {
            note(player, level, GlobalPos.of(level.dimension(), event.getPos().immutable()), Optional.of(BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock())));
        }
    }

    /** A right-click that reaches the block itself: a sneaking player with something in hand uses the item instead, as vanilla does. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onUsed(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.level().getBlockState(event.getPos()).is(ModBlocks.FAR_SCREENS)) {
            return;
        }
        if (player.isSecondaryUseActive() && !(player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty())) {
            return;
        }
        note(player, GlobalPos.of(player.level().dimension(), event.getPos().immutable()));
    }

    /**
     * Adds {@code place} to the player's list, with what stands there when its chunk is loaded, and the ship it is aboard (Sable's plots
     * asked, no chunk). A new row goes to disk at once, so a crash right after keeps it; it happens once a machine.
     */
    public static void note(ServerPlayer player, GlobalPos place) {
        ServerLevel level = player.server.getLevel(place.dimension());
        if (level == null) {
            note(player, null, place, Optional.empty());
            return;
        }
        note(player, level, place, loadedNow(level, place.pos()) ? kindAt(level, place) : Optional.empty());
    }

    private static void note(ServerPlayer player, ServerLevel level, GlobalPos place, Optional<ResourceLocation> kind) {
        FarScreens list = player.getData(ModAttachments.FAR_SCREENS);
        FarScreens next = list;
        Optional<FarScreens.Row> there = list.row(place);
        if (level != null && there.isPresent()) {
            // The row here may have kept another machine, one that moved into a ship or out of one: it follows that machine first, so
            // the machine standing here now does not take its row and its id.
            next = followed(level, next, there.get());
        }
        next = next.with(place, kind, level == null ? Optional.empty() : Optional.ofNullable(Ships.idAt(level, place.pos())));
        Optional<FarScreens.Row> row = next.row(place);
        if (level != null && row.isPresent() && loadedNow(level, place.pos())) {
            next = followed(level, next, row.get());
        }
        if (next == list) {
            return;
        }
        player.setData(ModAttachments.FAR_SCREENS, next);
        if (!list.has(place)) {
            Links.saveNow(player.server);
        }
    }

    /** {@code list} with {@code row} {@linkplain #resolved resolved}: kept, moved after its machine, or dropped. */
    private static FarScreens followed(ServerLevel level, FarScreens list, FarScreens.Row row) {
        FarScreens.Row now = resolved(level, row);
        return now == null ? list.without(row.place()) : list.seen(row.place(), now);
    }

    /**
     * {@code row} as its machine is now, or null when a loaded chunk shows it gone. A row whose ship was set down since it was last read is
     * first put where that left its machine ({@link SetDowns#landed}), and stays there if that chunk is not loaded now. A row with an id is looked for first
     * ({@link BlockFinder}: at its place, else round its last world point, in the world or in a loaded ship; loaded chunks only), so it
     * follows a machine a ship took up or set down, its place, ship and last world point rewritten. Not found, the row is read at its
     * place as before ids: an unloaded chunk keeps it as it is; a loaded one with no far screens machine there, or another ship in its
     * plot, drops it; a machine there keeps it, the row taking that machine's id (a machine swapped at the place, as a row without ids
     * always did). A removed ship's lingering plot is read for its kind only, never given an id or asked for a name.
     */
    @Nullable
    private static FarScreens.Row resolved(ServerLevel level, FarScreens.Row saved) {
        FarScreens.Row row = landed(level, saved);
        BlockPos pos = row.place().pos();
        // The search reads loaded chunks only: with neither the place's chunk nor the last world point's loaded it could find nothing,
        // and a list of far rows is mostly such rows, read once a second ({@link #onPlayerTick}) and on every write from afar.
        BlockPos near = row.lastWorld().map(BlockPos::containing).orElse(pos);
        if (row.id().isPresent() && (loadedNow(level, pos) || loadedNow(level, near))) {
            Optional<BlockFinder.Found> found = BlockFinder.find(level, row.id().get(), pos, row.lastWorld().orElse(null));
            if (found.isPresent() && found.get().blockEntity().getBlockState().is(ModBlocks.FAR_SCREENS)) {
                return seen(level, found.get().blockEntity(), found.get().place(), found.get().world());
            }
        }
        if (!loadedNow(level, pos)) {
            return row;
        }
        Optional<ResourceLocation> kind = kindAt(level, row.place());
        UUID ship = Ships.idAt(level, pos);
        boolean another = ship != null && row.ship().isPresent() && !Ships.sameShipAt(level, pos, row.ship().get());
        if (kind.isEmpty() || another) {
            return null;
        }
        BlockEntity blockEntity = Ships.lingering(level, pos) ? null : LoadedNow.blockEntity(level, pos);
        if (blockEntity == null) {
            return new FarScreens.Row(row.place(), kind, Optional.ofNullable(ship).or(row::ship), row.id(), row.name(), row.lastWorld());
        }
        return seen(level, blockEntity, pos, Ships.worldCentre(level, pos));
    }

    /** The row at the place its machine was set down at since it was last read; the very row given when it was not. */
    private static FarScreens.Row landed(ServerLevel level, FarScreens.Row row) {
        BlockPos now = row.id().map(id -> SetDowns.landed(level, id, row.place().pos())).orElse(null);
        return now == null ? row : new FarScreens.Row(GlobalPos.of(level.dimension(), now), row.kind(), Optional.ofNullable(Ships.idAt(level, now)),
                row.id(), row.name(), Ships.inPlots(level, now) ? row.lastWorld() : Optional.empty());
    }

    /**
     * The row of the far screens machine {@code blockEntity}, at {@code place} (in a ship's plot when aboard), at {@code world} in the
     * world: its kind, ship, id (given now if it had none, {@link BlockIdentity#idOf}), its own name as it is now and, aboard, its world point.
     */
    private static FarScreens.Row seen(ServerLevel level, BlockEntity blockEntity, BlockPos place, @Nullable Vec3 world) {
        Optional<UUID> ship = Optional.ofNullable(Ships.idAt(level, place));
        return new FarScreens.Row(GlobalPos.of(level.dimension(), place.immutable()),
                Optional.of(BuiltInRegistries.BLOCK.getKey(blockEntity.getBlockState().getBlock())), ship, BlockIdentity.idOf(blockEntity),
                Optional.ofNullable(BlockNames.name(blockEntity)), ship.isPresent() ? Optional.ofNullable(world) : Optional.empty());
    }

    /**
     * Whether the chunk at {@code pos} is fully loaded now. {@code getChunkNow} never loads a chunk or waits for one, where
     * {@code isLoaded} also counts a chunk whose ticket is up but which is still loading, and a block read there would hold the server
     * thread until it was done: on every write from afar ({@code control/ControlReach}'s listed gate reads the whole list) and every far
     * open (the review of control-rename-payload, 2026-12-06).
     */
    static boolean loadedNow(ServerLevel level, BlockPos pos) {
        return com.voidreclaimer.control.LoadedNow.loaded(level, pos);
    }

    /** The machine at {@code place}, in a loaded chunk: its block's id while it is one of the far screens machines. */
    private static Optional<ResourceLocation> kindAt(ServerLevel level, GlobalPos place) {
        BlockState state = level.getBlockState(place.pos());
        return state.is(ModBlocks.FAR_SCREENS) ? Optional.of(BuiltInRegistries.BLOCK.getKey(state.getBlock())) : Optional.empty();
    }

    /**
     * The player's list with every row {@linkplain #resolved resolved}: a row whose machine moved into a ship or out of one follows it
     * (found by its id, loaded chunks only); a row a loaded chunk shows gone is dropped; what a loaded chunk shows is taken as its kind,
     * ship, id and name; an unloaded chunk, or a dimension not loaded, keeps its row as it is. A row aboard a ship whose plot holds another
     * ship now is gone too, its machine or not, unless its machine is found elsewhere by its id.
     */
    public static FarScreens checked(ServerPlayer player) {
        FarScreens list = player.getData(ModAttachments.FAR_SCREENS);
        FarScreens next = list;
        for (FarScreens.Row saved : list.rows()) {
            // A row an earlier one moved onto (one machine, one row) is gone from the list by now.
            Optional<FarScreens.Row> row = next.row(saved.place());
            ServerLevel level = player.server.getLevel(saved.place().dimension());
            if (row.isEmpty() || level == null) {
                continue;
            }
            next = followed(level, next, row.get());
        }
        if (next != list) {
            player.setData(ModAttachments.FAR_SCREENS, next);
        }
        return next;
    }
}
