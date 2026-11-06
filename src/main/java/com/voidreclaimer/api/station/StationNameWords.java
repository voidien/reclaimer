package com.voidreclaimer.api.station;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/**
 * Words for a station its player left unnamed: an unnamed Station Anchor reads "Vega Anchor" or "Anchor Theta", an
 * unnamed Station Core "Station Rigel". A server-only datapack registry, {@code void_reclaimer:station_name_words}: every
 * list in it is pooled in id order, and a station takes one word from the pool by its id, so its name stays put. Adding
 * or removing words can rename unnamed stations, never a named one.
 *
 * @param words single words, such as star names or Greek letters; blank ones are dropped
 */
public record StationNameWords(List<String> words) {
    public static final Codec<StationNameWords> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.listOf().fieldOf("words").forGetter(StationNameWords::words)
    ).apply(instance, StationNameWords::new));

    public StationNameWords {
        words = words.stream().map(String::strip).filter(word -> !word.isEmpty()).toList();
    }
}
