package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.discovery.DiscoverySky;
import com.voidreclaimer.discovery.DiscoveryTicker;
import com.voidreclaimer.discovery.comet.CometTails;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.DustTankBlockEntity;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.IntakeBlock;
import com.voidreclaimer.hull.IntakeBlockEntity;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.DeepSpaceSun;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A comet's tail (exploration phase, comet-tail): while a comet passes, a body behind its head, away from the sun, gathers Comet Dust as in
 * a cloud; one on the sun's side gathers none, and once the comet has gone neither does the one behind.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CometTailGameTests {
    private static final int FLOWN = 70;
    /** Ticks from where the comet's way is known to the ship's start: it is built where the tail will be then, and has this long to be ready. */
    private static final int LED = 200;
    private static final ResourceLocation COMET = VoidReclaimer.id("comet");

    private CometTailGameTests() {}

    private static float comet(ServerPlayer player) {
        return player.getData(ModAttachments.DUST).get(DustKinds.COMET);
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "comet_tail")
    public static void behindTheHeadABodyGathersCometDust(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        DiscoveryTicker.endAll(space);
        Optional<DiscoveryRun> run = DiscoveryTicker.start(space, COMET, new Vec3(1_569_000.5, 300, 0.5));
        helper.assertTrue(run.isPresent(), "the comet did not start");
        Optional<DiscoverySky.Under> under = space.getData(ModAttachments.DISCOVERY_SKY).under().stream()
                .filter(each -> each.entry().equals(COMET)).findFirst();
        if (under.isEmpty()) {
            DiscoveryTicker.endAll(space);
            helper.fail("the started comet is not in the level's synced discoveries");
            return;
        }
        Vec3 head = under.get().where();
        Vec3 behind = head.subtract(DeepSpaceSun.direction().scale(40));
        Vec3 sunward = head.add(DeepSpaceSun.direction().scale(40));
        TestAreas.inLoadedArea(helper, BlockPos.containing(head), 4, () -> {
            ServerPlayer back = TestPlayers.survivalInDeepSpace(helper, behind.x, behind.y, behind.z);
            ServerPlayer front = TestPlayers.survivalInDeepSpace(helper, sunward.x, sunward.y, sunward.z);
            try {
                float backBefore = comet(back);
                float frontBefore = comet(front);
                back.doTick();
                front.doTick();
                float backGained = comet(back) - backBefore;
                float frontGained = comet(front) - frontBefore;
                helper.assertTrue(backGained > 0.0f, "40 blocks behind the head, away from the sun, the body gathered no Comet Dust");
                helper.assertTrue(frontGained == 0.0f, "40 blocks on the sun's side the body gathered " + frontGained + " Comet Dust");
                // The players leave before the comet ends, so its head, if one formed, is removed with nobody near.
                TestPlayers.remove(front);
                DiscoveryTicker.endAll(space);
                float afterEnd = comet(back);
                back.doTick();
                helper.assertTrue(comet(back) == afterEnd, "after the comet ended the body behind still gathered Comet Dust");
            } finally {
                TestPlayers.remove(back);
                TestPlayers.remove(front);
                DiscoveryTicker.endAll(space);
            }
            helper.succeed();
        });
    }

    private static Vec3 head(GameTestHelper helper, ServerLevel space) {
        return space.getData(ModAttachments.DISCOVERY_SKY).under().stream().filter(each -> each.entry().equals(COMET)).findFirst()
                .orElseThrow(() -> new net.minecraft.gametest.framework.GameTestAssertException("no comet passes")).where();
    }

    /** An Intake aboard a vessel that flies along in the tail, mouth first, puts Comet Dust in its tank (the owner's answer of 2026-12-25). */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "comet_tail_intake")
    public static void anIntakeScoopsCometDustInTheTail(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        DiscoveryTicker.endAll(space);
        helper.assertTrue(DiscoveryTicker.start(space, COMET, new Vec3(1_572_000.5, 300, 0.5)).isPresent(), "the comet did not start");
        Vec3 from = head(helper, space), tail = DeepSpaceSun.direction().scale(40);
        helper.runAfterDelay(40, () -> {
            Vec3 speed = head(helper, space).subtract(from).scale(0.5);
            helper.assertTrue(speed.length() > 5, "in two seconds the comet went from " + from + " to " + head(helper, space));
            long start = space.getGameTime() + LED;
            Vec3 there = head(helper, space).subtract(tail).add(speed.scale(LED / 20.0));
            // The middle of the ship's way, 3.5 seconds long: only the chunks round it are held.
            TestAreas.inEntityTickingArea(helper, BlockPos.containing(there.add(speed.scale(FLOWN / 40.0))), 6, () -> {
                BlockPos behind = BlockPos.containing(there);
                HeldDecks.Deck deck = HeldDecks.build(space, behind, 1, new Quaterniond().rotationTo(new Vector3d(0, 0, -1), new Vector3d(speed.x, speed.y, speed.z)), (level, above) -> {
                    level.setBlock(above, ModBlocks.DUST_TANK.get().defaultBlockState(), 3);
                    level.setBlock(above.above(), IntakeBlock.looking(ModBlocks.INTAKE.get().defaultBlockState(), Direction.UP, Direction.NORTH), 3);
                });
                PlotTicks.whenAboardTicks(helper, deck::ship, 2, () -> {
                    BlockPos tank = BlockPos.containing(deck.local(0, 0.5, 0));
                    int left = (int) (start - space.getGameTime());
                    helper.assertTrue(left > 0, "the ship was ready " + -left + " ticks after the tail came by");
                    helper.runAfterDelay(left, () -> {
                        RigidBodyHandle.of(deck.ship()).addLinearAndAngularVelocity(new Vector3d(speed.x, speed.y, speed.z), new Vector3d());
                        // What was to be scooped by each tick, by the ship's own way and the tail where it was.
                        double[] sum = new double[FLOWN + 1];
                        follow(helper, space, tank.above(), Ships.worldCentre(space, tank.above()), sum, 1, () -> {
                            float held = space.getBlockEntity(tank) instanceof DustTankBlockEntity dust ? dust.held().get(DustKinds.COMET) : -1;
                            String says = space.getBlockEntity(tank.above()) instanceof IntakeBlockEntity intake ? intake.status() + " " + intake.kind() : "gone";
                            deck.remove(space);
                            DiscoveryTicker.endAll(space);
                            // Up to 20 ticks pass before its first look and after its last, and it takes the tail as it is at a look for the whole second before.
                            double least = sum[FLOWN - 41] * 0.5, most = sum[FLOWN] * 1.5;
                            helper.assertTrue(least > 0.02 && held >= least && held <= most && says.equals(IntakeBlockEntity.SCOOPING + " " + DustKinds.COMET),
                                    "the tank has " + held + " Comet Dust, not " + least + " to " + most + ", and the Intake says " + says);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** Adds up, tick by tick, what an Intake at {@code pos} aboard was to scoop in the tail, and runs {@code then} after {@link #FLOWN} ticks. */
    private static void follow(GameTestHelper helper, ServerLevel space, BlockPos pos, Vec3 last, double[] sum, int tick, Runnable then) {
        helper.runAfterDelay(1, () -> {
            Vec3 at = Ships.worldCentre(space, pos);
            sum[tick] = sum[tick - 1] + at.distanceTo(last) * CometTails.density(space, at) * Config.INTAKE_SCOOP.get();
            if (tick == FLOWN) {
                then.run();
            } else {
                follow(helper, space, pos, at, sum, tick + 1, then);
            }
        });
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "comet_tail_intake")
    public static void noCometStays(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE);
        DiscoveryTicker.endAll(space);
        HeldDecks.removeShipsNear(space, new BlockPos(1_572_000, 300, 0), 400);
    }
}
