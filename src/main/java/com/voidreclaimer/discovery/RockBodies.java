package com.voidreclaimer.discovery;

import com.voidreclaimer.asteroid.DriftingRocks;
import com.voidreclaimer.discovery.comet.CometDiscovery;
import com.voidreclaimer.discovery.comet.CometHead;
import com.voidreclaimer.discovery.shower.RockShowerDiscovery;
import com.voidreclaimer.ship.MagClamps;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * Rocks a discovery makes as moving Sable bodies (a comet's head, a rock shower's rocks): set in the world, lifted with
 * {@link DriftingRocks#lift}, found again by id, and at the run's end removed or left as drifting rocks; one not loaded then is kept in
 * the discovery clock and kept as a drifting rock when it loads.
 */
public final class RockBodies {
    private RockBodies() {}

    /** Called when the mod is constructed: Sable says which ships are removed for good, and which only unload with their chunk. */
    public static void init() {
        SableEventPlatform.INSTANCE.onSubLevelContainerReady((level, container) -> {
            if (level instanceof ServerLevel server) {
                container.addObserver(new SubLevelObserver() {
                    @Override
                    public void onSubLevelRemoved(SubLevel ship, SubLevelRemovalReason reason) {
                        if (reason == SubLevelRemovalReason.REMOVED && isRunRock(ship.getName())) {
                            DiscoveryClock.of(server).removedForGood(ship.getUniqueId());
                        }
                    }
                });
            }
        });
    }

    /** Whether a ship of this name is a rock of a run under way: a finished one is renamed a drifting rock. */
    static boolean isRunRock(@Nullable String name) {
        return CometDiscovery.NAME.equals(name) || RockShowerDiscovery.NAME.equals(name);
    }

    /**
     * Sets {@code offsets} round {@code middle}, each as {@code blockAt} says, and lifts them into a ship named {@code name} moving by
     * {@code motion}; null, with nothing left in the world, if any of the place is outside the build height, not loaded or not air (never
     * set over anything), or Sable made no ship.
     */
    @Nullable
    public static ServerSubLevel form(ServerLevel level, BlockPos middle, List<BlockPos> offsets, Function<BlockPos, BlockState> blockAt,
            DriftingRocks.Motion motion, String name) {
        int reach = 0;
        for (BlockPos offset : offsets) {
            reach = Math.max(reach, Math.max(Math.abs(offset.getX()), Math.max(Math.abs(offset.getY()), Math.abs(offset.getZ()))));
        }
        BlockPos low = middle.offset(-reach, -reach, -reach);
        BlockPos high = middle.offset(reach, reach, reach);
        if (offsets.isEmpty() || level.isOutsideBuildHeight(low) || level.isOutsideBuildHeight(high) || !level.hasChunksAt(low, high)) {
            return null;
        }
        List<BlockPos> blocks = new ArrayList<>(offsets.size());
        for (BlockPos offset : offsets) {
            BlockPos pos = middle.offset(offset);
            if (!level.getBlockState(pos).isAir()) {
                return null;
            }
            blocks.add(pos);
        }
        for (int i = 0; i < blocks.size(); i++) {
            level.setBlock(blocks.get(i), blockAt.apply(offsets.get(i)), 3);
        }
        ServerSubLevel ship = DriftingRocks.lift(level, blocks, motion);
        if (ship == null) {
            blocks.forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3));
            return null;
        }
        ship.setName(name);
        return ship;
    }

    /** A push of {@code velocity} blocks a second and a tumble of up to {@code mostTumble} radians a second about a way set by {@code seed}. */
    public static DriftingRocks.Motion motion(Vec3 velocity, long seed, double mostTumble) {
        RandomSource random = RandomSource.create(seed);
        double y = random.nextDouble() * 2.0 - 1.0;
        double angle = random.nextDouble() * Math.PI * 2.0;
        double ring = Math.sqrt(1.0 - y * y);
        double tumble = random.nextDouble() * mostTumble;
        return new DriftingRocks.Motion(new Vector3d(velocity.x, velocity.y, velocity.z),
                new Vector3d(ring * Math.cos(angle), y, ring * Math.sin(angle)).mul(tumble));
    }

    /** The ship {@code id}, if it is loaded in {@code level} now and not removed. */
    @Nullable
    public static ServerSubLevel find(ServerLevel level, UUID id) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null && container.getSubLevel(id) instanceof ServerSubLevel ship && !ship.isRemoved()) {
            return ship;
        }
        return null;
    }

    /**
     * Whether {@code ship} lost its last block and Sable has yet to let it go: it is marked removed at once, but leaves its container, and
     * reaches {@link #init}'s observer, only on the container's next tick. One that unloads leaves the container as it is marked.
     */
    private static boolean isEmptied(ServerLevel level, UUID ship) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        return container != null && container.getSubLevel(ship) instanceof ServerSubLevel there && there.isRemoved();
    }

    /**
     * A run's rock at its end: it stays, renamed a drifting rock ({@link DriftingRocks#NAME}), if a player is within {@code keepWithin} or a
     * Mag Clamp holds it, else it is removed. Whether it stayed.
     */
    public static boolean finish(ServerLevel level, ServerSubLevel ship, double keepWithin) {
        if (MagClamps.isHeld(ship.getUniqueId()) || CometHead.stays(position(ship), everyone(level), keepWithin)) {
            ship.setName(DriftingRocks.NAME);
            return true;
        }
        SubLevelContainer.getContainer(level).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        DiscoveryClock.of(level).tookGone(ship.getUniqueId()); // This run is done with it.
        return false;
    }

    /**
     * A run's rock that is not loaded as the run ends (Sable put it away with its chunk): kept in the level's discovery clock until it loads,
     * then kept as a drifting rock ({@link #finishOrphans}). One removed for good during the run never loads, so it is not kept.
     */
    public static void orphan(ServerLevel level, UUID ship) {
        DiscoveryClock clock = DiscoveryClock.of(level);
        if (!clock.tookGone(ship) && !isEmptied(level, ship)) {
            clock.orphan(ship);
        }
    }

    /**
     * Each rock {@code clock} keeps for an ended run that is loaded now is let go and kept, renamed a drifting rock ({@link DriftingRocks#NAME}),
     * never removed, whoever is near and whatever holds it (n1220b-q-orphan-load-rule): Sable loads a body at view distance, past a run's
     * {@code keep_within}, and a Mag Clamp is known only once its own vessel has loaded, so the run's end rule would remove nearly every
     * one, and what was built on it. The number kept. Every call of a run's end records the rocks it cannot find, a GameTest's run's too.
     */
    public static int finishOrphans(ServerLevel level, DiscoveryClock clock) {
        int done = 0;
        for (DiscoveryClock.Orphan row : clock.orphans()) {
            ServerSubLevel ship = find(level, row.ship());
            if (ship != null) {
                clock.finished(row);
                ship.setName(DriftingRocks.NAME);
                done++;
            }
        }
        return done;
    }

    /** Where {@code ship} is in the world. */
    public static Vec3 position(ServerSubLevel ship) {
        Vector3dc at = ship.logicalPose().position();
        return new Vec3(at.x(), at.y(), at.z());
    }

    /** Where every player of {@code level} who is not spectating is. */
    public static List<Vec3> everyone(ServerLevel level) {
        return level.players().stream().filter(player -> !player.isSpectator()).map(ServerPlayer::position).toList();
    }
}
