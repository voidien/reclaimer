package com.voidreclaimer.marks;

import com.voidreclaimer.registry.ModCodecs;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A player's waypoints (`docs/design/ui.md`, "HUD Link"): one list, each name once ignoring case, in the order made. The Jump Drive's marks
 * are in it since 2026-12-14. Saved as the {@code waypoints} field of {@link HudMarks}. Pure: the cap is the caller's ({@code jump.mostMarks}).
 *
 * <p>A waypoint that can't be read is kept as saved ({@link #unread}) and written back after the rest (extensibility rule 9): it shows
 * nowhere, is never sent and does not count against the cap.
 *
 * @param list   the waypoints that can be read
 * @param unread the ones that can't, as saved
 */
public record Waypoints(List<Waypoint> list, List<Tag> unread) {
    public static final Waypoints NONE = new Waypoints(List.of(), List.of());
    /**
     * The most waypoints sent to the client: past every cap the config allows ({@code jump.mostMarks} is at most 1,000), so the packet stays
     * bounded even for a list that conversion took past the cap.
     */
    public static final int MOST_SENT = 1_024;

    /** To the owner's client: the waypoints that can be read, the first {@link #MOST_SENT}; never the unread ones. */
    public static final StreamCodec<ByteBuf, Waypoints> STREAM_CODEC = Waypoint.STREAM_CODEC.apply(ByteBufCodecs.list(MOST_SENT))
            .map(list -> new Waypoints(list, List.of()), waypoints -> waypoints.list.subList(0, Math.min(MOST_SENT, waypoints.list.size())));

    /** How a change came out. */
    public enum Result {
        /** Done. */
        DONE,
        /** No waypoint has that name. */
        NONE_NAMED,
        /** The name is empty once clean. */
        UNNAMED,
        /** Another waypoint has the new name. */
        NAME_TAKEN,
        /** A new waypoint past the cap. */
        FULL
    }

    /** A change and the list after it: the same list when it was refused. */
    public record Change(Result result, Waypoints after) {
        public boolean done() {
            return result == Result.DONE;
        }
    }

    public Waypoints {
        list = List.copyOf(list);
        unread = unread.stream().map(Tag::copy).toList();
    }

    public static Waypoints of(ModCodecs.Kept<Waypoint> kept) {
        return new Waypoints(kept.read(), kept.unread());
    }

    public ModCodecs.Kept<Waypoint> kept() {
        return new ModCodecs.Kept<>(list, unread);
    }

    public int size() {
        return list.size();
    }

    /**
     * The waypoints a jump drive may jump to: the player's own ({@link Waypoint#PLAYER}), never a computer's, so a program cannot make a
     * jump place of a point the player has never been near (the row {@code n1214f-da-program-waypoints-jump}).
     */
    public List<Waypoint> jumpMarks() {
        return list.stream().filter(waypoint -> waypoint.source().equals(Waypoint.PLAYER)).toList();
    }

    /** The waypoint named {@code name}, ignoring case and as kept clean. */
    public Optional<Waypoint> named(String name) {
        int at = indexOf(Waypoint.cleanName(name));
        return at < 0 ? Optional.empty() : Optional.of(list.get(at));
    }

    /**
     * With {@code waypoint} added, or put in place of the one with its name, which keeps its spot in the list ("a name again moves its
     * mark"). Refused ({@link Result#FULL}) when it is new and {@code most} are there already, never one dropped for it; refused
     * ({@link Result#UNNAMED}) for a name empty once clean.
     */
    public Change put(Waypoint waypoint, int most) {
        if (waypoint.name().isEmpty()) {
            return new Change(Result.UNNAMED, this);
        }
        List<Waypoint> next = new ArrayList<>(list);
        int at = indexOf(waypoint.name());
        if (at >= 0) {
            next.set(at, waypoint);
        } else if (next.size() >= most) {
            return new Change(Result.FULL, this);
        } else {
            next.add(waypoint);
        }
        return new Change(Result.DONE, new Waypoints(next, unread));
    }

    /** With the waypoint named {@code name} changed by {@code how}, in its spot. */
    public Change changed(String name, UnaryOperator<Waypoint> how) {
        int at = indexOf(Waypoint.cleanName(name));
        if (at < 0) {
            return new Change(Result.NONE_NAMED, this);
        }
        List<Waypoint> next = new ArrayList<>(list);
        next.set(at, how.apply(list.get(at)));
        return new Change(Result.DONE, new Waypoints(next, unread));
    }

    /** With the waypoint named {@code from} named {@code to}: refused when {@code to} is empty once clean or another waypoint has it. */
    public Change renamed(String from, String to) {
        String clean = Waypoint.cleanName(to);
        if (clean.isEmpty()) {
            return new Change(Result.UNNAMED, this);
        }
        int at = indexOf(Waypoint.cleanName(from));
        if (at < 0) {
            return new Change(Result.NONE_NAMED, this);
        }
        int other = indexOf(clean);
        if (other >= 0 && other != at) {
            return new Change(Result.NAME_TAKEN, this);
        }
        return changed(from, waypoint -> waypoint.named(clean));
    }

    /** Without the waypoint named {@code name}. */
    public Change without(String name) {
        int at = indexOf(Waypoint.cleanName(name));
        if (at < 0) {
            return new Change(Result.NONE_NAMED, this);
        }
        List<Waypoint> next = new ArrayList<>(list);
        next.remove(at);
        return new Change(Result.DONE, new Waypoints(next, unread));
    }

    /** With no waypoints the player sees; the ones that can't be read stay, as saved (extensibility rule 9). */
    public Waypoints cleared() {
        return new Waypoints(List.of(), unread);
    }

    /**
     * With {@code old} joined after the rest, the Jump Drive's marks from a save before the one list (the owner's answer of 2026-12-14:
     * none lost): every one kept, past any cap, and one whose name the list has already takes the first free "name (2)", "name (3)"...
     * The unread ones join the unread, as saved, to be read again later as waypoints.
     */
    public Waypoints joined(List<Waypoint> old, List<Tag> oldUnread) {
        if (old.isEmpty() && oldUnread.isEmpty()) {
            return this;
        }
        List<Waypoint> next = new ArrayList<>(list);
        for (Waypoint waypoint : old) {
            Waypoints sofar = new Waypoints(next, List.of());
            String name = waypoint.name().isEmpty() ? "Mark" : waypoint.name();
            for (int n = 2; sofar.indexOf(name) >= 0; n++) {
                String suffix = " (" + n + ")";
                String base = Waypoint.cleanName(waypoint.name().isEmpty() ? "Mark" : waypoint.name());
                int room = Waypoint.LONGEST_NAME - suffix.length();
                name = (base.codePointCount(0, base.length()) > room ? base.substring(0, base.offsetByCodePoints(0, room)) : base) + suffix;
            }
            next.add(waypoint.named(name));
        }
        List<Tag> unreadNext = new ArrayList<>(unread);
        unreadNext.addAll(oldUnread);
        return new Waypoints(next, unreadNext);
    }

    private int indexOf(String name) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).name().equalsIgnoreCase(name)) {
                return i;
            }
        }
        return -1;
    }
}
