package com.voidreclaimer.body.runner;

import com.voidreclaimer.fabricator.StoredContainer;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.WorldWrites;
import com.voidreclaimer.ship.Ships;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Puts both ends of a hand-over between a body and a storage on the disk, the new holder first. A chunk is written within ten seconds of a
 * change and a player's file only every five minutes, so a crash between the two would double what was put in the storage and lose what was
 * taken out of it. With both written in the tick of the hand-over, no crash after it can do either.
 *
 * <p>A container aboard a ship is saved by Sable with the ship, which is not asked to here. The player is not written either, then, nor where
 * a chunk would not write: a player's file newer than the container's would lose what was put in. Both wait for the world's next save, and a
 * crash before it puts both back to the last one, as it does for a stack moved by hand.
 */
final class HandOver {
    private final List<StoredContainer> containers;
    private final ItemStack item;
    private final long[] before;

    private HandOver(List<StoredContainer> containers, ItemStack item) {
        this.containers = containers;
        this.item = item.copy();
        before = containers.stream().mapToLong(this::count).toArray();
    }

    /** What {@code containers} hold of {@code item} now, before some of it goes in or out. */
    static HandOver of(List<StoredContainer> containers, ItemStack item) {
        return new HandOver(containers, item);
    }

    private long count(StoredContainer container) {
        IItemHandler handler = container.handler();
        long count = 0;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack there = handler.getStackInSlot(slot);
            count += ItemStack.isSameItemSameComponents(there, item) ? there.getCount() : 0;
        }
        return count;
    }

    /**
     * Writes a trip's work at its home, the new holder of each stack first: what was {@code put} there is on the disk already ({@code written},
     * from {@link #write}), so the player follows, once for both ways, and last the containers something was {@code taken} from.
     */
    static void finish(ServerLevel level, ServerPlayer player, @Nullable HandOver put, boolean written, @Nullable HandOver taken) {
        if (put == null && taken == null || put != null && !written || taken != null && taken.aboard(level)) {
            return;
        }
        Links.saveNow(player);
        if (taken != null) {
            taken.write(level);
        }
    }

    /** Whether a container that has changed is aboard a ship, whose save is Sable's. */
    private boolean aboard(ServerLevel level) {
        for (int i = 0; i < before.length; i++) {
            if (Ships.inPlots(level, containers.get(i).at()) && count(containers.get(i)) != before[i]) {
                return true;
            }
        }
        return false;
    }

    /** Writes the chunks of the containers that have changed. Whether all of them are on the disk now; never for one aboard a ship. */
    boolean write(ServerLevel level) {
        if (aboard(level)) {
            return false;
        }
        Set<ChunkPos> chunks = new HashSet<>();
        for (int i = 0; i < before.length; i++) {
            StoredContainer container = containers.get(i);
            if (count(container) != before[i]) {
                container.cells().forEach(cell -> chunks.add(new ChunkPos(cell)));
            }
        }
        return WorldWrites.chunks(level, chunks);
    }
}
