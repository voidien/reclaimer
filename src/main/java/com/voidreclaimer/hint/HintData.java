package com.voidreclaimer.hint;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import io.netty.buffer.ByteBuf;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * The hints a player has been shown, by id, in the order they came. Saved, kept on death and synced to the owner. An id no hint has any
 * more is kept, so a pack that comes back doesn't show its hints again (CLAUDE.md, "Extensibility", rule 9).
 */
public record HintData(Set<ResourceLocation> seen) {
    public static final HintData EMPTY = new HintData(Set.of());

    public static final Codec<HintData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModCodecs.ID.listOf().optionalFieldOf("seen", List.of()).forGetter(data -> List.copyOf(data.seen))
    ).apply(instance, seen -> new HintData(new LinkedHashSet<>(seen))));

    public static final StreamCodec<ByteBuf, HintData> STREAM_CODEC = ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list())
            .map(seen -> new HintData(new LinkedHashSet<>(seen)), data -> List.copyOf(data.seen));

    public HintData {
        seen = Collections.unmodifiableSet(new LinkedHashSet<>(seen));
    }

    public boolean has(ResourceLocation id) {
        return seen.contains(id);
    }

    public HintData with(ResourceLocation id) {
        if (seen.contains(id)) {
            return this;
        }
        Set<ResourceLocation> more = new LinkedHashSet<>(seen);
        more.add(id);
        return new HintData(more);
    }

    public HintData without(ResourceLocation id) {
        Set<ResourceLocation> fewer = new LinkedHashSet<>(seen);
        fewer.remove(id);
        return new HintData(fewer);
    }
}
