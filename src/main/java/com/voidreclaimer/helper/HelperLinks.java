package com.voidreclaimer.helper;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * What a helper drone works on: either a source inventory (the ferry) or a mine point near asteroid rock (mining), and
 * the destination inventory it brings things to; or a collect point; or a Charging Pad to repair round (block wear PR 7, the owner's answers
 * of 2026-11-18: the vessels within {@code helper.homeRange} of the pad, paid from its storage). Set on the drone's item, carried by the drone.
 * {@code repair} is new in PR 7: links saved before it have none. Or a Charging Pad to watch from (the watch drone, 2026-11-19): {@code watch},
 * new then, so links saved before it have none.
 *
 * <p>{@code dimension} is the dimension the links were made in (the owner's answer of 2026-11-13: a drone refuses links in another dimension, and
 * a drone with links in another dimension is not released). Positions are plain block positions, so without it the same numbers in another
 * dimension would name other blocks. Empty for links saved before it, which a drone takes as its own wherever it is released, and for a
 * drone with no links.
 */
public record HelperLinks(Optional<BlockPos> source, Optional<BlockPos> destination, Optional<BlockPos> mine, Optional<BlockPos> collect,
                          Optional<ResourceKey<Level>> dimension, Optional<BlockPos> repair, Optional<BlockPos> watch) {
    /** A dimension's id, ours when bare (extensibility rule 9: a hand-written component says {@code "deep_space"}). */
    private static final Codec<ResourceKey<Level>> DIMENSION = ModCodecs.ID.xmap(id -> ResourceKey.create(Registries.DIMENSION, id), ResourceKey::location);
    public static final HelperLinks EMPTY = new HelperLinks(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
    public static final Codec<HelperLinks> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.optionalFieldOf("source").forGetter(HelperLinks::source),
            BlockPos.CODEC.optionalFieldOf("destination").forGetter(HelperLinks::destination),
            BlockPos.CODEC.optionalFieldOf("mine").forGetter(HelperLinks::mine),
            BlockPos.CODEC.optionalFieldOf("collect").forGetter(HelperLinks::collect),
            DIMENSION.optionalFieldOf("dimension").forGetter(HelperLinks::dimension),
            BlockPos.CODEC.optionalFieldOf("repair").forGetter(HelperLinks::repair),
            BlockPos.CODEC.optionalFieldOf("watch").forGetter(HelperLinks::watch)
    ).apply(instance, HelperLinks::new));
    public static final StreamCodec<ByteBuf, HelperLinks> STREAM_CODEC = net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs.composite(
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), HelperLinks::source,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), HelperLinks::destination,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), HelperLinks::mine,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), HelperLinks::collect,
            ByteBufCodecs.optional(ResourceKey.streamCodec(Registries.DIMENSION)), HelperLinks::dimension,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), HelperLinks::repair,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), HelperLinks::watch,
            HelperLinks::new);

    /** Links with no watch pad. */
    public HelperLinks(Optional<BlockPos> source, Optional<BlockPos> destination, Optional<BlockPos> mine, Optional<BlockPos> collect,
                       Optional<ResourceKey<Level>> dimension, Optional<BlockPos> repair) {
        this(source, destination, mine, collect, dimension, repair, Optional.empty());
    }

    /** Links with no repair pad. */
    public HelperLinks(Optional<BlockPos> source, Optional<BlockPos> destination, Optional<BlockPos> mine, Optional<BlockPos> collect,
                       Optional<ResourceKey<Level>> dimension) {
        this(source, destination, mine, collect, dimension, Optional.empty());
    }

    /** Links with no dimension: what a drone synced to a client holds, and what a test makes. */
    public HelperLinks(Optional<BlockPos> source, Optional<BlockPos> destination, Optional<BlockPos> mine, Optional<BlockPos> collect) {
        this(source, destination, mine, collect, Optional.empty());
    }

    /** Ferry links only. */
    public HelperLinks(Optional<BlockPos> source, Optional<BlockPos> destination) {
        this(source, destination, Optional.empty(), Optional.empty());
    }

    /** Ferry or mining links. */
    public HelperLinks(Optional<BlockPos> source, Optional<BlockPos> destination, Optional<BlockPos> mine) {
        this(source, destination, mine, Optional.empty());
    }

    /** A source makes a ferry: it replaces any mine point. */
    public HelperLinks withSource(BlockPos pos) {
        return new HelperLinks(Optional.of(pos.immutable()), destination, Optional.empty(), Optional.empty(), dimension, Optional.empty(), Optional.empty());
    }

    public HelperLinks withDestination(BlockPos pos) {
        return new HelperLinks(source, Optional.of(pos.immutable()), mine, collect, dimension, repair, watch);
    }

    /** A mine point makes a miner: it replaces any source. */
    public HelperLinks withMine(BlockPos pos) {
        return new HelperLinks(Optional.empty(), destination, Optional.of(pos.immutable()), Optional.empty(), dimension, Optional.empty(), Optional.empty());
    }

    /** A collect point makes a dust collector that brings its dust to its owner: it replaces a source or mine point. */
    public HelperLinks withCollect(BlockPos pos) {
        return new HelperLinks(Optional.empty(), destination, Optional.empty(), Optional.of(pos.immutable()), dimension, Optional.empty(), Optional.empty());
    }

    /** A Charging Pad to repair round makes a repair drone: it replaces every other link, as the job needs nothing else. */
    public HelperLinks withRepair(BlockPos pad) {
        return new HelperLinks(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), dimension, Optional.of(pad.immutable()), Optional.empty());
    }

    /** A Charging Pad to watch from makes a watch drone (2026-11-19): it replaces every other link, as the job needs nothing else. */
    public HelperLinks withWatch(BlockPos pad) {
        return new HelperLinks(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), dimension, Optional.empty(), Optional.of(pad.immutable()));
    }

    /** These links, made in {@code in}. */
    public HelperLinks madeIn(ResourceKey<Level> in) {
        return new HelperLinks(source, destination, mine, collect, Optional.of(in), repair, watch);
    }

    /** Whether links made here are one more of these: no dimension is known, or it is {@code here}. Links in another dimension name other blocks. */
    public boolean fitDimension(ResourceKey<Level> here) {
        return dimension.isEmpty() || dimension.get().equals(here);
    }

    /** Whether the drone collects cloud dust for its owner. */
    public boolean collecting() {
        return collect.isPresent();
    }

    /** Whether the drone repairs the vessels round a Charging Pad (block wear PR 7). */
    public boolean repairing() {
        return repair.isPresent();
    }

    /** Whether the drone watches round a Charging Pad (the watch drone, 2026-11-19). */
    public boolean watching() {
        return watch.isPresent();
    }

    /** Whether the drone mines (a mine point) rather than ferries (a source). */
    public boolean mining() {
        return mine.isPresent();
    }

    /** A job and where it goes (a destination, or the owner for a collector; a repair or a watch needs only its pad): the drone can work. */
    public boolean complete() {
        return collect.isPresent() || repair.isPresent() || watch.isPresent() || ((source.isPresent() || mine.isPresent()) && destination.isPresent());
    }
}
