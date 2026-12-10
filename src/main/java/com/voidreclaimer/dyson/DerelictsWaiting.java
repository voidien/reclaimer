package com.voidreclaimer.dyson;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * The derelict satellites that have drifted down into deep space and wait for their chunks to load before they are set there
 * ({@link SwarmDerelicts}), saved on the deep space level. Each is a spot and a seed, which picks its design and builds it, so a derelict
 * set after a restart is the one that drifted down before it. Never more than {@link #MOST} wait: past that none more drift down until one
 * is set, so the list stays small however long nobody comes near.
 */
public record DerelictsWaiting(List<Waiting> waiting) {
    /** The most derelicts that wait at once. */
    public static final int MOST = 16;
    public static final DerelictsWaiting NONE = new DerelictsWaiting(List.of());
    /** One that cannot be read is dropped alone: the rest still come down. */
    public static final Codec<DerelictsWaiting> CODEC = ModCodecs.eachOnItsOwn(Waiting.CODEC, "A waiting derelict satellite")
            .xmap(DerelictsWaiting::new, DerelictsWaiting::waiting);

    /** A derelict to be set at {@code at} (its template's corner), built from {@code seed}. */
    public record Waiting(BlockPos at, long seed) {
        public static final Codec<Waiting> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("at").forGetter(Waiting::at),
                Codec.LONG.fieldOf("seed").forGetter(Waiting::seed)
        ).apply(instance, Waiting::new));
    }

    public DerelictsWaiting {
        waiting = List.copyOf(waiting.size() > MOST ? waiting.subList(0, MOST) : waiting);
    }

    /** Whether another can wait. */
    public boolean hasRoom() {
        return waiting.size() < MOST;
    }

    /** With {@code one} waiting last, or as it is when {@link #MOST} already wait. */
    public DerelictsWaiting with(Waiting one) {
        if (!hasRoom()) {
            return this;
        }
        List<Waiting> more = new ArrayList<>(waiting);
        more.add(one);
        return new DerelictsWaiting(more);
    }

    /** Without the ones in {@code set}. */
    public DerelictsWaiting without(List<Waiting> set) {
        if (set.isEmpty()) {
            return this;
        }
        List<Waiting> left = new ArrayList<>(waiting);
        left.removeAll(set);
        return new DerelictsWaiting(left);
    }
}
