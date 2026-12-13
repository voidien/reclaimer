package com.voidreclaimer.link;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModCodecs;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/**
 * The Uplink Seats players were linked from as they logged out, and whether a black hole's edge took the vessel each stood on while they
 * were away (the owner's answer on row {@code n1212c-q-wake-clear-of-holes}, "Build it"; closes known issue wake-clear-of-holes). Only an
 * online player's link is loaded, so the edge marks only theirs lost as it takes a vessel ({@code BlackHoleShips.take}); one away would
 * come back with a link that says its seat stands, and their wake would go to the seat's last place, which beside the edge lies in the pull.
 * So the game writes down, as a player linked from a seat that stands logs out (or is still here as the server stops: a LAN guest's logout
 * may never come), which seat it is, and for a body left aboard a vessel through its own Uplink, which vessel; the edge marks the line lost
 * as it takes a vessel with that seat aboard, or that vessel ({@link #lost}); and at the player's next login a lost line marks their link's
 * seat lost at the game time the edge took it, as {@code Links.seatLost} would have at the take had they been here. Their wake is then told
 * of it as anyone's is ({@code message.void_reclaimer.link.seat_lost}) and goes clear of the reach. It is the overworld's and saved with it,
 * since a player's own data cannot be written while they are away.
 *
 * <p>A seat broken some other way while its player is away (another LAN player breaks it) marks their line lost the same way, as its
 * block goes ({@link #seatGone}); but a ship that only takes a seat along removes its block and makes it again aboard, so a seat that ticks
 * again with that id takes the mark back off ({@link #seatStands}), as {@code Links.seatFound} does for a player online. Its player need
 * not be online for that, so a moved seat is never told lost (known issue lost-seat-at-login-2).
 *
 * <p>Every line goes at its player's next login, lost or not, and a logout from no seat (or one lost already) writes none. A player who
 * never comes back keeps one line for good: a seat id, at most a vessel id, and a game time.
 *
 * @param away each player's line
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public record SeatsAway(Map<UUID, Line> away) {
    public static final SeatsAway EMPTY = new SeatsAway(Map.of());

    /**
     * A player's line: the id of the seat their link started from (the player's own id for a body left through its own Uplink, as
     * {@code Link.seat} holds it), the vessel that body was left aboard (empty for an Uplink Seat, whose block the edge finds aboard), and the
     * overworld's game time the edge took it, or 0 while nothing has.
     */
    public record Line(UUID seat, Optional<UUID> vessel, long lostAt) {
        public static final Codec<Line> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("seat").forGetter(Line::seat),
                UUIDUtil.STRING_CODEC.optionalFieldOf("vessel").forGetter(Line::vessel),
                Codec.LONG.optionalFieldOf("lost_at", 0L).forGetter(Line::lostAt)).apply(instance, Line::new));

        /** Whether the edge took this line's seat or vessel while its player was away. */
        public boolean lost() {
            return lostAt != 0L;
        }

        /**
         * Whether the edge took this line's seat now: an Uplink Seat with its id is among those aboard the vessel it took ({@code seats}),
         * or the body was left aboard that vessel ({@code vessel}).
         */
        boolean takenWith(Collection<UUID> seats, UUID vessel) {
            return seats.contains(seat) || this.vessel.filter(vessel::equals).isPresent();
        }
    }

    /**
     * Read one player at a time: a ledger is an attachment on the overworld, and one that fails to read comes back empty and is written
     * over (empty) at the next save, so one bad line must cost that line alone.
     */
    public static final Codec<SeatsAway> CODEC = ModCodecs.eachEntryOnItsOwn(UUIDUtil.STRING_CODEC, Line.CODEC, "a player's Uplink Seat while away")
            .xmap(SeatsAway::new, SeatsAway::away);

    public SeatsAway {
        away = Map.copyOf(away);
    }

    /** This ledger with {@code line} for {@code player}, in place of any line they had. */
    public SeatsAway with(UUID player, Line line) {
        if (line.equals(away.get(player))) {
            return this;
        }
        Map<UUID, Line> next = new HashMap<>(away);
        next.put(player, line);
        return new SeatsAway(next);
    }

    /** This ledger without {@code player}'s line. */
    public SeatsAway without(UUID player) {
        if (!away.containsKey(player)) {
            return this;
        }
        Map<UUID, Line> rest = new HashMap<>(away);
        rest.remove(player);
        return new SeatsAway(rest);
    }

    /** {@code player}'s line, if they logged out linked from a seat and have not been back since. */
    public Optional<Line> of(UUID player) {
        return Optional.ofNullable(away.get(player));
    }

    /**
     * This ledger once the edge took {@code vessel} with the Uplink Seats {@code seats} aboard it at game time {@code at}: every line whose
     * seat or vessel it was is marked lost then. A line lost already keeps the time it was first lost, as a link's {@code seatEnd} does.
     * Time 0 means not lost, so a take at the very first tick is put at 1 ({@link SeatCharge#lostAt}).
     */
    public SeatsAway lost(Collection<UUID> seats, UUID vessel, long at) {
        Map<UUID, Line> next = null;
        for (Map.Entry<UUID, Line> entry : away.entrySet()) {
            Line line = entry.getValue();
            if (!line.lost() && line.takenWith(seats, vessel)) {
                if (next == null) {
                    next = new HashMap<>(away);
                }
                next.put(entry.getKey(), new Line(line.seat(), line.vessel(), SeatCharge.lostAt(at)));
            }
        }
        return next == null ? this : new SeatsAway(next);
    }

    /**
     * This ledger once the block of the Uplink Seat {@code seat} went at game time {@code at}: the lines of that seat are marked lost then,
     * as {@link #lost} marks them, and a body left through its own Uplink (a line with a vessel) is left alone. Pure.
     */
    public SeatsAway lostSeat(UUID seat, long at) {
        Map<UUID, Line> next = null;
        for (Map.Entry<UUID, Line> entry : away.entrySet()) {
            Line line = entry.getValue();
            if (!line.lost() && line.vessel().isEmpty() && line.seat().equals(seat)) {
                if (next == null) {
                    next = new HashMap<>(away);
                }
                next.put(entry.getKey(), new Line(line.seat(), line.vessel(), SeatCharge.lostAt(at)));
            }
        }
        return next == null ? this : new SeatsAway(next);
    }

    /**
     * This ledger once the Uplink Seat {@code seat} was found standing: a line of that seat marked lost is no longer, since a seat a ship
     * took along was only moved. A body left through its own Uplink (a line with a vessel) has no seat block, so it is left alone. Pure.
     */
    public SeatsAway found(UUID seat) {
        Map<UUID, Line> next = null;
        for (Map.Entry<UUID, Line> entry : away.entrySet()) {
            Line line = entry.getValue();
            if (line.lost() && line.vessel().isEmpty() && line.seat().equals(seat)) {
                if (next == null) {
                    next = new HashMap<>(away);
                }
                next.put(entry.getKey(), new Line(line.seat(), line.vessel(), 0L));
            }
        }
        return next == null ? this : new SeatsAway(next);
    }

    /**
     * The line a player leaves with, linked from {@code seat} (empty: no seat) lost at {@code seatEnd} (0 while it stands), their body left
     * aboard {@code aboard} through its own Uplink, if it was: none for no seat or a seat lost already, which nothing can lose again. Pure.
     */
    public static Optional<Line> atLogout(Optional<UUID> seat, long seatEnd, Optional<UUID> aboard) {
        if (seat.isEmpty() || seatEnd != 0L) {
            return Optional.empty();
        }
        return Optional.of(new Line(seat.get(), aboard, 0L));
    }

    /**
     * The {@code seatEnd} to give a link back at login, from {@code seat} (empty: no seat) whose {@code seatEnd} is as saved, by the player's
     * {@code line}: the time the edge took it, if the line is lost and the link still starts from that seat, which it says stands, and
     * began ({@code since}, overworld game time) no later than the take; else 0, nothing to change. The last guards a body left through
     * the player's own Uplink, whose seat id is the player's and so every later such link's: after a crash that kept a line the last
     * login had dropped only in memory, a newer link from the same id must not be marked lost by the old take. Pure.
     */
    public static long seatEndAtLogin(Line line, Optional<UUID> seat, long seatEnd, long since) {
        return line.lost() && seatEnd == 0L && line.lostAt() >= since && seat.filter(line.seat()::equals).isPresent() ? line.lostAt() : 0L;
    }

    /** What the ledger holds for {@code player}, for a test or a readout. */
    public static Optional<Line> of(MinecraftServer server, UUID player) {
        return server.overworld().getData(ModAttachments.SEATS_AWAY).of(player);
    }

    /**
     * The edge took {@code vessel} with the Uplink Seats {@code seats} aboard: the lines of those away linked from one of them, or with a
     * body left aboard it, are marked lost now, and the overworld's data goes to the disk at once when one is (rare: one vessel), since
     * nothing could mark it again after a crash that kept the vessel's removal. Whether a line was marked.
     */
    public static boolean vesselTaken(MinecraftServer server, List<UUID> seats, UUID vessel) {
        var ledger = server.overworld();
        SeatsAway was = ledger.getData(ModAttachments.SEATS_AWAY);
        return marked(ledger, was.lost(seats, vessel, ledger.getGameTime()));
    }

    /** Puts {@code now} on {@code ledger} and on the disk at once if it differs: a mark nothing could make again after a crash. */
    private static boolean marked(net.minecraft.server.level.ServerLevel ledger, SeatsAway now) {
        if (now == ledger.getData(ModAttachments.SEATS_AWAY)) {
            return false;
        }
        ledger.setData(ModAttachments.SEATS_AWAY, now);
        Links.saveLevelDataNow(ledger);
        return true;
    }

    /**
     * The Uplink Seat {@code seat}'s block went (broken, or taken along by a ship): the lines of those away linked from it (whoever online
     * may be linked from it meanwhile, a seat whose player is away looking free; one online has no line) are marked lost now, and the overworld's data goes to the disk at once when one is, as {@link #vesselTaken}'s. A seat a
     * ship only moved takes it back off at its next check ({@link #seatStands}). Whether a line was marked.
     */
    public static boolean seatGone(MinecraftServer server, UUID seat) {
        var ledger = server.overworld();
        return marked(ledger, ledger.getData(ModAttachments.SEATS_AWAY).lostSeat(seat, ledger.getGameTime()));
    }

    /**
     * The Uplink Seat {@code seat} stands (its block ticks), whoever online is linked from it: a mark left by its block going is taken back
     * off, since it was only moved. Not written to the disk at once: a crash that kept the mark finds the seat standing again at its next check.
     */
    public static void seatStands(MinecraftServer server, UUID seat) {
        set(server, server.overworld().getData(ModAttachments.SEATS_AWAY).found(seat));
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.getServer() != null) {
            leaving(player);
        }
    }

    /** Each player still here as the server stops is written down as a logout would: a guest's logout may never come (LAN). */
    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        for (ServerPlayer player : List.copyOf(event.getServer().getPlayerList().getPlayers())) {
            leaving(player);
        }
    }

    /**
     * {@code player} is leaving: linked from a seat that stands, their line names it now (a later logout writes it again, keeping a mark the
     * edge made meanwhile: a guest still here as the server stops and then logging out); linked from none, they have no line.
     */
    static void leaving(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        SeatsAway was = server.overworld().getData(ModAttachments.SEATS_AWAY);
        Optional<LinkState.Link> link = Links.state(player).link();
        Optional<UUID> seat = link.flatMap(LinkState.Link::seat);
        Optional<Line> line = atLogout(seat, link.map(LinkState.Link::seatEnd).orElse(0L),
                link.flatMap(LinkState.Link::aboard).map(LinkState.Aboard::ship).filter(ship -> seat.filter(player.getUUID()::equals).isPresent()));
        Optional<Line> had = was.of(player.getUUID());
        SeatsAway now;
        if (line.isEmpty()) {
            now = was.without(player.getUUID());
        } else if (had.filter(Line::lost).filter(old -> old.seat().equals(line.get().seat())).isPresent()) {
            now = was;
        } else {
            now = was.with(player.getUUID(), line.get());
        }
        set(server, now);
    }

    /**
     * A player back: their line goes, and a lost one marks their link's seat lost at the time the edge took it ({@link #seatEndAtLogin}),
     * the player files going to the disk before the line leaves the ledger, so a crash between never loses the mark (a line read twice
     * finds the seat lost already and changes nothing).
     */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.getServer() == null) {
            return;
        }
        MinecraftServer server = player.getServer();
        SeatsAway was = server.overworld().getData(ModAttachments.SEATS_AWAY);
        Optional<Line> line = was.of(player.getUUID());
        if (line.isEmpty()) {
            return;
        }
        Optional<LinkState.Link> link = Links.state(player).link();
        long seatEnd = seatEndAtLogin(line.get(), link.flatMap(LinkState.Link::seat), link.map(LinkState.Link::seatEnd).orElse(0L),
                link.map(LinkState.Link::since).orElse(0L));
        if (seatEnd != 0L && Links.seatLostAt(player, seatEnd)) {
            VoidReclaimer.LOGGER.info("{} is back; the Uplink Seat their link started from was lost (broken, or taken by a black hole) while they were away", player.getScoreboardName());
            Links.saveNow(server);
        }
        set(server, was.without(player.getUUID()));
    }

    /** A line in plain words, for {@code debug ledger}. */
    public static String describe(Optional<Line> line) {
        return line.map(found -> "seat " + found.seat() + found.vessel().map(vessel -> ", left aboard " + vessel).orElse("")
                + (found.lost() ? ", lost (broken, or taken by a black hole) at game time " + found.lostAt() + ", so the next login marks it lost" : ", not lost"))
                .orElse("none");
    }

    static void set(MinecraftServer server, SeatsAway now) {
        var ledger = server.overworld();
        if (now != ledger.getData(ModAttachments.SEATS_AWAY)) {
            ledger.setData(ModAttachments.SEATS_AWAY, now);
        }
    }
}
