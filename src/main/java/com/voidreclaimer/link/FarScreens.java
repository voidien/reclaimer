package com.voidreclaimer.link;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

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
     * older form, a bare place, reads as one with no kind. An id of a mod that has gone is kept as it is.
     */
    public record Row(GlobalPos place, Optional<ResourceLocation> kind) {
        public static final Codec<Row> CODEC = RecordCodecBuilder.create(row -> row.group(
                GlobalPos.MAP_CODEC.forGetter(Row::place),
                ModCodecs.ID.optionalFieldOf("kind").forGetter(Row::kind)).apply(row, Row::new));
    }

    public FarScreens {
        rows = List.copyOf(rows);
        unread = unread.stream().map(Tag::copy).toList();
    }

    /** The places, oldest first. */
    public List<GlobalPos> places() {
        return rows.stream().map(Row::place).toList();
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
        List<Row> next = new ArrayList<>(rows);
        for (int i = 0; i < next.size(); i++) {
            Row row = next.get(i);
            if (row.place().equals(place)) {
                if (kind.isEmpty() || kind.equals(row.kind())) {
                    return this;
                }
                next.set(i, new Row(place, kind));
                return new FarScreens(next, unread);
            }
        }
        next.add(new Row(place, kind));
        while (next.size() > MOST) {
            next.removeFirst();
        }
        return new FarScreens(next, unread);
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
