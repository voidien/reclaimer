package com.voidreclaimer.hull;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import io.netty.buffer.ByteBuf;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * The cut pieces a Plate Carver holds, how many of each block by its id, and the block it cut or filled with last. A block whose mod is gone
 * keeps its count. Never changed: each change makes another.
 */
public record CarverPieces(Map<ResourceLocation, Integer> pieces, Optional<ResourceLocation> last) {
    public static final CarverPieces NONE = new CarverPieces(Map.of(), Optional.empty());
    public static final Codec<CarverPieces> CODEC = RecordCodecBuilder.create(in -> in.group(
            Codec.unboundedMap(ModCodecs.ID, Codec.INT).optionalFieldOf("pieces", Map.of()).forGetter(CarverPieces::pieces),
            ModCodecs.ID.optionalFieldOf("last").forGetter(CarverPieces::last)).apply(in, CarverPieces::new));
    public static final StreamCodec<ByteBuf, CarverPieces> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public CarverPieces {
        Map<ResourceLocation, Integer> kept = new LinkedHashMap<>(pieces);
        kept.values().removeIf(count -> count <= 0);
        pieces = java.util.Collections.unmodifiableMap(kept);
    }

    public int of(ResourceLocation block) {
        return pieces.getOrDefault(block, 0);
    }

    /** With {@code change} more pieces of {@code block} (fewer when negative), which is now the last one. */
    public CarverPieces with(ResourceLocation block, int change) {
        Map<ResourceLocation, Integer> now = new LinkedHashMap<>(pieces);
        now.merge(block, change, Integer::sum);
        return new CarverPieces(now, Optional.of(block));
    }
}
