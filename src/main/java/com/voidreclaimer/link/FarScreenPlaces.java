package com.voidreclaimer.link;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Fills a player's {@link FarScreens}: a {@code #void_reclaimer:far_screens} machine joins when the player places it or opens it by
 * hand, with what it is. A row leaves only when a loaded chunk shows its block gone ({@link #checked}): a break event misses explosions,
 * ships and other breakers, and a chunk that is not loaded says nothing, as with the relay list. A loaded chunk also tells what a row's
 * machine is now, for a row saved before kinds were kept or a machine swapped for another. A row aboard a ship keeps the ship's id, and
 * leaves when a loaded chunk shows another ship in its plot: Sable hands a removed ship's plot out again, and the new ship's machine at
 * the same place is not the one listed (the review of control-reach, 2026-12-03).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class FarScreenPlaces {
    private FarScreenPlaces() {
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
        FarScreens next = list.with(place, kind, level == null ? Optional.empty() : Optional.ofNullable(Ships.idAt(level, place.pos())));
        if (next == list) {
            return;
        }
        player.setData(ModAttachments.FAR_SCREENS, next);
        if (!list.has(place)) {
            Links.saveNow(player.server);
        }
    }

    /**
     * Whether the chunk at {@code pos} is fully loaded now. {@code getChunkNow} never loads a chunk or waits for one, where
     * {@code isLoaded} also counts a chunk whose ticket is up but which is still loading, and a block read there would hold the server
     * thread until it was done: on every write from afar ({@code control/ControlReach}'s listed gate reads the whole list) and every far
     * open (the review of control-rename-payload, 2026-12-06).
     */
    static boolean loadedNow(ServerLevel level, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos)
                && level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ())) != null;
    }

    /** The machine at {@code place}, in a loaded chunk: its block's id while it is one of the far screens machines. */
    private static Optional<ResourceLocation> kindAt(ServerLevel level, GlobalPos place) {
        BlockState state = level.getBlockState(place.pos());
        return state.is(ModBlocks.FAR_SCREENS) ? Optional.of(BuiltInRegistries.BLOCK.getKey(state.getBlock())) : Optional.empty();
    }

    /**
     * The player's list with every row a loaded chunk shows gone dropped, and what a loaded chunk shows there taken as its kind and ship;
     * an unloaded chunk, or a dimension not loaded, keeps its row as it is. A row aboard a ship whose plot holds another ship now is gone
     * too, its machine or not: a plot with no live ship (a removed one's, lingering) keeps its row, as an unloaded chunk does.
     */
    public static FarScreens checked(ServerPlayer player) {
        FarScreens list = player.getData(ModAttachments.FAR_SCREENS);
        FarScreens next = list;
        for (FarScreens.Row row : list.rows()) {
            GlobalPos place = row.place();
            ServerLevel level = player.server.getLevel(place.dimension());
            if (level == null || !loadedNow(level, place.pos())) {
                continue;
            }
            Optional<ResourceLocation> kind = kindAt(level, place);
            UUID ship = Ships.idAt(level, place.pos());
            boolean another = ship != null && row.ship().isPresent() && !row.ship().get().equals(ship);
            next = kind.isEmpty() || another ? next.without(place) : next.with(place, kind, Optional.ofNullable(ship));
        }
        if (next != list) {
            player.setData(ModAttachments.FAR_SCREENS, next);
        }
        return next;
    }
}
