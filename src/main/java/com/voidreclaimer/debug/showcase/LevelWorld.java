package com.voidreclaimer.debug.showcase;

import java.util.Comparator;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/** The build queue's world: a server's levels, holding chunks with a ticket that runs out on its own, as a probe in flight does. */
final class LevelWorld implements BuildQueue.World {
    /** Runs out 100 ticks after it was last set; the queue sets it again every 20 while a job runs. */
    static final TicketType<ChunkPos> TICKET = TicketType.create("void_reclaimer_showcase", Comparator.comparingLong(ChunkPos::toLong), 100);

    private final MinecraftServer server;

    LevelWorld(MinecraftServer server) {
        this.server = server;
    }

    private ServerLevel level(BuildQueue.ChunkRef chunk) {
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(chunk.dimension())));
        if (level == null) {
            throw new IllegalStateException("no level " + chunk.dimension());
        }
        return level;
    }

    @Override
    public boolean loaded(BuildQueue.ChunkRef chunk) {
        return level(chunk).hasChunk(chunk.x(), chunk.z());
    }

    @Override
    public boolean entityTicking(BuildQueue.ChunkRef chunk) {
        return level(chunk).isPositionEntityTicking(new ChunkPos(chunk.x(), chunk.z()).getWorldPosition());
    }

    @Override
    public void hold(BuildQueue.ChunkRef chunk, int radius) {
        ChunkPos pos = new ChunkPos(chunk.x(), chunk.z());
        level(chunk).getChunkSource().addRegionTicket(TICKET, pos, radius, pos);
    }

    @Override
    public long nanoTime() {
        return System.nanoTime();
    }
}
