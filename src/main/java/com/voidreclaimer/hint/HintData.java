package com.voidreclaimer.hint;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import io.netty.buffer.ByteBuf;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * The hints a player has been shown, by id, in the order they came, and the game time (the server's ticks) each was seen at, for the
 * Journal's timeline. Saved, kept on death and synced to the owner. An id no hint has any more is kept, so a pack that comes back doesn't
 * show its hints again (CLAUDE.md, "Extensibility", rule 9). A hint seen before times were saved (2026-11-12) has none: {@link #time}
 * gives {@link #UNKNOWN}. The save keeps the old list of ids as it was and adds a list of times beside it, in the same order.
 */
public record HintData(Set<ResourceLocation> seen, Map<ResourceLocation, Long> times) {
    public static final long UNKNOWN = 0L;
    public static final HintData EMPTY = new HintData(Set.of());

    public static final Codec<HintData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModCodecs.ID.listOf().optionalFieldOf("seen", List.of()).forGetter(data -> List.copyOf(data.seen)),
            Codec.LONG.listOf().optionalFieldOf("times", List.of()).forGetter(HintData::timeList)
    ).apply(instance, HintData::of));

    public static final StreamCodec<ByteBuf, HintData> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), data -> List.copyOf(data.seen),
            ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()), HintData::timeList,
            HintData::of);

    /** Keeps only the times of hints seen, and only known ones. */
    public HintData {
        seen = Collections.unmodifiableSet(new LinkedHashSet<>(seen));
        Map<ResourceLocation, Long> kept = new LinkedHashMap<>();
        for (ResourceLocation id : seen) {
            Long time = times.get(id);
            if (time != null && time > UNKNOWN) {
                kept.put(id, time);
            }
        }
        times = Collections.unmodifiableMap(kept);
    }

    /** Hints seen at no known time. */
    public HintData(Set<ResourceLocation> seen) {
        this(seen, Map.of());
    }

    /** From the saved lists: the time at a place in {@code times} is that of the id at the same place in {@code seen}; a missing one is unknown. */
    private static HintData of(List<ResourceLocation> seen, List<Long> times) {
        Set<ResourceLocation> ids = new LinkedHashSet<>();
        Map<ResourceLocation, Long> at = new LinkedHashMap<>();
        for (int i = 0; i < seen.size(); i++) {
            // An id listed twice keeps its first place and its first time.
            if (ids.add(seen.get(i)) && i < times.size()) {
                at.put(seen.get(i), times.get(i));
            }
        }
        return new HintData(ids, at);
    }

    /** A time for each id seen, in order, or nothing at all when no time is known, so a log without times saves as it always did. */
    private List<Long> timeList() {
        return times.isEmpty() ? List.of() : seen.stream().map(this::time).toList();
    }

    public boolean has(ResourceLocation id) {
        return seen.contains(id);
    }

    /** The game time hint {@code id} was seen at; {@link #UNKNOWN} when it was not seen or its time was not saved. */
    public long time(ResourceLocation id) {
        return times.getOrDefault(id, UNKNOWN);
    }

    /** This data with hint {@code id} seen at the game time {@code now}; a hint seen already keeps its place and its time. */
    public HintData with(ResourceLocation id, long now) {
        if (seen.contains(id)) {
            return this;
        }
        Set<ResourceLocation> more = new LinkedHashSet<>(seen);
        more.add(id);
        Map<ResourceLocation, Long> at = new LinkedHashMap<>(times);
        at.put(id, now);
        return new HintData(more, at);
    }

    /** Seen at no known time. */
    public HintData with(ResourceLocation id) {
        return with(id, UNKNOWN);
    }

    public HintData without(ResourceLocation id) {
        Set<ResourceLocation> fewer = new LinkedHashSet<>(seen);
        fewer.remove(id);
        return new HintData(fewer, times);
    }
}
