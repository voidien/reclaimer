package com.voidreclaimer.relic;

import com.mojang.serialization.Codec;
import com.voidreclaimer.registry.ModCodecs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.Tag;

/**
 * The regions of a level whose wrecks have been woken ({@link WreckWake}), by the region key {@link RelicsCleared#key} makes. Each entry is
 * read on its own; one that can't be read is kept as saved and written back.
 */
public record WrecksAwake(List<Long> regions, List<Tag> unread) {
    public static final WrecksAwake NONE = new WrecksAwake(List.of(), List.of());
    public static final Codec<WrecksAwake> CODEC = ModCodecs.keepingUnread(Codec.LONG, "A woken wreck's region")
            .xmap(kept -> new WrecksAwake(kept.read(), kept.unread()), awake -> new ModCodecs.Kept<>(awake.regions(), awake.unread()));

    public WrecksAwake {
        regions = List.copyOf(regions);
        unread = unread.stream().map(Tag::copy).toList();
    }

    public boolean has(int regionX, int regionZ) {
        return regions.contains(RelicsCleared.key(regionX, regionZ));
    }

    public WrecksAwake with(int regionX, int regionZ) {
        if (has(regionX, regionZ)) {
            return this;
        }
        List<Long> more = new ArrayList<>(regions);
        more.add(RelicsCleared.key(regionX, regionZ));
        return new WrecksAwake(more, unread);
    }
}
