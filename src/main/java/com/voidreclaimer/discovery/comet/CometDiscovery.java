package com.voidreclaimer.discovery.comet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.api.discovery.DiscoveryType;
import com.voidreclaimer.asteroid.DriftingRocks;
import com.voidreclaimer.discovery.BuiltinDiscoveryTypes;
import com.voidreclaimer.discovery.DiscoveryTicker;
import com.voidreclaimer.discovery.RockBodies;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The {@code comet} type (docs/design/world-and-dust.md, "Exploration: discoveries", item 6): a pass along a {@link CometPath} planned from
 * the run's spot and seed, so nothing of it is saved but its head. While no head exists, once a second, if a player who may see it is
 * within {@code approach} of the path's point now and that place is loaded and empty, a rough ball of packed and blue ice
 * ({@link CometHead#blob}) is set there and lifted into a Sable body named {@link #NAME}, moving at the path's velocity with a slow tumble.
 * When the comet's time is over its head is removed, unless a player is within {@code keep_within} or a Mag Clamp holds it: then it stays,
 * a drifting rock. A head Sable has put away with its chunk then is kept as a drifting rock when it loads again ({@link RockBodies#finishOrphans}).
 *
 * @param speed      blocks a second along the path
 * @param nearest    the pass's nearest point to the planning player, at mid-pass, at least this far
 * @param farthest   and at most this far
 * @param radius     the head's radius in blocks (each of its axes 0.8 to 1.2 of it, by the run's seed)
 * @param approach   how near a player who may see it comes to the path's point now for the head to form
 * @param keepWithin how near a player is to the head, when its time is over, for it to stay
 * @param tail       the tail behind the head, away from the sun: a moving cloud of Comet Dust ({@link CometTails})
 */
public record CometDiscovery(double speed, double nearest, double farthest, double radius, double approach, double keepWithin,
        CometTail tail)
        implements DiscoveryType.Settings {
    /** The name a comet's head goes by, as a ship. */
    public static final String NAME = "void_reclaimer:comet_head";
    /** The head's fastest tumble, in radians a second: a drifting rock's, one turn a minute. */
    static final double MOST_TUMBLE = DriftingRocks.MOST_TUMBLE;
    static final String HEAD = "head";
    static final String HEAD_AT = "head_at";
    private static final long TUMBLE_SALT = 0x7E3B_1E00_C03EL;

    public static final CometDiscovery DEFAULTS = new CometDiscovery(10.0, 200, 600, 4, 160, 128, CometTail.DEFAULT);

    public static final MapCodec<CometDiscovery> CODEC = RecordCodecBuilder.<CometDiscovery>mapCodec(instance -> instance.group(
            Codec.doubleRange(0.01, 1000).optionalFieldOf("speed", DEFAULTS.speed).forGetter(CometDiscovery::speed),
            Codec.doubleRange(0, 100_000).optionalFieldOf("nearest", DEFAULTS.nearest).forGetter(CometDiscovery::nearest),
            Codec.doubleRange(0, 100_000).optionalFieldOf("farthest", DEFAULTS.farthest).forGetter(CometDiscovery::farthest),
            Codec.doubleRange(1, 16).optionalFieldOf("radius", DEFAULTS.radius).forGetter(CometDiscovery::radius),
            Codec.doubleRange(1, 1024).optionalFieldOf("approach", DEFAULTS.approach).forGetter(CometDiscovery::approach),
            Codec.doubleRange(0, 1024).optionalFieldOf("keep_within", DEFAULTS.keepWithin).forGetter(CometDiscovery::keepWithin),
            CometTail.CODEC.optionalFieldOf("tail", DEFAULTS.tail).forGetter(CometDiscovery::tail)
    ).apply(instance, CometDiscovery::new)).validate(comet -> comet.farthest >= comet.nearest ? DataResult.success(comet)
            : DataResult.error(() -> "a comet's farthest pass " + comet.farthest + " is nearer than its nearest " + comet.nearest));

    @Override
    public DiscoveryType type() {
        return BuiltinDiscoveryTypes.COMET.get();
    }

    /** The run's pass, worked out again from the run and its entry. */
    public CometPath path(DiscoveryRun run, Discovery entry) {
        return CometPath.plan(run.spot(), run.seed(), speed, entry.durationSeconds(), nearest, farthest, run.startTick());
    }

    @Override
    public void second(ServerLevel level, DiscoveryRun run, Discovery entry) {
        CompoundTag state = run.state();
        if (state.hasUUID(HEAD)) {
            ServerSubLevel ship = head(level, run);
            if (ship != null) {
                remember(state, ship);
            }
            return;
        }
        CometPath path = path(run, entry);
        Vec3 point = path.at(level.getGameTime());
        List<Vec3> eligible = DiscoveryTicker.eligible(level, entry).stream().map(Entity::position).toList();
        if (!CometHead.forms(point, eligible, everyone(level), approach, radius)) {
            return;
        }
        ServerSubLevel ship = form(level, BlockPos.containing(point), path, run.seed());
        if (ship != null) {
            state.putUUID(HEAD, ship.getUniqueId());
            remember(state, ship);
        }
    }

    /** Sets the head's ice round {@code middle} and lifts it; null, with nothing left in the world, if the place is not loaded and empty or Sable made no ship. */
    @Nullable
    ServerSubLevel form(ServerLevel level, BlockPos middle, CometPath path, long seed) {
        return RockBodies.form(level, middle, CometHead.blob(radius, seed),
                offset -> (CometHead.blue(offset, seed) ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).defaultBlockState(), motion(path, seed), NAME);
    }

    /** The head's push, the path's velocity in blocks a second, and its tumble, up to {@link #MOST_TUMBLE} about a way set by {@code seed}. */
    static DriftingRocks.Motion motion(CometPath path, long seed) {
        return RockBodies.motion(path.velocity().scale(20.0), seed ^ TUMBLE_SALT, MOST_TUMBLE);
    }

    @Override
    public Vec3 where(ServerLevel level, DiscoveryRun run, Discovery entry) {
        ServerSubLevel ship = head(level, run);
        if (ship != null) {
            return position(ship);
        }
        CompoundTag state = run.state();
        if (state.contains(HEAD_AT, CompoundTag.TAG_COMPOUND)) {
            CompoundTag at = state.getCompound(HEAD_AT);
            return new Vec3(at.getDouble("x"), at.getDouble("y"), at.getDouble("z"));
        }
        return path(run, entry).at(level.getGameTime());
    }

    @Override
    public void end(ServerLevel level, DiscoveryRun run, Discovery entry) {
        if (!run.state().hasUUID(HEAD)) {
            return; // Never formed.
        }
        ServerSubLevel ship = head(level, run);
        if (ship == null) {
            RockBodies.orphan(level, run.state().getUUID(HEAD)); // Put away with its chunk: kept as a drifting rock when it loads.
            return;
        }
        RockBodies.finish(level, ship, keepWithin);
    }

    /** The run's head, if it formed and is loaded here now. */
    @Nullable
    public static ServerSubLevel head(ServerLevel level, DiscoveryRun run) {
        if (!run.state().hasUUID(HEAD)) {
            return null;
        }
        return RockBodies.find(level, run.state().getUUID(HEAD));
    }

    private static void remember(CompoundTag state, ServerSubLevel ship) {
        Vec3 at = position(ship);
        CompoundTag tag = new CompoundTag();
        tag.putDouble("x", at.x);
        tag.putDouble("y", at.y);
        tag.putDouble("z", at.z);
        state.put(HEAD_AT, tag);
    }

    private static Vec3 position(ServerSubLevel ship) {
        return RockBodies.position(ship);
    }

    private static List<Vec3> everyone(ServerLevel level) {
        return RockBodies.everyone(level);
    }
}
