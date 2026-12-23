package com.voidreclaimer.ship.jump;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.core.BackupCoreList;
import com.voidreclaimer.core.BackupCores;
import com.voidreclaimer.marks.PlayerWaypoints;
import com.voidreclaimer.marks.Waypoint;
import com.voidreclaimer.ship.Ships;
import io.netty.buffer.ByteBuf;
import com.voidreclaimer.network.JumpListPayload;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Every place a player can jump to, in the order their list shows them (jump drive PR 5; the Jump Drive page, "a list with distance,
 * cost and safety"): their marks (their own waypoints, since 2026-12-14; never a computer's), the places they have been near, then their own Backup Cores, which are always known. A pilot's jump and
 * a computer's at its owner's drive find a place here by name, ignoring case, the first of that name in this order.
 */
public final class JumpList {
    /** The kind of a mark, as a computer and the list read it. */
    public static final String MARK = "mark";
    /** The kind of one of the player's own Backup Cores. */
    public static final ResourceLocation BACKUP_CORE = VoidReclaimer.id("backup_core");
    /** The most rows the list is sent with. */
    public static final int MOST_ROWS = 256;
    /** How near, in blocks, a player must be to a Jump Drive to read its vessel's list from outside it. */
    public static final double DRIVE_REACH = 8.0;

    private JumpList() {}

    /** A place: its name, its kind ({@link #MARK}, or a known place's kind), and where it is. */
    public record Place(String name, String kind, ResourceKey<Level> dimension, Vec3 at) {}

    /**
     * One row of the list, as the client is sent it.
     *
     * @param name     the place's name
     * @param kind     its kind: {@link #MARK}, or a known place's kind, such as {@code void_reclaimer:relay}
     * @param distance blocks from the vessel's middle; NaN when the list is not read from a vessel
     * @param cost     FE a jump there costs now; -1 off a vessel
     * @param reason   why a jump there could not start now, as {@link JumpRefusal#key()}; empty when it could; for the pilot at the Helm,
     *                 {@link #ASKS} and a {@link JumpAsk.Question#key()} when choosing it asks first, with {@link #AGAIN} once it was asked
     */
    public record Row(String name, String kind, double distance, long cost, String reason) {
        public static final StreamCodec<ByteBuf, Row> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(JumpPlaces.LONGEST_NAME * 4), Row::name,
                ByteBufCodecs.STRING_UTF8, Row::kind,
                ByteBufCodecs.DOUBLE, Row::distance,
                ByteBufCodecs.VAR_LONG, Row::cost,
                ByteBufCodecs.STRING_UTF8, Row::reason,
                Row::new);

        /** What {@link #reason} starts with when choosing the row asks something, rather than being refused for good. */
        public static final String ASKS = "ask_";
        /** What it ends with once the question was put: choosing the row again answers it. */
        public static final String AGAIN = "_again";

        /** Whether the pilot may choose it: a jump there could start now, or asks first. */
        public boolean open() {
            return ready() || reason.startsWith(ASKS);
        }

        /** Whether a jump there could start now. */
        public boolean ready() {
            return reason.isEmpty();
        }
    }

    /** Every place {@code player} can jump to: marks, known places, then their own Backup Cores whose place can be told now. */
    public static List<Place> placesOf(ServerPlayer player) {
        List<Place> out = new ArrayList<>();
        JumpPlaces places = JumpMarks.of(player);
        for (Waypoint mark : PlayerWaypoints.of(player).jumpMarks()) {
            out.add(new Place(mark.name(), MARK, mark.dimension(), mark.at()));
        }
        for (JumpPlaces.Known known : places.known()) {
            out.add(new Place(known.name(), known.kind().toString(), known.dimension(), known.lastSeen()));
        }
        for (BackupCoreList.Entry core : BackupCores.list(player).cores()) {
            ServerLevel level = player.server.getLevel(core.pos().dimension());
            if (level == null || Ships.inPlots(level, core.pos().pos()) && Ships.shipAt(level, core.pos().pos()) == null) {
                continue;
            }
            String name = core.name().isBlank() ? "Backup Core " + core.pos().pos().toShortString() : core.name();
            out.add(new Place(JumpPlaces.cleanName(name), BACKUP_CORE.toString(), core.pos().dimension(), Ships.worldCentre(level, core.pos().pos())));
        }
        return out;
    }

    /** The first of {@code places} named {@code name}, ignoring case. */
    public static Optional<Place> named(List<Place> places, String name) {
        String clean = JumpPlaces.cleanName(name);
        return places.stream().filter(place -> place.name().equalsIgnoreCase(clean)).findFirst();
    }

    /** {@code places} as rows read from {@code look}: each one's distance, cost and why not. At most {@link #MOST_ROWS}. */
    public static List<Row> rows(List<Place> places, Jumps.Look look) {
        List<Row> out = new ArrayList<>();
        for (Place place : places) {
            if (out.size() >= MOST_ROWS) {
                break;
            }
            JumpRefusal refusal = look.refusal(place.dimension(), place.at());
            out.add(new Row(place.name(), place.kind(), look.distance(place.at()), look.cost(place.at()), refusal == null ? "" : refusal.key()));
        }
        return out;
    }

    /**
     * {@code player}'s list, read from the vessel they are aboard, or else from the one carrying the Jump Drive at {@code drive} when it
     * is within {@link #DRIVE_REACH} of their eyes; from no vessel when neither. A row a jump could start for reads {@code not_seated}
     * unless the player sits at that vessel's Helm, since only then does a choice start it; and one a jump would ask about first says so to
     * them ({@link Row#ASKS}).
     */
    public static JumpListPayload payloadFor(ServerPlayer player, @Nullable BlockPos drive) {
        ServerLevel level = player.serverLevel();
        ServerSubLevel ship = JumpMarks.aboard(player);
        if (ship == null && drive != null && level.isLoaded(drive) && level.getBlockEntity(drive) instanceof JumpDriveBlockEntity
                && Ships.worldCentre(level, drive).distanceTo(player.getEyePosition()) <= DRIVE_REACH) {
            ship = Ships.shipAt(level, drive);
        }
        if (ship != null && ship.isRemoved()) {
            ship = null;
        }
        List<Place> places = placesOf(player);
        Jumps.Look look = Jumps.lookAt(level, ship);
        List<Row> rows = rows(places, look);
        if (ship == null) {
            return new JumpListPayload(rows, false, JumpDrives.Pool.NONE, "", 0, Optional.ofNullable(drive));
        }
        ServerSubLevel seat = Jumps.seatedAt(player);
        if (seat == null || !seat.getUniqueId().equals(ship.getUniqueId())) {
            // Only the pilot at this vessel's Helm may start a jump from the list, so a row is lit only for them.
            rows = rows.stream().map(row -> row.ready() ? new Row(row.name(), row.kind(), row.distance(), row.cost(), JumpRefusal.NOT_SEATED.key()) : row)
                    .toList();
        } else {
            List<Row> asking = new ArrayList<>();
            for (int i = 0; i < rows.size(); i++) {
                Row row = rows.get(i);
                Place place = places.get(i);
                asking.add(look.asks(place.dimension(), place.at()) ? new Row(row.name(), row.kind(), row.distance(), row.cost(), asks(player, row)) : row);
            }
            rows = asking;
        }
        Jumps.Spool spool = Jumps.spooling(ship.getUniqueId());
        return new JumpListPayload(rows, true, JumpDrives.pool(level, ship), spool == null ? "" : spool.place(),
                spool == null ? 0 : (int) Math.min(Integer.MAX_VALUE, spool.ticksLeft(level.getGameTime())), Optional.ofNullable(drive));
    }

    /** What {@code row}, whose jump asks first, says to its pilot: the question it would put, or the one it put that waits for an answer. */
    private static String asks(ServerPlayer pilot, Row row) {
        JumpAsk.Pending asked = Jumps.asked(pilot, row.name());
        return asked != null ? Row.ASKS + asked.question().key() + Row.AGAIN
                : Row.ASKS + (row.reason().equals(JumpRefusal.TIED.key()) ? JumpAsk.Question.TIED : JumpAsk.Question.STATION).key();
    }

    /**
     * "Mark here" from the list (the Jump Drive page: places are "Mark here" points the player names): {@code player} marks where they are,
     * the middle of the vessel they are aboard or else their own spot ({@link JumpMarks#here}), as {@code name}, a name again moving its
     * mark; or with {@code forget} takes the mark of that name off. The action bar says what came of it, and the list is sent again, read
     * as it was asked at {@code drive}.
     */
    public static void mark(ServerPlayer player, String name, boolean forget, @Nullable BlockPos drive) {
        String clean = JumpPlaces.cleanName(name);
        String said;
        if (clean.isEmpty()) {
            said = "mark_unnamed";
        } else if (forget) {
            said = JumpMarks.unmark(player, clean) ? "forgot" : "no_mark";
        } else {
            said = JumpMarks.mark(player, clean).isPresent() ? "marked" : "marks_full";
        }
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.void_reclaimer.jump." + said, clean,
                com.voidreclaimer.Config.JUMP_MOST_MARKS.get()), true);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, payloadFor(player, drive));
    }

    /**
     * A choice from the list: {@code player} jumps the vessel they are aboard to {@code place}, or with {@code cancel} stops its spool. When
     * the jump asks them something first the list is sent again, so the next choice is where the last one was.
     */
    public static void choose(ServerPlayer player, String place, boolean cancel) {
        if (!cancel) {
            JumpRefusal refusal = Jumps.startFor(player, place);
            if (refusal != null && Jumps.asked(player, JumpPlaces.cleanName(place)) != null) {
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, payloadFor(player, null));
            }
            return;
        }
        ServerSubLevel ship = JumpMarks.aboard(player);
        if (ship == null || !Jumps.cancel(player.server, ship.getUniqueId())) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.void_reclaimer.jump.nothing_to_cancel"), true);
        }
    }
}
