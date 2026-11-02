package com.voidreclaimer.relic;

import com.mojang.serialization.Codec;
import com.voidreclaimer.registry.ModCodecs;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/** How many logs of each kind have been decoded, for the whole world: logs come in story order within a kind, so a count says which. Unknown kinds are kept. */
public record Archive(Map<ResourceLocation, Integer> decoded) {
    public static final Archive EMPTY = new Archive(Map.of());
    public static final Codec<Archive> CODEC = Codec.unboundedMap(ModCodecs.ID, Codec.INT).xmap(Archive::new, Archive::decoded);

    public Archive {
        decoded = Map.copyOf(decoded);
    }

    public int count(ResourceLocation kind) {
        return decoded.getOrDefault(kind, 0);
    }

    public Archive with(ResourceLocation kind) {
        return at(kind, count(kind) + 1);
    }

    /** {@code kind} decoded up to {@code order}: a pack's logs may leave gaps in their order. */
    public Archive at(ResourceLocation kind, int order) {
        Map<ResourceLocation, Integer> more = new HashMap<>(decoded);
        more.merge(kind, order, Math::max);
        return new Archive(more);
    }

    public int total() {
        return decoded.values().stream().mapToInt(Integer::intValue).sum();
    }
}
