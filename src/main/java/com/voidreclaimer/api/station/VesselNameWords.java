package com.voidreclaimer.api.station;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/**
 * Names for a vessel its builder has not named: a new vessel with a Helm takes one that no other vessel has. A server-only datapack
 * registry, {@code void_reclaimer:vessel_name_words}: every list in it is pooled in id order. The name is written down when it is given, so
 * changing the pool never renames a vessel.
 *
 * @param words whole names, of one word or a few; blank ones are dropped
 */
public record VesselNameWords(List<String> words) {
    public static final Codec<VesselNameWords> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.listOf().fieldOf("words").forGetter(VesselNameWords::words)
    ).apply(instance, VesselNameWords::new));

    public VesselNameWords {
        words = words.stream().map(String::strip).filter(word -> !word.isEmpty()).toList();
    }
}
