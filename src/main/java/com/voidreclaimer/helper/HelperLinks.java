package com.voidreclaimer.helper;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import io.netty.buffer.ByteBuf;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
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
 *
 * <p>{@code ships} is the id of the ship at each link in a ship's plot (the owner's answer {@code n1210n-q-drone-ship-ids-on-item}): the drone
 * keeps it while it flies, and its item and wreck carry it, so a drone picked up and placed again does not take a new ship that took the plot
 * for its own. Optional, saved as a list of {@code {pos, ship}}: links saved before it have none, and a list that can't be read loads as none.
 * Only places these links name are kept: a {@code with...} drops the ship of the place it sets and of every place it drops.
 *
 * <p>{@code berths} says of a link in the plot of the ship above that its block came there with a vessel a Docking Clamp holds: which vessel,
 * and where that one had it ({@link Berth}). By it the link leaves with its vessel ({@code earth/FormerShips}); without it, the link would stay
 * with a station whose block is gone. Optional and kept as {@code ships} are.
 */
public record HelperLinks(Optional<BlockPos> source, Optional<BlockPos> destination, Optional<BlockPos> mine, Optional<BlockPos> collect,
                          Optional<ResourceKey<Level>> dimension, Optional<BlockPos> repair, Optional<BlockPos> watch, Map<BlockPos, UUID> ships,
                          Map<BlockPos, Berth> berths) {
    /** A block of a docked vessel: the id that vessel had before it docked, and where the block was in its own plot then. Neither ever means another block. */
    public record Berth(UUID vessel, BlockPos at) {}

    /** A dimension's id, ours when bare (extensibility rule 9: a hand-written component says {@code "deep_space"}). */
    private static final Codec<ResourceKey<Level>> DIMENSION = ModCodecs.ID.xmap(id -> ResourceKey.create(Registries.DIMENSION, id), ResourceKey::location);
    /** One link's ship, as saved. */
    private record ShipAt(BlockPos pos, UUID ship) {
        static final Codec<ShipAt> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(ShipAt::pos),
                UUIDUtil.CODEC.fieldOf("ship").forGetter(ShipAt::ship)
        ).apply(instance, ShipAt::new));
    }

    /** The ships as a list sorted by place, so the same links always save the same; a place listed twice keeps its first ship. */
    private static final Codec<Map<BlockPos, UUID>> SHIPS = ShipAt.CODEC.listOf().xmap(
            list -> {
                Map<BlockPos, UUID> ships = new LinkedHashMap<>();
                list.forEach(at -> ships.putIfAbsent(at.pos().immutable(), at.ship()));
                return Map.copyOf(ships);
            },
            ships -> ships.entrySet().stream().sorted(Comparator.comparingLong(entry -> entry.getKey().asLong()))
                    .map(entry -> new ShipAt(entry.getKey(), entry.getValue())).toList());
    /** One link's berth, as saved. */
    private record BerthAt(BlockPos pos, UUID vessel, BlockPos at) {
        static final Codec<BerthAt> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(BerthAt::pos),
                UUIDUtil.CODEC.fieldOf("vessel").forGetter(BerthAt::vessel),
                BlockPos.CODEC.fieldOf("at").forGetter(BerthAt::at)
        ).apply(instance, BerthAt::new));
    }

    /** The berths as a list sorted by place, as the ships are. */
    private static final Codec<Map<BlockPos, Berth>> BERTHS = BerthAt.CODEC.listOf().xmap(
            list -> {
                Map<BlockPos, Berth> berths = new LinkedHashMap<>();
                list.forEach(at -> berths.putIfAbsent(at.pos().immutable(), new Berth(at.vessel(), at.at().immutable())));
                return Map.copyOf(berths);
            },
            berths -> berths.entrySet().stream().sorted(Comparator.comparingLong(entry -> entry.getKey().asLong()))
                    .map(entry -> new BerthAt(entry.getKey(), entry.getValue().vessel(), entry.getValue().at())).toList());
    private static final StreamCodec<ByteBuf, Berth> BERTH_STREAM = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Berth::vessel, BlockPos.STREAM_CODEC, Berth::at, Berth::new);
    private static final StreamCodec<ByteBuf, Map<BlockPos, Berth>> BERTHS_STREAM = ByteBufCodecs.<ByteBuf, BlockPos, Berth, HashMap<BlockPos, Berth>>map(
            HashMap::new, BlockPos.STREAM_CODEC, BERTH_STREAM).map(Map::copyOf, HashMap::new);
    private static final StreamCodec<ByteBuf, Map<BlockPos, UUID>> SHIPS_STREAM = ByteBufCodecs.<ByteBuf, BlockPos, UUID, HashMap<BlockPos, UUID>>map(
            HashMap::new, BlockPos.STREAM_CODEC, UUIDUtil.STREAM_CODEC).map(Map::copyOf, HashMap::new);
    public static final HelperLinks EMPTY = new HelperLinks(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
    public static final Codec<HelperLinks> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.optionalFieldOf("source").forGetter(HelperLinks::source),
            BlockPos.CODEC.optionalFieldOf("destination").forGetter(HelperLinks::destination),
            BlockPos.CODEC.optionalFieldOf("mine").forGetter(HelperLinks::mine),
            BlockPos.CODEC.optionalFieldOf("collect").forGetter(HelperLinks::collect),
            DIMENSION.optionalFieldOf("dimension").forGetter(HelperLinks::dimension),
            BlockPos.CODEC.optionalFieldOf("repair").forGetter(HelperLinks::repair),
            BlockPos.CODEC.optionalFieldOf("watch").forGetter(HelperLinks::watch),
            SHIPS.lenientOptionalFieldOf("ships", Map.of()).forGetter(HelperLinks::ships),
            BERTHS.lenientOptionalFieldOf("berths", Map.of()).forGetter(HelperLinks::berths)
    ).apply(instance, HelperLinks::new));
    private static final StreamCodec<ByteBuf, HelperLinks> PLACES_STREAM = net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs.composite(
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), HelperLinks::source,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), HelperLinks::destination,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), HelperLinks::mine,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), HelperLinks::collect,
            ByteBufCodecs.optional(ResourceKey.streamCodec(Registries.DIMENSION)), HelperLinks::dimension,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), HelperLinks::repair,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), HelperLinks::watch,
            HelperLinks::new);
    public static final StreamCodec<ByteBuf, HelperLinks> STREAM_CODEC = StreamCodec.composite(
            PLACES_STREAM, HelperLinks::withoutShips, SHIPS_STREAM, HelperLinks::ships, BERTHS_STREAM, HelperLinks::berths,
            (places, ships, berths) -> places.withShips(ships).withBerths(berths));

    /** Keeps only the ships and berths of the places these links name, so a saved item and its synced copy hold the same ones. */
    public HelperLinks {
        java.util.function.Predicate<BlockPos> named = pos -> names(pos, source) || names(pos, destination) || names(pos, mine) || names(pos, collect)
                || names(pos, repair) || names(pos, watch);
        ships = only(ships, named);
        berths = only(berths, named);
    }

    private static boolean names(BlockPos pos, Optional<BlockPos> link) {
        return link.isPresent() && link.get().equals(pos);
    }

    private static <T> Map<BlockPos, T> only(Map<BlockPos, T> all, java.util.function.Predicate<BlockPos> named) {
        Map<BlockPos, T> kept = new HashMap<>();
        all.forEach((pos, value) -> {
            if (named.test(pos)) {
                kept.put(pos.immutable(), value);
            }
        });
        return Map.copyOf(kept);
    }

    /** Links with none of them aboard a docked vessel. */
    public HelperLinks(Optional<BlockPos> source, Optional<BlockPos> destination, Optional<BlockPos> mine, Optional<BlockPos> collect,
                       Optional<ResourceKey<Level>> dimension, Optional<BlockPos> repair, Optional<BlockPos> watch, Map<BlockPos, UUID> ships) {
        this(source, destination, mine, collect, dimension, repair, watch, ships, Map.of());
    }

    /** Links with no ships kept. */
    public HelperLinks(Optional<BlockPos> source, Optional<BlockPos> destination, Optional<BlockPos> mine, Optional<BlockPos> collect,
                       Optional<ResourceKey<Level>> dimension, Optional<BlockPos> repair, Optional<BlockPos> watch) {
        this(source, destination, mine, collect, dimension, repair, watch, Map.of());
    }

    /** These links with {@code ships} as their ships, only of the places they name. */
    public HelperLinks withShips(Map<BlockPos, UUID> ships) {
        return new HelperLinks(source, destination, mine, collect, dimension, repair, watch, ships, berths);
    }

    /** These links with {@code berths} as their berths, only of the places they name. */
    public HelperLinks withBerths(Map<BlockPos, Berth> berths) {
        return new HelperLinks(source, destination, mine, collect, dimension, repair, watch, ships, berths);
    }

    /** These links with no ships and no berths kept. */
    public HelperLinks withoutShips() {
        return ships.isEmpty() && berths.isEmpty() ? this : new HelperLinks(source, destination, mine, collect, dimension, repair, watch);
    }

    /** Every place these links name. */
    public java.util.List<BlockPos> places() {
        java.util.List<BlockPos> places = new java.util.ArrayList<>();
        source.ifPresent(places::add);
        destination.ifPresent(places::add);
        mine.ifPresent(places::add);
        collect.ifPresent(places::add);
        repair.ifPresent(places::add);
        watch.ifPresent(places::add);
        return places;
    }

    /** {@code next} keeping these links' ships and berths of the places it still names, but for {@code set}, which is a new link. */
    private HelperLinks keepShips(HelperLinks next, BlockPos set) {
        return next.withShips(only(ships, pos -> !pos.equals(set))).withBerths(only(berths, pos -> !pos.equals(set)));
    }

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
        return keepShips(new HelperLinks(Optional.of(pos.immutable()), destination, Optional.empty(), Optional.empty(), dimension, Optional.empty(), Optional.empty()), pos);
    }

    public HelperLinks withDestination(BlockPos pos) {
        return keepShips(new HelperLinks(source, Optional.of(pos.immutable()), mine, collect, dimension, repair, watch), pos);
    }

    /** A mine point makes a miner: it replaces any source. */
    public HelperLinks withMine(BlockPos pos) {
        return keepShips(new HelperLinks(Optional.empty(), destination, Optional.of(pos.immutable()), Optional.empty(), dimension, Optional.empty(), Optional.empty()), pos);
    }

    /** A collect point makes a dust collector that brings its dust to its owner: it replaces a source or mine point. */
    public HelperLinks withCollect(BlockPos pos) {
        return keepShips(new HelperLinks(Optional.empty(), destination, Optional.empty(), Optional.of(pos.immutable()), dimension, Optional.empty(), Optional.empty()), pos);
    }

    /** A Charging Pad to repair round makes a repair drone: it replaces every other link, as the job needs nothing else. */
    public HelperLinks withRepair(BlockPos pad) {
        return keepShips(new HelperLinks(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), dimension, Optional.of(pad.immutable()), Optional.empty()), pad);
    }

    /** A Charging Pad to watch from makes a watch drone (2026-11-19): it replaces every other link, as the job needs nothing else. */
    public HelperLinks withWatch(BlockPos pad) {
        return keepShips(new HelperLinks(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), dimension, Optional.empty(), Optional.of(pad.immutable())), pad);
    }

    /** These links, made in {@code in}. */
    public HelperLinks madeIn(ResourceKey<Level> in) {
        return new HelperLinks(source, destination, mine, collect, Optional.of(in), repair, watch, ships, berths);
    }

    /** Whether links made here are one more of these: no dimension is known, or it is {@code here}. Links in another dimension name other blocks. */
    public boolean fitDimension(ResourceKey<Level> here) {
        return dimension.isEmpty() || dimension.get().equals(here);
    }

    /**
     * These links as they are once a ship has taken their drone from {@code from} to {@code to} and is a new ship there, its blocks laid
     * elsewhere (the Atmospheric Portal, {@code earth/ShipPortalTravel}): each place {@code aboard} says was the ship's is where
     * {@code lies} puts it, with {@code ship} as its ship (none for a hull that came out as loose blocks). With every link aboard they are
     * links made in {@code to}, and the drone works on. A link that stayed behind keeps them the links of the dimension they were made in:
     * the drone holds still in {@code to} ({@link #fitDimension}), and goes on once its ship has brought it back. No links stay none.
     */
    public HelperLinks crossed(java.util.function.Predicate<BlockPos> aboard, java.util.function.UnaryOperator<BlockPos> lies, Optional<UUID> ship,
                               ResourceKey<Level> from, ResourceKey<Level> to) {
        java.util.List<BlockPos> places = places();
        if (places.isEmpty()) {
            return this;
        }
        java.util.function.UnaryOperator<BlockPos> now = pos -> aboard.test(pos) ? lies.apply(pos).immutable() : pos;
        Map<BlockPos, UUID> kept = new HashMap<>();
        for (BlockPos pos : places) {
            Optional<UUID> on = aboard.test(pos) ? ship : Optional.ofNullable(ships.get(pos));
            on.ifPresent(id -> kept.put(now.apply(pos), id));
        }
        ResourceKey<Level> made = places.stream().allMatch(aboard) ? to : dimension.orElse(from);
        Map<BlockPos, Berth> berthed = new HashMap<>();
        berths.forEach((pos, berth) -> berthed.put(now.apply(pos), berth));
        return laid(now, kept, berthed, made);
    }

    /** These links with each place where {@code now} puts it, made in {@code in}, with the ships and berths of the new places. */
    public HelperLinks laid(java.util.function.UnaryOperator<BlockPos> now, Map<BlockPos, UUID> ships, Map<BlockPos, Berth> berths, ResourceKey<Level> in) {
        return new HelperLinks(source.map(now), destination.map(now), mine.map(now), collect.map(now), Optional.of(in), repair.map(now), watch.map(now), ships, berths);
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
