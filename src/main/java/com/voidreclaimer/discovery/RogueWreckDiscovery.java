package com.voidreclaimer.discovery;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.api.discovery.DiscoveryType;
import com.voidreclaimer.asteroid.DriftingRocks;
import com.voidreclaimer.discovery.comet.CometPath;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.RelicPick;
import com.voidreclaimer.relic.Relics;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * The {@code rogue_wreck} type (exploration phase, rogue-wreck): a small wreck drifting slowly on a straight path past the place it was
 * planned for ({@link CometPath}, nearest at the middle of the run). As it starts it picks its design from the relic designs of the level
 * no longer than {@code most_length} (or the one named by {@code design}); once a player is within {@code build_distance} of the path's
 * point it builds that wreck there from the relic designs ({@link Relics#build}, loot and all) and lifts it into a Sable body named
 * {@link #NAME}, given the path's velocity. The body stays after the run ends: it is loot, as any wreck. The Relic Scanner hears it
 * ({@link #marks}).
 *
 * @param speed         blocks a second along the path
 * @param nearest       the least the path's nearest point is from the place it was planned for
 * @param farthest      the most it is
 * @param buildDistance how near a player must be to the path's point for the wreck to be built
 * @param mostLength    the longest design that may drift, by its shape's {@code max_length}
 * @param design        the one design it drifts as, else any short enough
 */
public record RogueWreckDiscovery(double speed, double nearest, double farthest, double buildDistance, int mostLength,
                                  Optional<ResourceLocation> design) implements DiscoveryType.Settings, WreckRun {
    /** The name of a rogue wreck's Sable body. */
    public static final String NAME = "void_reclaimer:rogue_wreck";
    /** The state's key for the design chosen as the run starts. */
    static final String DESIGN = "design";
    /** The state's key for the body's id once it is built. */
    static final String BODY = "body";

    public static final double SPEED = 0.5;
    public static final double NEAREST = 48.0;
    public static final double FARTHEST = 128.0;
    public static final double BUILD_DISTANCE = 160.0;
    public static final int MOST_LENGTH = 20;

    public static final MapCodec<RogueWreckDiscovery> CODEC = RecordCodecBuilder.<RogueWreckDiscovery>mapCodec(instance -> instance.group(
            Codec.doubleRange(0.01, 100.0).optionalFieldOf("speed", SPEED).forGetter(RogueWreckDiscovery::speed),
            Codec.doubleRange(0.0, 10_000.0).optionalFieldOf("nearest", NEAREST).forGetter(RogueWreckDiscovery::nearest),
            Codec.doubleRange(0.0, 10_000.0).optionalFieldOf("farthest", FARTHEST).forGetter(RogueWreckDiscovery::farthest),
            Codec.doubleRange(1.0, 10_000.0).optionalFieldOf("build_distance", BUILD_DISTANCE).forGetter(RogueWreckDiscovery::buildDistance),
            Codec.intRange(1, 512).optionalFieldOf("most_length", MOST_LENGTH).forGetter(RogueWreckDiscovery::mostLength),
            ModCodecs.ID.optionalFieldOf("design").forGetter(RogueWreckDiscovery::design)
    ).apply(instance, RogueWreckDiscovery::new)).validate(settings -> settings.farthest() < settings.nearest()
            ? DataResult.error(() -> "a rogue wreck's farthest (" + settings.farthest() + ") is less than its nearest (" + settings.nearest() + ")")
            : DataResult.success(settings));

    @Override
    public DiscoveryType type() {
        return BuiltinDiscoveryTypes.ROGUE_WRECK.get();
    }

    @Override
    public String bodyName() {
        return NAME;
    }

    /** The run's path: worked out from the run alone, so nothing of it is saved. */
    public CometPath path(DiscoveryRun run) {
        return CometPath.plan(run.spot(), run.seed(), speed, (int) Math.max(1, (run.endTick() - run.startTick() + 19) / 20), nearest, farthest, run.startTick());
    }

    /**
     * The design a run drifts as, pure: the one named, if it is among {@code options}; else the winner by {@link RelicPick} at {@code seed}
     * among those no longer than {@code mostLength}; null with none.
     */
    @Nullable
    public static <T> T choose(long seed, List<T> options, Function<T, ResourceLocation> id, ToIntFunction<T> length, ToIntFunction<T> weight,
                               Optional<ResourceLocation> named, int mostLength) {
        if (named.isPresent()) {
            return options.stream().filter(option -> id.apply(option).equals(named.get())).findFirst().orElse(null);
        }
        return RelicPick.pick(seed, options.stream().filter(option -> length.applyAsInt(option) <= mostLength).toList(),
                option -> id.apply(option).hashCode(), weight);
    }

    @Override
    public CompoundTag start(ServerLevel level, DiscoveryRun run, Discovery entry, RandomSource random) {
        return startState(level, run, design, mostLength);
    }

    /** A wreck run's first state: the design it chose ({@link #choose}, among the level's relic designs), if any. */
    static CompoundTag startState(ServerLevel level, DiscoveryRun run, Optional<ResourceLocation> design, int mostLength) {
        CompoundTag state = new CompoundTag();
        Relics.Entry chosen = choose(run.seed(), Relics.designs(level), Relics.Entry::id, e -> e.design().shape().maxLength(),
                e -> e.design().weight(), design, mostLength);
        if (chosen != null) {
            state.putString(DESIGN, chosen.id().toString());
        }
        return state;
    }

    @Override
    public Vec3 where(ServerLevel level, DiscoveryRun run, Discovery entry) {
        ServerSubLevel body = body(level, run);
        return body != null ? DriftingRocks.where(body) : path(run).at(level.getGameTime());
    }

    @Override
    public void second(ServerLevel level, DiscoveryRun run, Discovery entry) {
        if (run.state().hasUUID(BODY)) {
            return;
        }
        Relics.Entry chosen = designOf(level, run);
        if (chosen == null) {
            return;
        }
        CometPath path = path(run);
        Vec3 point = path.at(level.getGameTime());
        if (!near(point, DiscoveryTicker.eligible(level, entry).stream().map(ServerPlayer::position).toList(), buildDistance)) {
            return;
        }
        ServerSubLevel body = build(level, run.seed(), chosen, BlockPos.containing(point), path.velocity().scale(20.0), NAME);
        if (body != null) {
            run.state().putUUID(BODY, body.getUniqueId());
        }
    }

    /** Whether any of {@code players} is within {@code distance} of {@code point}. */
    public static boolean near(Vec3 point, List<Vec3> players, double distance) {
        return players.stream().anyMatch(at -> at.distanceToSqr(point) <= distance * distance);
    }

    /**
     * Builds {@code design} about {@code middle} from {@code seed} and lifts it into a body named {@code name} going at {@code velocity} blocks a second; null,
     * with nothing written, while any of its blocks would land outside the level's height, in a chunk not loaded, or on a block not air.
     */
    @Nullable
    static ServerSubLevel build(ServerLevel level, long seed, Relics.Entry design, BlockPos middle, Vec3 velocity, String name) {
        // No locked room: a wreck that moves is no region's, so nothing could ever wake it (relic/WreckWake).
        Relics.Entry chosen = new Relics.Entry(design.id(), design.design().withLockedRoom(java.util.Optional.empty()));
        RelicField.Spot spot = new RelicField.Spot(0, 0, middle, seed, Math.floorMod(seed, Rotation.values().length));
        List<Relics.Placed> blocks = Relics.build(level.getServer(), spot, chosen);
        List<BlockPos> solid = new ArrayList<>();
        for (Relics.Placed block : blocks) {
            if (level.isOutsideBuildHeight(block.at()) || !level.hasChunkAt(block.at()) || !level.getBlockState(block.at()).isAir()) {
                return null;
            }
            if (!block.state().isAir()) {
                solid.add(block.at());
            }
        }
        if (solid.isEmpty()) {
            return null;
        }
        Relics.write(level, chosen, blocks, at -> true);
        return DriftingRocks.lift(level, solid, new DriftingRocks.Motion(new Vector3d(velocity.x, velocity.y, velocity.z), new Vector3d()), name);
    }

    /** The design the run chose as it started, if a pack still has it. */
    @Nullable
    static Relics.Entry designOf(ServerLevel level, DiscoveryRun run) {
        if (!run.state().contains(DESIGN)) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(run.state().getString(DESIGN));
        return id == null ? null : Relics.designs(level.registryAccess()).stream().filter(e -> e.id().equals(id)).findFirst().orElse(null);
    }

    /** The run's body, once built and while it is loaded. */
    @Nullable
    static ServerSubLevel body(ServerLevel level, DiscoveryRun run) {
        if (!run.state().hasUUID(BODY)) {
            return null;
        }
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        return container != null && container.getSubLevel(run.state().getUUID(BODY)) instanceof ServerSubLevel ship && !ship.isRemoved() ? ship : null;
    }

    /** Every rogue wreck body loaded in {@code level}, from runs under way or long over. */
    public static List<ServerSubLevel> bodies(ServerLevel level) {
        return DriftingRocks.named(level, NAME);
    }

    /** Every wreck body a discovery made that is loaded in {@code level}: the rogue wrecks and the surfaced ones. */
    static List<ServerSubLevel> wreckBodies(ServerLevel level) {
        List<ServerSubLevel> out = new ArrayList<>(bodies(level));
        out.addAll(DriftingRocks.named(level, WreckSurfacingDiscovery.NAME));
        return out;
    }

    /**
     * A rogue wreck the Relic Scanner hears: where it is, its longest side and its design's signal.
     *
     * @param body the body's id, or null while the run's wreck is not built
     */
    public record Heard(Vec3 at, int length, ResourceLocation signal, @Nullable UUID body) {}

    /**
     * The discoveries' wrecks of {@code level} for the Relic Scanner: each run under way of a type that builds one ({@link WreckRun}: a rogue
     * wreck, a surfacing wreck; where it is now, with its design's size and signal, built or not), then each such body no run accounts for
     * (its plot's longest side, a distress signal).
     */
    public static List<Heard> heard(ServerLevel level) {
        List<Heard> out = new ArrayList<>();
        List<UUID> counted = new ArrayList<>();
        var registry = DiscoveryTicker.registry(level);
        DiscoveryClock clock = DiscoveryClock.existing(level);
        for (DiscoveryRun run : clock == null ? List.<DiscoveryRun>of() : clock.runs()) {
            Discovery entry = registry.getOptional(run.entry()).orElse(null);
            if (entry != null && entry.settings() instanceof WreckRun) {
                Relics.Entry chosen = designOf(level, run);
                if (chosen == null) {
                    continue;
                }
                UUID id = run.state().hasUUID(BODY) ? run.state().getUUID(BODY) : null;
                if (id != null) {
                    counted.add(id);
                }
                out.add(new Heard(entry.settings().where(level, run, entry), chosen.design().shape().maxLength(), chosen.design().signal(), id));
            }
        }
        for (ServerSubLevel ship : wreckBodies(level)) {
            if (!counted.contains(ship.getUniqueId())) {
                var box = ship.getPlot().getBoundingBox();
                int longest = Math.max(box.maxX() - box.minX(), Math.max(box.maxY() - box.minY(), box.maxZ() - box.minZ())) + 1;
                out.add(new Heard(DriftingRocks.where(ship), longest, com.voidreclaimer.api.relic.RelicSignal.DISTRESS, ship.getUniqueId()));
            }
        }
        return out;
    }
}
