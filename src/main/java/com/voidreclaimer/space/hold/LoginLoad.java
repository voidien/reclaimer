package com.voidreclaimer.space.hold;

import java.util.Comparator;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;

/**
 * A player back from a logout aboard a vessel that is not loaded (held on its deck, {@link Holds}' wait for its ship, or seated at its
 * Helm, {@code ship/HelmSeat}'s wait for its vessel) gets a short chunk ticket at the vessel's last place ({@code ShipResume}'s remembered row), so Sable loads it and
 * the player lands aboard wherever it is: in multiplayer another player may have flown it on, and an orbiting one is caught up from there
 * (the owner's "Build it" on hold-login-load, 2026-12-11). Once a login: the ticket is renewed only while that wait goes on, lapses
 * {@link #LIFETIME} ticks after it stops being renewed (a hold taken up again leaves it to lapse, so the player's own chunks take the
 * vessel over first), and is taken off at once when the wait gives up; nothing stays loaded while the player is away. A vessel whose last
 * place is not remembered, or that is not there, is not loaded by it, and the player floats free as before. Server thread.
 */
public final class LoginLoad {
    /** Chunks each way round the vessel's last place: its own chunk entity-ticking and 3 x 3 round it, as a forced 3 x 3 loads it. */
    static final int RADIUS = 3;
    /** Ticks the ticket outlives its last renewal. */
    static final int LIFETIME = 40;

    private LoginLoad() {}

    /** Made on first use, so the pure rules here load without the game. */
    private static final class Ticket {
        static final TicketType<UUID> TYPE = TicketType.create("void_reclaimer_login_load", Comparator.<UUID>naturalOrder(), LIFETIME);
    }

    /**
     * Whether a wait that begins now loads its vessel's last place: a player's ({@code player}) wait begun by a login ({@code fromSave}),
     * not one whose vessel unloaded under it while here, for a vessel not loaded, not removed for good, and whose last place is
     * remembered ({@code placeKnown}). Pure.
     */
    public static boolean wants(boolean player, boolean fromSave, boolean loaded, boolean gone, boolean placeKnown) {
        return player && fromSave && !loaded && !gone && placeKnown;
    }

    /** The chunk of the place {@code x}, {@code z} in the world. Pure. */
    public static ChunkPos chunk(double x, double z) {
        return new ChunkPos(Mth.floor(x) >> 4, Mth.floor(z) >> 4);
    }

    /** The chunk of {@code ship}'s last place in {@code level}, as its remembered row says, or null when none is remembered. */
    @Nullable
    public static ChunkPos lastPlace(ServerLevel level, UUID ship) {
        return com.voidreclaimer.ship.motion.ShipResume.remembered(level, ship).map(row -> chunk(row.x(), row.z())).orElse(null);
    }

    /** Holds {@code chunk} and round it loaded for {@code holder} for {@link #LIFETIME} more ticks: called each tick of the wait. */
    public static void hold(ServerLevel level, ChunkPos chunk, UUID holder) {
        level.getChunkSource().addRegionTicket(Ticket.TYPE, chunk, RADIUS, holder);
    }

    /** Lets go of {@code holder}'s ticket on {@code chunk} at once: its wait gave up. */
    public static void release(ServerLevel level, ChunkPos chunk, UUID holder) {
        level.getChunkSource().removeRegionTicket(Ticket.TYPE, chunk, RADIUS, holder);
    }

    /** The ticket's type, for a readout and the tests that look for it among a level's tickets. */
    public static TicketType<UUID> ticket() {
        return Ticket.TYPE;
    }
}
