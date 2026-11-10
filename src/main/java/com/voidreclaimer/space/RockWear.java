package com.voidreclaimer.space;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * How much is left of each big asteroid that has been mined, for its gravity ({@link NaturalGravity}): a share from 0 (its core block is
 * gone, it pulls nothing) to 1, by the block its middle lies in. A rock not listed is whole. Saved with the deep space level and synced
 * to every client in it, so both sides scale a rock's pull alike. Never changed in place: {@link #with} gives a new one.
 */
public record RockWear(Map<Long, Float> left) {
    public static final RockWear NONE = new RockWear(Map.of());

    private record Entry(long rock, float left) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("rock").forGetter(Entry::rock),
                Codec.FLOAT.fieldOf("left").forGetter(Entry::left)).apply(instance, Entry::new));
    }

    /** One entry that cannot be read (a hand-edited save) is left out by itself: the rest of the rocks keep their wear. */
    public static final Codec<RockWear> CODEC = new Codec<>() {
        private final Codec<List<Entry>> entries = Entry.CODEC.listOf();

        @Override
        public <T> com.mojang.serialization.DataResult<T> encode(RockWear wear, com.mojang.serialization.DynamicOps<T> ops, T prefix) {
            return entries.encode(wear.left.entrySet().stream().sorted(Map.Entry.comparingByKey())
                    .map(entry -> new Entry(entry.getKey(), entry.getValue())).toList(), ops, prefix);
        }

        @Override
        public <T> com.mojang.serialization.DataResult<com.mojang.datafixers.util.Pair<RockWear, T>> decode(com.mojang.serialization.DynamicOps<T> ops, T input) {
            return ops.getStream(input).map(stream -> com.mojang.datafixers.util.Pair.of(
                    of(stream.flatMap(entry -> Entry.CODEC.parse(ops, entry).result().stream()).toList()), ops.empty()));
        }
    };

    public static final StreamCodec<ByteBuf, RockWear> STREAM_CODEC = ByteBufCodecs.<ByteBuf, Long, Float, Map<Long, Float>>map(
            HashMap::new, ByteBufCodecs.VAR_LONG, ByteBufCodecs.FLOAT).map(RockWear::new, RockWear::left);

    /** Whatever was read is made sound: a share that is no number is left out (the rock is whole), the rest kept within 0 to 1. */
    public RockWear {
        Map<Long, Float> sound = new HashMap<>();
        left.forEach((rock, share) -> {
            if (rock != null && share != null && !share.isNaN() && share < 1.0f) {
                sound.put(rock, Math.max(0.0f, share));
            }
        });
        left = Map.copyOf(sound);
    }

    private static RockWear of(List<Entry> entries) {
        Map<Long, Float> left = new HashMap<>();
        for (Entry entry : entries) {
            left.put(entry.rock(), entry.left());
        }
        return new RockWear(left);
    }

    /** The rock whose middle is at {@code centre}. */
    public static long key(Vec3 centre) {
        return BlockPos.containing(centre).asLong();
    }

    /** The share left of the rock whose middle is at {@code centre}: 1 for a rock nobody has mined. */
    public float left(Vec3 centre) {
        return left.isEmpty() ? 1.0f : left.getOrDefault(key(centre), 1.0f);
    }

    /** This with the rock at {@code centre} at {@code share}; this itself when that changes nothing. */
    public RockWear with(Vec3 centre, float share) {
        float now = Float.isNaN(share) ? 1.0f : Math.max(0.0f, Math.min(1.0f, share));
        if (now == left(centre)) {
            return this;
        }
        Map<Long, Float> next = new HashMap<>(left);
        if (now >= 1.0f) {
            next.remove(key(centre));
        } else {
            next.put(key(centre), now);
        }
        return new RockWear(next);
    }
}
