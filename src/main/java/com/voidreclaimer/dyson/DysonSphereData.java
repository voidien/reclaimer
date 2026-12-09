package com.voidreclaimer.dyson;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * World-wide Dyson Sphere progress, stored as a saved, synced attachment on the deep space level.
 * Satellites drive skybox tiers 1-2 and shell truss modules drive tiers 3-4, once tier 2 is reached; the two counters are kept apart.
 *
 * <p>{@code tierReached} is the highest tier the sphere has ever had, and {@link #tier} never falls below it ({@link DysonTiers#tier}).
 * {@code Dyson.set}, and so every launch, raises it to the tier the counts give once the config's thresholds are in
 * ({@link #withTierRaised}); only a lower value set outright with lower counts (a command, a test) brings it down. It is raised there and
 * not in the constructor, because a value built with placeholder thresholds (a test's {@code new DysonSphereData(123, 4, 0, 0)}) would
 * otherwise keep the tier those gave. A save written before it was kept has no {@code tier_reached}: it loads with 0, and the level's load
 * raises it to the tier its counts give under today's rule, so trusses it holds without tier 2's satellites no longer count (the owner,
 * 2026-12-08, row n1208e-dyson-old-save-tier: old saves need not keep their tier).
 *
 * <p><b>Wear (the owner, 2026-12-06):</b> satellites are kept as {@link Launch}es, each a count and the level's game time it went up at
 * (a time that survives restarts), one per minute of launching ({@link #MERGE_TICKS}) and never more than {@link #MAX_LAUNCHES}, so the
 * list stays small however long a launch line runs. {@link #satellites} is the live count, those not yet worn; {@code Dyson} drops the
 * worn ones once a minute ({@link #wornAt}, {@link #withoutWorn}), which lowers the count and never the tier reached. {@code worn}
 * counts those that wore out, so {@link #launched} is every satellite ever launched, for logs and stats. A launch with no time yet
 * ({@link #UNDATED}: one set outright by a command or test, a client's copy, and every satellite of a save written before wear) is dated
 * by {@code Dyson} with the time it is written or the level loads, so an old save's satellites live as if launched then, and none wears
 * at once.
 *
 * <p>{@code latticeStart} and {@code shellTotal} are the server's thresholds at the time of the last write, carried
 * along so clients can draw the shell without reading a config the server owns.
 *
 * @param launches     the live satellites, oldest first, each launch with the game time it went up at
 * @param worn         satellites that wore out (or, on a client, were launched and are gone)
 * @param trusses      Dyson Shell Truss Modules launched
 * @param latticeStart trusses needed for tier 3
 * @param shellTotal   trusses that complete the shell (tier 4)
 * @param tierReached  the highest tier ever reached, 0 to {@value DysonTiers#MAX_TIER}
 * @param mappingShare 0 to 1: the share of the live satellites that map signals instead of beaming light, one split for the whole
 *                     swarm, set at any Swarm Dish (the owner's answers of 2026-12-06, rows n1206d-swarm-watch and n1206f-swarm-split-where);
 *                     0, all light, for a save written before it was kept
 */
public record DysonSphereData(List<Launch> launches, long worn, long trusses, long latticeStart, long shellTotal, int tierReached,
        double mappingShare) {
    /** The time of a launch not yet dated: dated as the data is next written on the server. */
    public static final long UNDATED = Long.MIN_VALUE;
    /** Launches within this many ticks of the newest are counted with it (a minute), so the list grows by at most one a minute. */
    public static final long MERGE_TICKS = 1_200;
    /** The most launches kept: past it the two oldest merge, dated as the newer of them, so none wears sooner than it would have. */
    public static final int MAX_LAUNCHES = 1_024;

    /** Satellites launched together: {@code count} of them, at the level's game time {@code tick} ({@link #UNDATED} when not yet dated). */
    public record Launch(long tick, long count) {
        public static final Codec<Launch> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("tick").forGetter(Launch::tick),
                Codec.LONG.fieldOf("count").forGetter(Launch::count)
        ).apply(instance, Launch::new));

        public boolean dated() {
            return tick != UNDATED;
        }

        /** Whether it has worn out at {@code now}, for satellites that last {@code life} ticks (0 or less: they never wear). */
        public boolean wornAt(long now, long life) {
            return life > 0 && dated() && now - tick >= life;
        }
    }

    /**
     * {@code satellites} is the live count, written for a save to be read by an older version; this one reads {@code launches} when the
     * save has them, else counts every satellite as live and not yet dated (a save written before wear).
     */
    public static final Codec<DysonSphereData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("satellites").forGetter(DysonSphereData::satellites),
            Launch.CODEC.listOf().optionalFieldOf("launches").forGetter(data -> Optional.of(data.launches())),
            Codec.LONG.optionalFieldOf("worn", 0L).forGetter(DysonSphereData::worn),
            Codec.LONG.fieldOf("trusses").forGetter(DysonSphereData::trusses),
            Codec.LONG.fieldOf("lattice_start").forGetter(DysonSphereData::latticeStart),
            Codec.LONG.fieldOf("shell_total").forGetter(DysonSphereData::shellTotal),
            Codec.INT.optionalFieldOf("tier_reached").forGetter(data -> Optional.of(data.tierReached())),
            Codec.DOUBLE.optionalFieldOf("mapping_share", 0.0).forGetter(DysonSphereData::mappingShare)
    ).apply(instance, DysonSphereData::fromSave));

    /** A client needs only the counts and the split: its copy holds the live satellites as one launch, not dated. */
    public static final StreamCodec<ByteBuf, DysonSphereData> STREAM_CODEC = StreamCodec.of(
            (buf, data) -> {
                ByteBufCodecs.VAR_LONG.encode(buf, data.satellites());
                ByteBufCodecs.VAR_LONG.encode(buf, data.worn());
                ByteBufCodecs.VAR_LONG.encode(buf, data.trusses());
                ByteBufCodecs.VAR_LONG.encode(buf, data.latticeStart());
                ByteBufCodecs.VAR_LONG.encode(buf, data.shellTotal());
                ByteBufCodecs.VAR_INT.encode(buf, data.tierReached());
                ByteBufCodecs.DOUBLE.encode(buf, data.mappingShare());
            },
            buf -> new DysonSphereData(undated(ByteBufCodecs.VAR_LONG.decode(buf)), ByteBufCodecs.VAR_LONG.decode(buf), ByteBufCodecs.VAR_LONG.decode(buf),
                    ByteBufCodecs.VAR_LONG.decode(buf), ByteBufCodecs.VAR_LONG.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.DOUBLE.decode(buf)));

    public DysonSphereData {
        launches = tidy(launches);
        worn = Math.max(0, worn);
        trusses = Math.max(0, trusses);
        latticeStart = Math.max(1, latticeStart);
        shellTotal = Math.max(latticeStart, shellTotal);
        tierReached = DysonTiers.clampTier(tierReached);
        mappingShare = clampShare(mappingShare);
    }

    /** With all the satellites beaming light, as before the split was kept. */
    public DysonSphereData(List<Launch> launches, long worn, long trusses, long latticeStart, long shellTotal, int tierReached) {
        this(launches, worn, trusses, latticeStart, shellTotal, tierReached, 0.0);
    }

    /** A share kept between 0 and 1; anything not a number is 0. */
    public static double clampShare(double share) {
        return share > 0.0 ? Math.min(1.0, share) : 0.0;
    }

    /** The counts, with the satellites live and not yet dated. */
    public DysonSphereData(long satellites, long trusses, long latticeStart, long shellTotal, int tierReached) {
        this(undated(satellites), 0, trusses, latticeStart, shellTotal, tierReached);
    }

    /** The counts alone, with no tier reached before them. */
    public DysonSphereData(long satellites, long trusses, long latticeStart, long shellTotal) {
        this(satellites, trusses, latticeStart, shellTotal, 0);
    }

    /** As read from a save: one written before {@code tier_reached} was kept loads with 0 (the load raises it), one before wear with its satellites live. */
    private static DysonSphereData fromSave(long satellites, Optional<List<Launch>> launches, long worn, long trusses, long latticeStart, long shellTotal,
            Optional<Integer> tierReached, double mappingShare) {
        return new DysonSphereData(launches.orElseGet(() -> undated(satellites)), worn, trusses, latticeStart, shellTotal,
                tierReached.orElse(0), mappingShare);
    }

    private static List<Launch> undated(long satellites) {
        return satellites > 0 ? List.of(new Launch(UNDATED, satellites)) : List.of();
    }

    /** Launches with a count, the dated ones in time order and the undated ones last, as one. */
    private static List<Launch> tidy(List<Launch> launches) {
        List<Launch> dated = new ArrayList<>(launches.size());
        long undated = 0;
        for (Launch launch : launches) {
            if (launch.count() <= 0) {
                continue;
            }
            if (launch.dated()) {
                dated.add(launch);
            } else {
                undated = saturatedAdd(undated, launch.count());
            }
        }
        dated.sort(Comparator.comparingLong(Launch::tick));
        if (undated > 0) {
            dated.add(new Launch(UNDATED, undated));
        }
        return List.copyOf(dated);
    }

    private static long saturatedAdd(long a, long b) {
        long sum = a + b;
        return ((a ^ sum) & (b ^ sum)) < 0 ? Long.MAX_VALUE : sum;
    }

    /** Nothing launched yet, with the thresholds from the config. */
    public static DysonSphereData createDefault() {
        return new DysonSphereData(0, 0, DysonTiers.DEFAULT_LATTICE_START, DysonTiers.DEFAULT_SHELL_TOTAL);
    }

    /** The live satellites: launched and not yet worn out. */
    public long satellites() {
        long live = 0;
        for (Launch launch : launches) {
            live = saturatedAdd(live, launch.count());
        }
        return live;
    }

    /** The live satellites that map signals: the mapping share of them, rounded down. */
    public long mappingSatellites() {
        return DysonTiers.mappingSatellites(satellites(), mappingShare);
    }

    /** The live satellites that beam light: every live one the mapping share leaves. With {@link #mappingSatellites}, every live one. */
    public long lightSatellites() {
        return satellites() - mappingSatellites();
    }

    /** The mapping share set (commands, a Swarm Dish's computer), 0 to 1. */
    public DysonSphereData withMappingShare(double value) {
        return new DysonSphereData(launches, worn, trusses, latticeStart, shellTotal, tierReached, value);
    }

    /** Every satellite ever launched, live or worn out. */
    public long launched() {
        return saturatedAdd(satellites(), worn);
    }

    public int tier() {
        return DysonTiers.tier(satellites(), trusses, latticeStart, shellTotal, tierReached);
    }

    /** The tier the counts alone give, as if no tier had been reached before: below {@link #tier} when the tier reached holds it up. */
    public int countsTier() {
        return DysonTiers.tier(satellites(), trusses, latticeStart, shellTotal, 0);
    }

    /** The bonus past 51 by the light satellites alone: what a Solar Core's charge gains (the mapping ones beam none). */
    public float lightBonus() {
        return DysonTiers.swarmBonus(lightSatellites());
    }

    /** 0 to 1: the bonus past tier 2 the live satellites give ({@link DysonTiers#swarmBonus}): what the reach gains. */
    public float swarmBonus() {
        return DysonTiers.swarmBonus(satellites());
    }

    /** 0 to 1: how dense the swarm is drawn. */
    public float swarmDensity() {
        return DysonTiers.swarmDensity(satellites());
    }

    /** 0 to 1: how much of the shell is built. */
    public float shellProgress() {
        return DysonTiers.shellProgress(trusses, shellTotal);
    }

    /** 1 down to 0: how much of the star's light still reaches us. */
    public float sunlight() {
        return DysonTiers.sunlight(tier(), shellProgress());
    }

    /**
     * The live count set outright (commands, tests): more adds the difference as a launch not yet dated, fewer takes them from the oldest
     * launches first. Neither counts as worn.
     */
    public DysonSphereData withSatellites(long value) {
        long target = Math.max(0, value);
        long live = satellites();
        if (target >= live) {
            List<Launch> more = new ArrayList<>(launches);
            more.add(new Launch(UNDATED, target - live));
            return withLaunches(more, worn);
        }
        long take = live - target;
        List<Launch> left = new ArrayList<>(launches.size());
        for (Launch launch : launches) {
            long taken = Math.min(take, launch.count());
            take -= taken;
            left.add(new Launch(launch.tick(), launch.count() - taken));
        }
        return withLaunches(left, worn);
    }

    /**
     * {@code count} satellites launched at the game time {@code tick}: counted with the newest launch when it went up within a minute
     * ({@link #MERGE_TICKS}), else a launch of their own. Launches not yet dated are dated {@code tick} first ({@link #dated}).
     */
    public DysonSphereData withLaunch(long count, long tick) {
        DysonSphereData data = dated(tick);
        return count <= 0 ? data : data.withLaunches(add(new ArrayList<>(data.launches), count, tick), data.worn);
    }

    /** Every launch not yet dated, dated {@code now} (and counted with the newest, as a launch then would be). */
    public DysonSphereData dated(long now) {
        if (launches.isEmpty() || launches.getLast().dated()) {
            return this;
        }
        List<Launch> dated = new ArrayList<>(launches.subList(0, launches.size() - 1));
        return withLaunches(add(dated, launches.getLast().count(), now), worn);
    }

    private static List<Launch> add(List<Launch> launches, long count, long tick) {
        Launch newest = launches.isEmpty() ? null : launches.getLast();
        if (newest != null && tick - newest.tick() < MERGE_TICKS) {
            launches.set(launches.size() - 1, new Launch(newest.tick(), saturatedAdd(newest.count(), count)));
        } else {
            launches.add(new Launch(tick, count));
        }
        while (launches.size() > MAX_LAUNCHES) {
            Launch oldest = launches.removeFirst();
            Launch next = launches.getFirst();
            launches.set(0, new Launch(next.tick(), saturatedAdd(oldest.count(), next.count())));
        }
        return launches;
    }

    /** The launches worn out at the game time {@code now} for satellites that last {@code life} ticks (0: none ever wears), oldest first. */
    public List<Launch> wornAt(long now, long life) {
        return launches.stream().filter(launch -> launch.wornAt(now, life)).toList();
    }

    /**
     * The worn launches ({@link #wornAt}) taken out and counted as worn. Only the live count falls: the tier reached is raised first, so
     * the tier stays whatever the counts left give (the owner, 2026-12-06: wearing out never drops below a tier reached).
     */
    public DysonSphereData withoutWorn(long now, long life) {
        long gone = 0;
        List<Launch> left = new ArrayList<>(launches.size());
        for (Launch launch : launches) {
            if (launch.wornAt(now, life)) {
                gone = saturatedAdd(gone, launch.count());
            } else {
                left.add(launch);
            }
        }
        if (gone == 0) {
            return this;
        }
        DysonSphereData raised = withTierRaised();
        return new DysonSphereData(left, saturatedAdd(worn, gone), trusses, latticeStart, shellTotal, raised.tierReached, mappingShare);
    }

    private DysonSphereData withLaunches(List<Launch> value, long newWorn) {
        return new DysonSphereData(value, newWorn, trusses, latticeStart, shellTotal, tierReached, mappingShare);
    }

    public DysonSphereData withTrusses(long value) {
        return new DysonSphereData(launches, worn, value, latticeStart, shellTotal, tierReached, mappingShare);
    }

    public DysonSphereData withThresholds(long newLatticeStart, long newShellTotal) {
        return new DysonSphereData(launches, worn, trusses, newLatticeStart, newShellTotal, tierReached, mappingShare);
    }

    /** The tier reached set outright, lower too (commands, tests); {@link #tier} still never falls below what the counts give. */
    public DysonSphereData withTierReached(int value) {
        return new DysonSphereData(launches, worn, trusses, latticeStart, shellTotal, value, mappingShare);
    }

    /** The tier reached raised to the tier now, as it is saved: what {@code Dyson.set} writes. */
    public DysonSphereData withTierRaised() {
        return withTierReached(tier());
    }

    /**
     * The sphere's data as seen from {@code level}: a client in deep space sees the synced attachment, the server
     * reads it from its deep space level whichever dimension asks. {@link #createDefault} when there is none yet.
     */
    public static DysonSphereData of(Level level) {
        Level holder = level;
        if (level instanceof ServerLevel serverLevel && !ModDimensions.isDeepSpace(level)) {
            holder = serverLevel.getServer().getLevel(ModDimensions.DEEP_SPACE);
        }
        DysonSphereData data = holder == null ? null : holder.getExistingDataOrNull(ModAttachments.DYSON_SPHERE);
        return data == null ? createDefault() : data;
    }

    public static DysonSphereData of(MinecraftServer server) {
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        return space == null ? createDefault() : of(space);
    }
}
