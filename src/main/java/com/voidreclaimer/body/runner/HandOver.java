package com.voidreclaimer.body.runner;

import com.mojang.logging.LogUtils;
import com.voidreclaimer.fabricator.StoredContainer;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.mixin.ChunkMapSaveInvoker;
import com.voidreclaimer.mixin.ChunkStorageAccessor;
import com.voidreclaimer.ship.Ships;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.items.IItemHandler;
import org.slf4j.Logger;

/**
 * Puts both ends of a hand-over between a body and a storage on the disk, the new holder first. A chunk is written within ten seconds of a
 * change and a player's file only every five minutes, so a crash between the two would double what was put in the storage and lose what was
 * taken out of it. With both written in the tick of the hand-over, no crash after it can do either.
 *
 * <p>A container aboard a ship is saved by Sable with the ship, which is not asked to here: that hand-over stands as one made by hand does.
 */
final class HandOver {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** The longest the server waits for the chunk thread, in milliseconds: past it, the write still comes, only not before the player's file. */
    private static final long WAIT_MS = 250;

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

    /** Items went from the body to the storage: the storage is written first. */
    void put(ServerLevel level, ServerPlayer player) {
        saveChanged(level);
        Links.saveNow(player.server);
    }

    /** Items went from the storage to the body: the body is written first. */
    void taken(ServerLevel level, ServerPlayer player) {
        Links.saveNow(player.server);
        saveChanged(level);
    }

    private void saveChanged(ServerLevel level) {
        Set<ChunkPos> chunks = new HashSet<>();
        for (int i = 0; i < before.length; i++) {
            StoredContainer container = containers.get(i);
            if (!Ships.inPlots(level, container.at()) && count(container) != before[i]) {
                container.cells().forEach(cell -> chunks.add(new ChunkPos(cell)));
            }
        }
        ServerChunkCache source = level.getChunkSource();
        boolean written = false;
        for (ChunkPos pos : chunks) {
            LevelChunk chunk = source.getChunkNow(pos.x, pos.z);
            written |= chunk != null && ((ChunkMapSaveInvoker) source.chunkMap).void_reclaimer$save(chunk);
        }
        if (written) {
            waitForWrites(source);
        }
    }

    private static void waitForWrites(ServerChunkCache source) {
        try {
            ((ChunkStorageAccessor) source.chunkMap).void_reclaimer$worker().synchronize(false).get(WAIT_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException e) {
            LOGGER.warn("A Runner's hand-over was not on the disk after {} ms: {}", WAIT_MS, e.toString());
        }
    }
}
