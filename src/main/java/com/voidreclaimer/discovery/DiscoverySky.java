package com.voidreclaimer.discovery;

import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.registry.ModAttachments;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * What a level's clients know of its discoveries, for the HUD's line and mark: the entries due within their warning (a Storm Scanner sees
 * them coming) and the runs under way with where each is now. Synced to every client in the level, never saved: the server works it out
 * afresh from the {@link DiscoveryClock} each second and sends it only when it changed. In game ticks, so a second that changes nothing
 * sends nothing. Each client keeps only what its player may see (the entry's milestone), which it reads from its own synced data.
 *
 * @param coming the entries due soon enough to warn of, soonest first
 * @param under  the runs under way
 */
public record DiscoverySky(List<Coming> coming, List<Under> under) {
    public static final DiscoverySky NONE = new DiscoverySky(List.of(), List.of());
    /** The most rows of each kind sent, so the packet stays bounded however many entries a pack adds. */
    public static final int MOST = 16;

    /**
     * An entry due soon.
     *
     * @param entry     its id in {@code void_reclaimer:discovery}
     * @param startTick the game time it is due
     */
    public record Coming(ResourceLocation entry, long startTick) {
        static final StreamCodec<ByteBuf, Coming> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Coming::entry, ByteBufCodecs.VAR_LONG, Coming::startTick, Coming::new);
    }

    /**
     * A run under way.
     *
     * @param entry     its entry's id
     * @param startTick the game time it started
     * @param endTick   the game time it ends
     * @param where     where it is now ({@code DiscoveryType.Settings#where}): its spot, unless it moves
     * @param seed      the run's seed, for a client that works out the rest of a run as the server does
     */
    public record Under(ResourceLocation entry, long startTick, long endTick, Vec3 where, long seed) {
        // Here, not in the outer class: the outer class's codec reads this one, so a codec of the outer class read here made a cycle, and
        // touching Under before DiscoverySky failed to initialise either (found by CloudBloomsTest).
        private static final StreamCodec<ByteBuf, Vec3> VEC3 = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);

        static final StreamCodec<ByteBuf, Under> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Under::entry, ByteBufCodecs.VAR_LONG, Under::startTick, ByteBufCodecs.VAR_LONG, Under::endTick,
                VEC3, Under::where, ByteBufCodecs.VAR_LONG, Under::seed, Under::new);
    }

    public static final StreamCodec<ByteBuf, DiscoverySky> STREAM_CODEC = StreamCodec.composite(
            Coming.STREAM_CODEC.apply(ByteBufCodecs.list(MOST)), DiscoverySky::coming,
            Under.STREAM_CODEC.apply(ByteBufCodecs.list(MOST)), DiscoverySky::under,
            DiscoverySky::new);

    public DiscoverySky {
        coming = List.copyOf(coming.subList(0, Math.min(MOST, coming.size())));
        under = List.copyOf(under.subList(0, Math.min(MOST, under.size())));
    }

    /**
     * What {@code next} and {@code runs} show at game time {@code now}: each entry due within its own {@code warning_seconds} (and not
     * already under way, nor due only by command), soonest first; each run whose entry is still known, at {@code where}. Pure, for the test.
     */
    public static DiscoverySky of(Map<ResourceLocation, Long> next, List<DiscoveryRun> runs, long now,
                                  java.util.function.Function<ResourceLocation, Optional<Discovery>> entries,
                                  java.util.function.BiFunction<DiscoveryRun, Discovery, Vec3> where) {
        List<Under> under = new ArrayList<>();
        for (DiscoveryRun run : runs) {
            entries.apply(run.entry()).ifPresent(entry -> under.add(new Under(run.entry(), run.startTick(), run.endTick(), where.apply(run, entry), run.seed())));
        }
        List<Coming> coming = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Long> row : next.entrySet()) {
            long due = row.getValue();
            if (due == DiscoverySchedule.NEVER || due <= now || under.stream().anyMatch(u -> u.entry().equals(row.getKey()))) {
                continue;
            }
            entries.apply(row.getKey()).filter(entry -> due - now <= (long) entry.warningSeconds() * DiscoverySchedule.TICKS_A_SECOND)
                    .ifPresent(entry -> coming.add(new Coming(row.getKey(), due)));
        }
        coming.sort(java.util.Comparator.comparingLong(Coming::startTick));
        return new DiscoverySky(coming, under);
    }

    /** Tells {@code level}'s clients of nothing, with discoveries off. */
    public static void clear(ServerLevel level) {
        if (!NONE.equals(level.getData(ModAttachments.DISCOVERY_SKY))) {
            level.setData(ModAttachments.DISCOVERY_SKY, NONE);
        }
    }

    /** Works out {@code level}'s sky from its clock and sends it to the level's clients if it changed. */
    public static void update(ServerLevel level, DiscoveryClock clock) {
        Registry<Discovery> registry = DiscoveryTicker.registry(level);
        DiscoverySky now = of(clock.next(), clock.runs(), level.getGameTime(), registry::getOptional,
                (run, entry) -> entry.settings().where(level, run, entry));
        if (!now.equals(level.getData(ModAttachments.DISCOVERY_SKY))) {
            level.setData(ModAttachments.DISCOVERY_SKY, now);
        }
    }
}
