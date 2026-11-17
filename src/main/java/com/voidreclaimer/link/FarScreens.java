package com.voidreclaimer.link;

import com.mojang.serialization.Codec;
import com.voidreclaimer.registry.ModCodecs;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/**
 * The machines whose screens a player may open from afar (far machine screens, `docs/design/plans.md`, the Antenna page's
 * `ar1116-screens-list`): one joins when its owner places it or first opens it by hand, and leaves when its block is gone. A row that
 * can't be read, such as one in a dimension of a mod that has gone, is kept as saved and written back (extensibility rule 9).
 */
public record FarScreens(List<GlobalPos> places, List<Tag> unread) {
    public static final FarScreens NONE = new FarScreens(List.of(), List.of());
    /** The most places kept: the oldest goes first, so a player who places machine after machine never grows an endless save. */
    public static final int MOST = 256;
    public static final Codec<FarScreens> CODEC = ModCodecs.keepingUnread(GlobalPos.CODEC, "A far screen's place")
            .xmap(kept -> new FarScreens(kept.read(), kept.unread()), screens -> new ModCodecs.Kept<>(screens.places, screens.unread));

    public FarScreens {
        places = List.copyOf(places);
        unread = unread.stream().map(Tag::copy).toList();
    }

    public boolean has(GlobalPos place) {
        return places.contains(place);
    }

    /** With {@code place} last, as the newest; the oldest goes past {@link #MOST}. Already there, the list is as it was. */
    public FarScreens with(GlobalPos place) {
        if (has(place)) {
            return this;
        }
        List<GlobalPos> next = new ArrayList<>(places);
        next.add(place);
        while (next.size() > MOST) {
            next.removeFirst();
        }
        return new FarScreens(next, unread);
    }

    public FarScreens without(GlobalPos place) {
        if (!has(place)) {
            return this;
        }
        List<GlobalPos> next = new ArrayList<>(places);
        next.remove(place);
        return new FarScreens(next, unread);
    }
}
