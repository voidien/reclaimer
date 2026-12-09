package com.voidreclaimer.debug;

import com.voidreclaimer.link.FarMenus;
import com.voidreclaimer.mixin.DistanceManagerAccessor;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.Ticket;
import net.minecraft.util.SortedArraySet;
import net.minecraft.world.level.ChunkPos;

/**
 * {@code /void_reclaimer debug far held} (the owner's idea t1128a-far-held-debug, built under the standing yes for read-only debug
 * tools): the chunks the far screens hold now in a level, read from its chunk tickets, a machine's own (ticking) apart from the chunks of
 * a Storage Link Cable run it reads (loaded, not ticking). A ticket lapses a few seconds after its screen closes. Read only.
 */
public final class FarHeldReadout {
    private FarHeldReadout() {}

    /**
     * The ticket level of a chunk loaded at full status and no more ({@code ChunkLevel.byStatus(FullChunkStatus.FULL)}, which needs the
     * game's registries, so the lines stay unit-testable; the GameTest checks the two agree). A region ticket of radius r has this less r.
     */
    public static final int FULL_LEVEL = 33;

    /** One chunk a far screen holds, and the level of its strongest far-screen ticket. */
    public record Held(long chunk, int ticketLevel) {}

    /** The chunks of {@code level} that hold a far screen's ticket. */
    public static List<Held> held(ServerLevel level) {
        List<Held> held = new ArrayList<>();
        for (Long2ObjectMap.Entry<SortedArraySet<Ticket<?>>> entry
                : ((DistanceManagerAccessor) level.getChunkSource().chunkMap.getDistanceManager()).void_reclaimer$tickets().long2ObjectEntrySet()) {
            int best = Integer.MAX_VALUE;
            for (Ticket<?> ticket : entry.getValue()) {
                if (ticket.getType() == FarMenus.screenTicket()) {
                    best = Math.min(best, ticket.getTicketLevel());
                }
            }
            if (best != Integer.MAX_VALUE) {
                held.add(new Held(entry.getLongKey(), best));
            }
        }
        return held;
    }

    /** The readout of {@code held} in the level named {@code level}, its chunks in order of x then z. */
    public static List<String> lines(String level, List<Held> held) {
        if (held.isEmpty()) {
            return List.of("No chunk of " + level + " is held by a far screen");
        }
        List<Held> rows = new ArrayList<>(held);
        rows.sort(Comparator.comparingInt((Held row) -> ChunkPos.getX(row.chunk())).thenComparingInt(row -> ChunkPos.getZ(row.chunk())));
        List<String> lines = new ArrayList<>();
        lines.add(rows.size() + (rows.size() == 1 ? " chunk" : " chunks") + " of " + level + " held by a far screen");
        for (Held row : rows) {
            ChunkPos chunk = new ChunkPos(row.chunk());
            int radius = FULL_LEVEL - row.ticketLevel();
            lines.add("  chunk " + chunk.x + " " + chunk.z + " (blocks " + chunk.getMinBlockX() + " " + chunk.getMinBlockZ() + "): "
                    + (radius > 0 ? "a machine's, ticking, " + radius + " chunks round" : "a cable run's, loaded, not ticking"));
        }
        return lines;
    }
}
