package com.voidreclaimer.station;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import io.netty.buffer.ByteBuf;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * The stations of a level, as the server last saw them: a station heart's name, id, Replicator speed, shares of a Station
 * Core's other perks and where it is in the world right now (a heart built into a moving ship moves with it). A level attachment, saved
 * with the level and synced to every player in it, refreshed once a second by {@link Stations}, which keeps a station whose chunk has
 * unloaded where it was last seen; the HUD markers and the Replicator's station bonus read it.
 */
public record StationList(List<Entry> stations) {
    public static final StationList EMPTY = new StationList(List.of());

    /**
     * One station: {@code assembled} is false for a heart still sitting in the world as plain blocks;
     * {@code replicatorSpeed} is its heart's Replicator progress per tick nearby (1 = no bonus); {@code shares} how much of a
     * Station Core's other perks it gives; {@code owner} the player who placed its heart, none for an older heart or one a machine
     * placed; {@code shared} the players its owner shared its HUD marker with ({@link StationShares}). A station's HUD marker shows only
     * to its owner and the players it is shared with, and to everyone with no owner ({@link #shownTo}).
     */
    public record Entry(String name, UUID id, Vec3 position, boolean assembled, double replicatorSpeed, Shares shares,
                        Optional<UUID> owner, List<UUID> shared) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("name").forGetter(Entry::name),
                UUIDUtil.CODEC.fieldOf("id").forGetter(Entry::id),
                Vec3.CODEC.fieldOf("position").forGetter(Entry::position),
                Codec.BOOL.optionalFieldOf("assembled", false).forGetter(Entry::assembled),
                Codec.DOUBLE.optionalFieldOf("replicator_speed", 1.0).forGetter(Entry::replicatorSpeed),
                Shares.CODEC.optionalFieldOf("shares", Shares.FULL).forGetter(Entry::shares),
                UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(Entry::owner),
                ModCodecs.eachOnItsOwn(UUIDUtil.CODEC, "a player a station's marker is shared with").optionalFieldOf("shared", List.of()).forGetter(Entry::shared)
        ).apply(instance, Entry::new));
        private static final StreamCodec<ByteBuf, Vec3> VEC3 = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, v -> v.x, ByteBufCodecs.DOUBLE, v -> v.y, ByteBufCodecs.DOUBLE, v -> v.z, Vec3::new);
        private static final StreamCodec<ByteBuf, Entry> UNOWNED = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Entry::name,
                UUIDUtil.STREAM_CODEC, Entry::id,
                VEC3, Entry::position,
                ByteBufCodecs.BOOL, Entry::assembled,
                ByteBufCodecs.DOUBLE, Entry::replicatorSpeed,
                Shares.STREAM_CODEC, Entry::shares,
                Entry::new);
        private static final StreamCodec<ByteBuf, Optional<UUID>> OWNER = ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC);
        private static final StreamCodec<ByteBuf, List<UUID>> SHARED = UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list());
        public static final StreamCodec<ByteBuf, Entry> STREAM_CODEC = StreamCodec.of(
                (buf, entry) -> {
                    UNOWNED.encode(buf, entry);
                    OWNER.encode(buf, entry.owner());
                    SHARED.encode(buf, entry.shared());
                },
                buf -> UNOWNED.decode(buf).withOwner(OWNER.decode(buf)).withShared(SHARED.decode(buf)));

        public Entry {
            shared = List.copyOf(shared);
        }

        /** A station with no recorded owner. */
        public Entry(String name, UUID id, Vec3 position, boolean assembled, double replicatorSpeed, Shares shares) {
            this(name, id, position, assembled, replicatorSpeed, shares, Optional.empty());
        }

        /** A station with {@code owner} as its owner, shared with no one. */
        public Entry(String name, UUID id, Vec3 position, boolean assembled, double replicatorSpeed, Shares shares, Optional<UUID> owner) {
            this(name, id, position, assembled, replicatorSpeed, shares, owner, List.of());
        }

        /** This station with {@code owner} as its owner. */
        public Entry withOwner(Optional<UUID> owner) {
            return new Entry(name, id, position, assembled, replicatorSpeed, shares, owner, shared);
        }

        /** This station shared with {@code shared}. */
        public Entry withShared(List<UUID> shared) {
            return new Entry(name, id, position, assembled, replicatorSpeed, shares, owner, shared);
        }

        /**
         * Whether the player {@code viewer} is shown this station's HUD marker: its owner is, and so is every player its owner shared it
         * with, and everyone is shown one with no owner (an older heart, or one a machine placed). In singleplayer every station placed is
         * the player's own.
         */
        public boolean shownTo(UUID viewer) {
            return owner.isEmpty() || owner.get().equals(viewer) || shared.contains(viewer);
        }
    }

    /**
     * How much of a Station Core's perks, other than the Replicator's speed, a station gives, each 0 to 1 (1 = all of it):
     * {@code droneCharge} of its Helper Drone charging, {@code seat} of its Uplink Seat perks. A list saved before these were
     * kept reads as a Core's, and the next refresh puts the real ones back.
     */
    public record Shares(double droneCharge, double seat) {
        public static final Shares FULL = new Shares(1.0, 1.0);
        public static final Codec<Shares> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.optionalFieldOf("drone_charge", 1.0).forGetter(Shares::droneCharge),
                Codec.DOUBLE.optionalFieldOf("seat", 1.0).forGetter(Shares::seat)
        ).apply(instance, Shares::new));
        public static final StreamCodec<ByteBuf, Shares> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Shares::droneCharge,
                ByteBufCodecs.DOUBLE, Shares::seat,
                Shares::new);

        public Shares {
            droneCharge = StationMath.share(droneCharge);
            seat = StationMath.share(seat);
        }

        /** The shares {@code heart} gives. */
        public static Shares of(StationHeart heart) {
            return new Shares(heart.droneChargeShare(), heart.seatShare());
        }
    }

    /** A station that cannot be read is dropped alone; its heart lists it again once the heart's chunk loads. */
    public static final Codec<StationList> CODEC = ModCodecs.eachOnItsOwn(Entry.CODEC, "A station on the station list")
            .xmap(StationList::new, StationList::stations);
    public static final StreamCodec<ByteBuf, StationList> STREAM_CODEC =
            Entry.STREAM_CODEC.apply(ByteBufCodecs.list()).map(StationList::new, StationList::stations);

    public StationList {
        stations = List.copyOf(stations);
    }

    /** The nearest station to {@code from} within {@code range} blocks, if any. */
    public Optional<Entry> nearest(Vec3 from, double range) {
        return nearest(from, range, entry -> true);
    }

    /** The nearest station to {@code from} within {@code range} blocks of those {@code which} takes, if any. */
    public Optional<Entry> nearest(Vec3 from, double range, Predicate<Entry> which) {
        return stations.stream()
                .filter(entry -> entry.position().distanceToSqr(from) <= range * range)
                .filter(which)
                .min(Comparator.comparingDouble(entry -> entry.position().distanceToSqr(from)));
    }

    /** The fastest Replicator speed among the stations within {@code range} blocks of {@code from}; 1 with none. */
    public double fastest(Vec3 from, double range) {
        return best(from, range, Entry::replicatorSpeed, 1.0);
    }

    /** The largest share of Helper Drone charging among the stations within {@code range} blocks of {@code from}; 0 with none. */
    public double droneChargeShare(Vec3 from, double range) {
        return best(from, range, entry -> entry.shares().droneCharge(), 0.0);
    }

    /** The largest share of the Uplink Seat perks among the stations within {@code range} blocks of {@code from}; 0 with none. */
    public double seatShare(Vec3 from, double range) {
        return best(from, range, entry -> entry.shares().seat(), 0.0);
    }

    /** The largest {@code value} among the stations within {@code range} blocks of {@code from}, and never less than {@code none}. */
    private double best(Vec3 from, double range, ToDoubleFunction<Entry> value, double none) {
        return stations.stream()
                .filter(entry -> entry.position().distanceToSqr(from) <= range * range)
                .mapToDouble(value)
                .reduce(none, Math::max);
    }

    /** The stations farther than {@code atLeast} blocks from {@code from}, nearest first, at most {@code count}. */
    public List<Entry> farthestFirstNearest(Vec3 from, double atLeast, int count) {
        return farthestFirstNearest(from, atLeast, count, entry -> true);
    }

    /** The stations {@code which} takes farther than {@code atLeast} blocks from {@code from}, nearest first, at most {@code count}. */
    public List<Entry> farthestFirstNearest(Vec3 from, double atLeast, int count, Predicate<Entry> which) {
        return stations.stream()
                .filter(entry -> entry.position().distanceToSqr(from) > atLeast * atLeast)
                .filter(which)
                .sorted(Comparator.comparingDouble(entry -> entry.position().distanceToSqr(from)))
                .limit(count)
                .toList();
    }
}
