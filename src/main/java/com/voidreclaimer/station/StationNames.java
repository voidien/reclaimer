package com.voidreclaimer.station;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.station.StationNameWords;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Names for unnamed stations: a word from the {@link StationNameWords} pool, picked by the station's id, before or after
 * the heart's own word ("Vega Anchor", "Station Theta"). The pick is pure; the pool and the text are read on the server.
 */
public final class StationNames {
    private StationNames() {}

    /** A word and whether it goes before the heart's word. */
    public record Pick(String word, boolean before) {}

    /** The word a station takes, and its side, from its id alone; null when there are no words. */
    @Nullable
    public static Pick pick(UUID id, List<String> words) {
        if (words.isEmpty()) {
            return null;
        }
        long mixed = mix(id.getMostSignificantBits() ^ Long.rotateLeft(id.getLeastSignificantBits(), 32));
        int index = (int) Math.floorMod(mixed, (long) words.size());
        return new Pick(words.get(index), (mixed >>> 40 & 1L) == 0L);
    }

    /** Every word in the level's pool, list by list in id order; empty where the registry is missing (a client). */
    public static List<String> words(@Nullable Level level) {
        if (level == null) {
            return List.of();
        }
        return level.registryAccess().registry(VoidReclaimerRegistries.STATION_NAME_WORDS)
                .map(registry -> registry.entrySet().stream()
                        .sorted(Comparator.comparing((Map.Entry<ResourceKey<StationNameWords>, StationNameWords> entry) -> entry.getKey().location()))
                        .flatMap(entry -> entry.getValue().words().stream())
                        .toList())
                .orElse(List.of());
    }

    /**
     * The name of an unnamed station: {@code wordKey + ".before"} or {@code ".after"} with its word, or the heart's
     * fallback name when the pool is empty.
     */
    public static String unnamed(@Nullable Level level, UUID id, String wordKey, String fallbackKey) {
        Pick pick = pick(id, words(level));
        if (pick == null) {
            return Component.translatable(fallbackKey).getString();
        }
        return Component.translatable(wordKey + (pick.before() ? ".before" : ".after"), pick.word()).getString();
    }

    /** A 64-bit finaliser (SplitMix64), so neighbouring ids spread over the whole pool. */
    static long mix(long value) {
        long z = value + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
