package com.voidreclaimer.ship;

import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;

/**
 * Keeps a ship loaded with nobody near it, as long as something holds it. A ship left alone goes into storage and can no longer
 * be read, which something that depends on a ship from far away cannot allow. Sable saves the tickets itself.
 */
public final class ShipTickets {
    /** Sable finds this by name when it loads its tickets, so it has to exist by then: see {@link #init}. */
    private static final SubLevelLoadingTicketType<UUID> HOLD = SubLevelLoadingTicketType.create(VoidReclaimer.id("hold"), UUIDUtil.CODEC);

    private ShipTickets() {}

    /** Called when the mod is constructed, before any world loads: this class creating its ticket type is the point. */
    public static void init() {}

    /**
     * Holds {@code ship} for {@code holder}, a stable id of whatever needs it. True if it was not held by them already. A ship that had a
     * ticket keeps its remembered speeds pinned for good, so it wakes at its own speed once the ticket is gone (n1129h-pin-ticketed).
     */
    public static boolean hold(ServerLevel level, ServerSubLevel ship, UUID holder) {
        com.voidreclaimer.ship.motion.ShipResume.keepPinned(level, ship.getUniqueId());
        return container(level).addForceLoadTicket(ship, HOLD, holder);
    }

    /** Lets go of {@code ship}. True if {@code holder} held it. */
    public static boolean release(ServerLevel level, ServerSubLevel ship, UUID holder) {
        return container(level).removeForceLoadTicket(ship, HOLD, holder);
    }

    /**
     * Lets go of every ship {@code holder} holds but {@code keep} (null: every one), and gives how many. For a holder that can change
     * ships without its old one being told: a block carried off by a split or a contraption leaves its old ship's ticket behind.
     */
    public static int releaseElsewhere(ServerLevel level, UUID holder, @org.jetbrains.annotations.Nullable UUID keep) {
        ServerSubLevelContainer container = container(level);
        java.util.List<ServerSubLevel> stale = new java.util.ArrayList<>();
        container.collectForceLoadTickets().forEach((ship, tickets) -> {
            if (keep != null && keep.equals(ship.getUniqueId())) {
                return;
            }
            for (dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicket<?> ticket : tickets) {
                if (ticket.type().equals(HOLD) && holder.equals(ticket.key())) {
                    stale.add(ship);
                    return;
                }
            }
        });
        stale.forEach(ship -> container.removeForceLoadTicket(ship, HOLD, holder));
        return stale.size();
    }

    /** The ships {@code holder} holds now, by id. */
    public static java.util.Set<UUID> heldBy(ServerLevel level, UUID holder) {
        java.util.Set<UUID> ships = new java.util.HashSet<>();
        container(level).collectForceLoadTickets().forEach((ship, tickets) -> {
            for (dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicket<?> ticket : tickets) {
                if (ticket.type().equals(HOLD) && holder.equals(ticket.key())) {
                    ships.add(ship.getUniqueId());
                }
            }
        });
        return ships;
    }

    /** A ship held by this mod's ticket: its id, its name (null when it has none) and who holds it, by holder id. */
    public record Held(UUID ship, @org.jetbrains.annotations.Nullable String name, java.util.List<UUID> holders) {}

    /** Every ship of {@code level} our ticket holds, with its holders, for {@code debug tickets}. Read-only. */
    public static java.util.List<Held> all(ServerLevel level) {
        java.util.List<Held> held = new java.util.ArrayList<>();
        container(level).collectForceLoadTickets().forEach((ship, tickets) -> {
            java.util.List<UUID> holders = new java.util.ArrayList<>();
            for (dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicket<?> ticket : tickets) {
                if (ticket.type().equals(HOLD) && ticket.key() instanceof UUID holder) {
                    holders.add(holder);
                }
            }
            if (!holders.isEmpty()) {
                held.add(new Held(ship.getUniqueId(), ship.getName(), java.util.List.copyOf(holders)));
            }
        });
        return held;
    }

    private static ServerSubLevelContainer container(ServerLevel level) {
        return (ServerSubLevelContainer) SubLevelContainer.getContainer(level);
    }
}
