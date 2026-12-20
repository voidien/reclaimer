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
import com.voidreclaimer.ship.MagClamps;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * The {@code comet} type (docs/design/world-and-dust.md, "Exploration: discoveries", item 6): a pass along a {@link CometPath} planned from
 * the run's spot and seed, so nothing of it is saved but its head. While no head exists, once a second, if a player who may see it is
 * within {@code approach} of the path's point now and that place is loaded and empty, a rough ball of packed and blue ice
 * ({@link CometHead#blob}) is set there and lifted into a Sable body named {@link #NAME}, moving at the path's velocity with a slow tumble.
 * When the comet's time is over its head is removed, unless a player is within {@code keep_within} or a Mag Clamp holds it: then it stays,
 * a drifting rock.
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

    public static final CometDiscovery DEFAULTS = new CometDiscovery(6.0, 200, 600, 4, 160, 128, CometTail.DEFAULT);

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
        int reach = CometHead.reach(radius);
        BlockPos low = middle.offset(-reach, -reach, -reach);
        BlockPos high = middle.offset(reach, reach, reach);
        if (level.isOutsideBuildHeight(low) || level.isOutsideBuildHeight(high) || !level.hasChunksAt(low, high)) {
            return null;
        }
        List<BlockPos> offsets = CometHead.blob(radius, seed);
        List<BlockPos> blocks = new ArrayList<>(offsets.size());
        for (BlockPos offset : offsets) {
            BlockPos pos = middle.offset(offset);
            if (!level.getBlockState(pos).isAir()) {
                return null; // Never set over anything: it waits for the path to move on.
            }
            blocks.add(pos);
        }
        for (int i = 0; i < blocks.size(); i++) {
            level.setBlock(blocks.get(i), (CometHead.blue(offsets.get(i), seed) ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).defaultBlockState(), 3);
        }
        ServerSubLevel ship = DriftingRocks.lift(level, blocks, motion(path, seed));
        if (ship == null) {
            blocks.forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3));
            return null;
        }
        ship.setName(NAME);
        return ship;
    }

    /** The head's push, the path's velocity in blocks a second, and its tumble, up to {@link #MOST_TUMBLE} about a way set by {@code seed}. */
    static DriftingRocks.Motion motion(CometPath path, long seed) {
        Vec3 velocity = path.velocity().scale(20.0);
        RandomSource random = RandomSource.create(seed ^ TUMBLE_SALT);
        double y = random.nextDouble() * 2.0 - 1.0;
        double angle = random.nextDouble() * Math.PI * 2.0;
        double ring = Math.sqrt(1.0 - y * y);
        double tumble = random.nextDouble() * MOST_TUMBLE;
        return new DriftingRocks.Motion(new Vector3d(velocity.x, velocity.y, velocity.z),
                new Vector3d(ring * Math.cos(angle), y, ring * Math.sin(angle)).mul(tumble));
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
        ServerSubLevel ship = head(level, run);
        if (ship == null) {
            return; // Never formed, or put away with its chunk: then it stays where it was left (docs/known-issues).
        }
        if (MagClamps.isHeld(ship.getUniqueId()) || CometHead.stays(position(ship), everyone(level), keepWithin)) {
            ship.setName(DriftingRocks.NAME);
        } else {
            SubLevelContainer.getContainer(level).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
    }

    /** The run's head, if it formed and is loaded here now. */
    @Nullable
    public static ServerSubLevel head(ServerLevel level, DiscoveryRun run) {
        if (!run.state().hasUUID(HEAD)) {
            return null;
        }
        UUID id = run.state().getUUID(HEAD);
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null && container.getSubLevel(id) instanceof ServerSubLevel ship && !ship.isRemoved()) {
            return ship;
        }
        return null;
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
        Vector3dc at = ship.logicalPose().position();
        return new Vec3(at.x(), at.y(), at.z());
    }

    private static List<Vec3> everyone(ServerLevel level) {
        return level.players().stream().filter(player -> !player.isSpectator()).map(ServerPlayer::position).toList();
    }
}
