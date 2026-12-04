package com.voidreclaimer.gametest.perf;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The Sable spike's second half, measured rather than checked: how well Sable's entity collision holds a body to a ship's deck turned
 * to any angle, as a Gravity Generator's plane field would pull it. A deck is turned, a pig (a cube, so its box's turn does not matter)
 * and an armor stand (a player's tall, thin box) are pulled onto it at normal gravity, then pushed along it, then the deck spins about
 * its own up. Each angle logs {@code FRAME <angle>: ...}. Runs only when asked: {@code tools/gametest.sh main StationFrame,bench}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StationFrameBench {
    private static final double PULL = 0.08;
    private static final double WALK = 0.2;
    private static final int SETTLE = 60;
    private static final int WALK_TICKS = 40;
    private static final int SPIN_TICKS = 100;
    private static final double SPIN = 0.15;

    private StationFrameBench() {}

    @GameTest(template = "empty", timeoutTicks = 600, batch = "frame_0")
    public static void aLevelDeckBench(GameTestHelper helper) {
        run(helper, 0, new BlockPos(305_000, 230, 3_000));
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "frame_15")
    public static void aDeckAtFifteenBench(GameTestHelper helper) {
        run(helper, 15, new BlockPos(306_000, 230, 3_000));
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "frame_60")
    public static void aDeckAtSixtyBench(GameTestHelper helper) {
        run(helper, 60, new BlockPos(306_200, 230, 3_000));
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "frame_75")
    public static void aDeckAtSeventyFiveBench(GameTestHelper helper) {
        run(helper, 75, new BlockPos(306_400, 230, 3_000));
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "frame_135")
    public static void anOverhangDeckBench(GameTestHelper helper) {
        run(helper, 135, new BlockPos(306_600, 230, 3_000));
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "frame_30")
    public static void aDeckAtThirtyBench(GameTestHelper helper) {
        run(helper, 30, new BlockPos(305_200, 230, 3_000));
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "frame_45")
    public static void aDeckAtFortyFiveBench(GameTestHelper helper) {
        run(helper, 45, new BlockPos(305_400, 230, 3_000));
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "frame_90")
    public static void aWallDeckBench(GameTestHelper helper) {
        run(helper, 90, new BlockPos(305_600, 230, 3_000));
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "frame_180")
    public static void aCeilingDeckBench(GameTestHelper helper) {
        run(helper, 180, new BlockPos(305_800, 230, 3_000));
    }

    /** What happened to one body on the deck. */
    private static final class Probe {
        final String name;
        final Entity entity;
        final List<Double> heights = new ArrayList<>();
        Vec3 walkStart;
        double walked;
        Vec3 spinLocalStart;
        boolean tracked;
        boolean trackedBefore;
        double farthest;

        Probe(String name, Entity entity) {
            this.name = name;
            this.entity = entity;
        }
    }

    private static void run(GameTestHelper helper, int degrees, BlockPos pos) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-12, -12, -12), pos.offset(12, 12, 12))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, 0, -4), pos.offset(4, 0, 4))) {
                space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 3);
            }
            var gathered = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 200, null);
            ServerSubLevel deck = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
            deck.setName("Frame deck " + degrees);
            RigidBodyHandle handle = RigidBodyHandle.of(deck);
            Vector3d centre = new Vector3d(deck.logicalPose().position());
            handle.teleport(centre, new Quaterniond().rotateX(Math.toRadians(degrees)));
            helper.runAfterDelay(5, () -> {
                Vec3 up = deck.logicalPose().transformNormal(new Vec3(0, 1, 0)).normalize();
                Vec3 middle = new Vec3(centre.x, centre.y, centre.z);
                // The deck's top face is half a block above its middle, along its up.
                Vec3 surface = middle.add(up.scale(0.5));
                Vec3 along = up.cross(new Vec3(1, 0, 0)).lengthSqr() > 1.0E-6 ? new Vec3(1, 0, 0) : new Vec3(0, 0, 1);
                Vec3 across = up.cross(along).normalize();
                List<Probe> probes = new ArrayList<>();
                probes.add(spawn(space, "pig", EntityType.PIG.create(space), surface.add(up.scale(2.0)).add(across.scale(-1.5))));
                probes.add(spawn(space, "stand", EntityType.ARMOR_STAND.create(space), surface.add(up.scale(2.5)).add(across.scale(1.5))));
                int[] tick = {0};
                Runnable[] step = new Runnable[1];
                step[0] = () -> {
                    int t = tick[0]++;
                    Vec3 upNow = deck.logicalPose().transformNormal(new Vec3(0, 1, 0)).normalize();
                    for (Probe probe : probes) {
                        Entity e = probe.entity;
                        Vec3 speed = e.getDeltaMovement().add(upNow.scale(-PULL));
                        if (t >= SETTLE && t < SETTLE + WALK_TICKS) {
                            if (t == SETTLE) {
                                probe.walkStart = e.position();
                            }
                            Vec3 tangent = speed.subtract(upNow.scale(speed.dot(upNow)));
                            speed = speed.subtract(tangent).add(across.scale(WALK));
                        }
                        e.setDeltaMovement(speed);
                        if (t >= SETTLE - 40 && t < SETTLE) {
                            probe.heights.add(e.getBoundingBox().getCenter().subtract(surface).dot(up));
                        }
                        if (t == SETTLE + WALK_TICKS) {
                            probe.walked = e.position().subtract(probe.walkStart).dot(across);
                            probe.spinLocalStart = deck.logicalPose().transformPositionInverse(e.position());
                            probe.trackedBefore = Sable.HELPER.getTrackingOrVehicleSubLevel(e) != null;
                            // Standing still on the deck before it turns: only the pull's share of its speed is kept.
                            e.setDeltaMovement(upNow.scale(Math.min(0.0, speed.dot(upNow))));
                        }
                        if (t > SETTLE + WALK_TICKS) {
                            probe.farthest = Math.max(probe.farthest, e.getBoundingBox().getCenter().subtract(new Vec3(deck.logicalPose().position().x(), deck.logicalPose().position().y(), deck.logicalPose().position().z()).add(upNow.scale(0.5))).dot(upNow));
                        }
                    }
                    if (t == SETTLE + WALK_TICKS) {
                        handle.addLinearAndAngularVelocity(new Vector3d(), new Vector3d(upNow.x, upNow.y, upNow.z).mul(SPIN));
                    }
                    if (t == SETTLE + WALK_TICKS + SPIN_TICKS) {
                        for (Probe probe : probes) {
                            probe.tracked = Sable.HELPER.getTrackingOrVehicleSubLevel(probe.entity) != null;
                            Vec3 local = deck.logicalPose().transformPositionInverse(probe.entity.position());
                            double slipped = local.subtract(probe.spinLocalStart).length();
                            double mean = probe.heights.stream().mapToDouble(Double::doubleValue).average().orElse(Double.NaN);
                            double jitter = Math.sqrt(probe.heights.stream().mapToDouble(h -> (h - mean) * (h - mean)).average().orElse(Double.NaN));
                            double rest = probe.name.equals("pig") ? 0.45 : 0.9875;
                            VoidReclaimer.LOGGER.info(String.format(Locale.ROOT,
                                    "FRAME %d %s: rests %.3f above the deck (a box on it would be %.3f), jitter %.4f; walked %.2f of %.2f; spun %.0f deg, slipped %.2f on the deck, rose to %.2f off it; tracked by Sable before %s, after %s; up %.2f %.2f %.2f",
                                    degrees, probe.name, mean, rest, jitter, probe.walked, WALK * WALK_TICKS, Math.toDegrees(SPIN * SPIN_TICKS / 20.0), slipped, probe.farthest,
                                    probe.trackedBefore, probe.tracked, up.x, up.y, up.z));
                            probe.entity.discard();
                        }
                        SubLevelContainer.getContainer(space).removeSubLevel(deck, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                        helper.succeed();
                        return;
                    }
                    // A new lambda each tick: GameTestInfo keys its tasks by the Runnable and removes the one that ran, so the same one again is lost.
                    helper.runAfterDelay(1, () -> step[0].run());
                };
                step[0].run();
            });
        });
    }

    private static Probe spawn(ServerLevel level, String name, Entity entity, Vec3 at) {
        // Weightless by deep space's own zero-G, and free to move: the pull is added to its speed each tick, as a field's is.
        entity.moveTo(at.x, at.y, at.z, 0f, 0f);
        level.addFreshEntity(entity);
        return new Probe(name, entity);
    }
}
