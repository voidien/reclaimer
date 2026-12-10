package com.voidreclaimer.link;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * The machines whose screens a player may open from afar (far machine screens, `docs/design/plans.md`, the Antenna page's
 * `ar1116-screens-list`): one joins when its owner places it or first opens it by hand, and leaves when its block is gone. Each row keeps
 * what the machine was when last seen ({@link Row#kind}), so a list can name one whose chunk is not loaded. A row that can't be read,
 * such as one in a dimension of a mod that has gone, is kept as saved and written back (extensibility rule 9).
 */
public record FarScreens(List<Row> rows, List<Tag> unread) {
    public static final FarScreens NONE = new FarScreens(List.of(), List.of());
    /** The most places kept: the oldest goes first, so a player who places machine after machine never grows an endless save. */
    public static final int MOST = 256;
    public static final Codec<FarScreens> CODEC = ModCodecs.keepingUnread(Row.CODEC, "A far screen's place")
            .xmap(kept -> new FarScreens(kept.read(), kept.unread()), screens -> new ModCodecs.Kept<>(screens.rows, screens.unread));

    /**
     * A machine on the list: where it is, and its block's id when last seen there, for a list's name and icon. Empty for a row saved
     * before kinds were kept, until a loaded chunk shows it. Saved as the place's own fields with {@code kind} beside them, so a row of the
     * older form, a bare place, reads as one with no kind. An id of a mod that has gone is kept as it is. A machine aboard a ship also keeps
     * the ship's id ({@code ship}, Sable's, as {@code Ships.idAt} gives it), so a row whose plot a new ship took once its own was removed
     * (Sable hands freed plots out again) is dropped, never read as the new ship's machine ({@link FarScreenPlaces#checked}, the review of
     * control-reach, 2026-12-03). Empty in the normal world, and for a row saved before ships were kept until a loaded chunk shows it.
     *
     * <p>The machine's stable id ({@code id}, {@code control/BlockIdentity}, the owner's answer {@code cp-pin-identity}) lets the row follow
     * it into a ship's plot and back out ({@code control/BlockFinder}); {@code last_world} is where it was in the world when last seen
     * aboard (empty in the normal world, where the place is the point), so a ship set down is searched round it. {@code name} is the
     * machine's own name when last seen ({@code control/BlockNames}, at most {@link #NAME_CHARS}), what a row whose chunk is not loaded can
     * show (the owner's answer {@code cp-unloaded-rows}); empty when it had none. All three are optional fields, so a row saved before them
     * reads with none, gaining them the next time a loaded chunk shows its machine; a value that can't be read reads as none.
     */
    public record Row(GlobalPos place, Optional<ResourceLocation> kind, Optional<UUID> ship, Optional<UUID> id, Optional<String> name,
            Optional<Vec3> lastWorld) {
        public static final Codec<Row> CODEC = RecordCodecBuilder.create(row -> row.group(
                GlobalPos.MAP_CODEC.forGetter(Row::place),
                ModCodecs.ID.optionalFieldOf("kind").forGetter(Row::kind),
                UUIDUtil.CODEC.optionalFieldOf("ship").forGetter(Row::ship),
                UUIDUtil.CODEC.lenientOptionalFieldOf("id").forGetter(Row::id),
                Codec.STRING.xmap(FarScreens::capped, name -> name).lenientOptionalFieldOf("name").forGetter(Row::name),
                Vec3.CODEC.lenientOptionalFieldOf("last_world").forGetter(Row::lastWorld)).apply(row, Row::new));

        public Row {
            name = name.map(FarScreens::capped).filter(text -> !text.isEmpty());
        }

        public Row(GlobalPos place, Optional<ResourceLocation> kind, Optional<UUID> ship) {
            this(place, kind, ship, Optional.empty(), Optional.empty(), Optional.empty());
        }

        public Row(GlobalPos place, Optional<ResourceLocation> kind) {
            this(place, kind, Optional.empty());
        }
    }

    /** The longest kept name: a block's own name is at most this long, so a longer one was not saved by us. */
    public static final int NAME_CHARS = com.voidreclaimer.control.BlockNames.MAX_LENGTH;

    private static String capped(String name) {
        return name.length() > NAME_CHARS ? name.substring(0, NAME_CHARS) : name;
    }

    public FarScreens {
        rows = List.copyOf(rows);
        unread = unread.stream().map(Tag::copy).toList();
    }

    /** The places, oldest first. */
    public List<GlobalPos> places() {
        return rows.stream().map(Row::place).toList();
    }

    /** The ship the machine at {@code place} was aboard when last seen, or empty when in the normal world, not known or not on the list. */
    public Optional<UUID> ship(GlobalPos place) {
        return rows.stream().filter(row -> row.place().equals(place)).findFirst().flatMap(Row::ship);
    }

    public boolean has(GlobalPos place) {
        return rows.stream().anyMatch(row -> row.place().equals(place));
    }

    /** What the machine at {@code place} was when last seen, or empty when not known or not on the list. */
    public Optional<ResourceLocation> kind(GlobalPos place) {
        return rows.stream().filter(row -> row.place().equals(place)).findFirst().flatMap(Row::kind);
    }

    /** With {@code place} last, as the newest, its kind not known yet; the oldest goes past {@link #MOST}. Already there, the list is as it was. */
    public FarScreens with(GlobalPos place) {
        return with(place, Optional.empty());
    }

    /**
     * With {@code place} last, as the newest, seen as {@code kind}; the oldest goes past {@link #MOST}. Already there, it keeps its spot
     * in the list, and takes {@code kind} when one is given and is not the one it has; else the list is as it was.
     */
    public FarScreens with(GlobalPos place, Optional<ResourceLocation> kind) {
        return with(place, kind, Optional.empty());
    }

    /**
     * With {@code place} last, as the newest, seen as {@code kind} aboard {@code ship}; the oldest goes past {@link #MOST}. Already there,
     * it keeps its spot in the list, and takes {@code kind} and {@code ship} each when one is given and is not the one it has; else the list
     * is as it was.
     */
    public FarScreens with(GlobalPos place, Optional<ResourceLocation> kind, Optional<UUID> ship) {
        List<Row> next = new ArrayList<>(rows);
        for (int i = 0; i < next.size(); i++) {
            Row row = next.get(i);
            if (row.place().equals(place)) {
                Row seen = new Row(place, kind.or(row::kind), ship.or(row::ship), row.id(), row.name(), row.lastWorld());
                if (seen.equals(row)) {
                    return this;
                }
                next.set(i, seen);
                return new FarScreens(next, unread);
            }
        }
        next.add(new Row(place, kind, ship));
        while (next.size() > MOST) {
            next.removeFirst();
        }
        return new FarScreens(next, unread);
    }

    /** The row at {@code place}, if it is on the list. */
    public Optional<Row> row(GlobalPos place) {
        return rows.stream().filter(row -> row.place().equals(place)).findFirst();
    }

    /**
     * With the row at {@code from} now {@code now}, in its spot: its machine seen again, perhaps at another place (it followed the machine
     * into a ship or back). Any other row at {@code now}'s place, or holding {@code now}'s id, goes: one machine, one row. With no row at
     * {@code from}, {@code now} joins last, as the newest, and the oldest goes past {@link #MOST}. Nothing changed, the list is as it was.
     */
    public FarScreens seen(GlobalPos from, Row now) {
        List<Row> next = new ArrayList<>(rows.size() + 1);
        boolean placed = false;
        for (Row row : rows) {
            if (row.place().equals(from)) {
                if (!placed) {
                    next.add(now);
                    placed = true;
                }
            } else if (!row.place().equals(now.place()) && !(now.id().isPresent() && now.id().equals(row.id()))) {
                next.add(row);
            }
        }
        if (!placed) {
            next.add(now);
            while (next.size() > MOST) {
                next.removeFirst();
            }
        }
        return next.equals(rows) ? this : new FarScreens(next, unread);
    }

    public FarScreens without(GlobalPos place) {
        if (!has(place)) {
            return this;
        }
        List<Row> next = new ArrayList<>(rows);
        next.removeIf(row -> row.place().equals(place));
        return new FarScreens(next, unread);
    }
}
