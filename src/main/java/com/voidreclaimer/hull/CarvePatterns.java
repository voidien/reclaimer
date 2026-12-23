package com.voidreclaimer.hull;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The carved blocks a Plate Carver remembers, the oldest first, and which of them it stamps (the owner's answer of 2026-12-23: several patterns
 * to pick from). Saved before that it was one {@link CarvePattern}, which is read as a list of one. Never changed: each change makes another.
 */
public record CarvePatterns(List<CarvePattern> patterns, int picked) {
    /** How many a carver keeps. */
    public static final int MOST = 8;
    public static final CarvePatterns NONE = new CarvePatterns(List.of(), 0);

    private static final Codec<CarvePatterns> LIST = RecordCodecBuilder.create(in -> in.group(
            CarvePattern.CODEC.listOf().fieldOf("patterns").forGetter(CarvePatterns::patterns),
            Codec.INT.optionalFieldOf("picked", 0).forGetter(CarvePatterns::picked)).apply(in, CarvePatterns::new));
    public static final Codec<CarvePatterns> CODEC = Codec.withAlternative(LIST, CarvePattern.CODEC, one -> new CarvePatterns(List.of(one), 0));
    public static final StreamCodec<ByteBuf, CarvePatterns> STREAM_CODEC = StreamCodec.composite(
            CarvePattern.STREAM_CODEC.apply(ByteBufCodecs.list(MOST)), CarvePatterns::patterns, ByteBufCodecs.VAR_INT, CarvePatterns::picked, CarvePatterns::new);

    /** More than it keeps (nothing we write) are the newest of them and the one picked. */
    public CarvePatterns {
        List<CarvePattern> kept = new ArrayList<>(patterns);
        picked = Math.clamp(picked, 0, Math.max(0, kept.size() - 1));
        while (kept.size() > MOST) {
            picked = dropOldest(kept, picked);
        }
        patterns = List.copyOf(kept);
    }

    /** Takes the oldest but for the one picked out of {@code kept}; returns where the picked one is then. */
    private static int dropOldest(List<CarvePattern> kept, int picked) {
        kept.remove(picked == 0 ? 1 : 0);
        return Math.max(0, picked - 1);
    }

    public int size() {
        return patterns.size();
    }

    /** The one it stamps; null for none. */
    @Nullable
    public CarvePattern now() {
        return patterns.isEmpty() ? null : patterns.get(picked);
    }

    /** Where the block of these pieces is, whichever way it was looked at; -1 for nowhere. */
    private int of(Carving carving) {
        for (int i = 0; i < patterns.size(); i++) {
            if (patterns.get(i).carving().equals(carving)) {
                return i;
            }
        }
        return -1;
    }

    /** Whether remembering {@code seen} too would push another out. */
    public boolean fullFor(CarvePattern seen) {
        return size() >= MOST && of(seen.carving()) < 0;
    }

    /** With {@code seen} remembered and picked: a block it has already stays where it is, and stands as it was seen now; a full one lets its oldest go, never the one picked so far. */
    public CarvePatterns with(CarvePattern seen) {
        List<CarvePattern> kept = new ArrayList<>(patterns);
        int has = of(seen.carving());
        if (has >= 0) {
            kept.set(has, seen);
            return new CarvePatterns(kept, has);
        }
        if (fullFor(seen)) {
            dropOldest(kept, picked);
        }
        kept.add(seen);
        return new CarvePatterns(kept, kept.size() - 1);
    }

    /** With the one at {@code index} picked. */
    public CarvePatterns pick(int index) {
        return new CarvePatterns(patterns, index);
    }

    /** Without the one at {@code index}; the one picked stays so, and when that is the one that goes, the next takes its place. */
    public CarvePatterns without(int index) {
        List<CarvePattern> kept = new ArrayList<>(patterns);
        kept.remove(index);
        return new CarvePatterns(kept, index < picked ? picked - 1 : picked);
    }
}
