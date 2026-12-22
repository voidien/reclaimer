package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.api.relic.RelicSignal;
import com.voidreclaimer.asteroid.DriftingRocks;
import com.voidreclaimer.discovery.DiscoveryClock;
import com.voidreclaimer.discovery.DiscoveryTicker;
import com.voidreclaimer.discovery.RogueWreckDiscovery;
import com.voidreclaimer.discovery.WreckSurfacingDiscovery;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.relic.RelicScanner;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Wreck surfacings (exploration plan item 9), with the test pack's {@code test_surfacing}: an escape pod at the centre of the cloud nearest
 * a fixed far point, the cloud thinned to 0.3 at once within 64 blocks, for 8 s. A batch of its own: a level has one clock.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WreckSurfacingGameTests {
    private static final ResourceLocation TEST = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_surfacing");

    private WreckSurfacingGameTests() {}

    private static Optional<DiscoveryRun> run(ServerLevel level) {
        return DiscoveryClock.of(level).runs().stream().filter(run -> run.entry().equals(TEST)).findFirst();
    }

    private static ServerSubLevel body(ServerLevel level) {
        List<ServerSubLevel> bodies = DriftingRocks.named(level, WreckSurfacingDiscovery.NAME);
        return bodies.isEmpty() ? null : bodies.get(0);
    }

    /**
     * Started near a cloud, the run moves to its centre; the cloud there gathers as thinned to about 0.3 while it runs; with a player near,
     * the wreck is built there as a still body named as a surfaced wreck, which the Relic Scanner marks; when the run ends the cloud is as it
     * was, and the wreck stays and is still heard.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "wreck_surfacing")
    public static void aWreckSurfacesAsItsCloudThinsAndStays(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        DiscoveryTicker.endAll(space);
        DustField field = DustField.of(space);
        Vec3 far = new Vec3(1_565_000.5, 300, 0.5);
        Optional<DustField.Sighting> cloud = field.sight(far, 4096, false);
        helper.assertTrue(cloud.isPresent(), "no cloud within 4096 blocks of " + far);
        Vec3 centre = cloud.get().centre();
        BlockPos middle = BlockPos.containing(centre);
        TestAreas.inEntityTickingArea(helper, space, middle, 10, () -> {
            DriftingRocks.named(space, WreckSurfacingDiscovery.NAME).forEach(ship -> DriftingRockGameTests.remove(space, ship));
            // Beside the wreck to come, inside the cloud.
            Vec3 at = centre.add(12, 0, 0);
            double plain = field.sample(at).density();
            helper.assertTrue(field.sample(at).inCloud() && plain > 0.05, "the test place is not in the cloud: " + plain);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
            player.addTag(TestEventListeners.RECORD_GAIN_DENSITY);
            DiscoveryRun started = DiscoveryTicker.start(space, TEST, centre.add(100, 0, 0)).orElse(null);
            helper.assertTrue(started != null, "the test surfacing did not start");
            helper.assertTrue(started.spot().distanceTo(centre) < 1e-6, "the surfacing is at " + started.spot() + ", not the cloud's centre " + centre);
            // Before its wreck is built, the scanner hears the run itself, at its spot, by its design.
            helper.assertTrue(body(space) == null, "the wreck was built before the clock's next second");
            List<RelicScanner.Mark> early = RelicScanner.scan(space, middle, 1_000);
            helper.assertTrue(early.stream().anyMatch(mark -> mark.size() == RelicScanner.Size.SMALL.ordinal()
                    && Vec3.atCenterOf(mark.at()).distanceTo(centre) < 2), "the scanner does not hear the surfacing before its wreck is built: " + early);
            TestEventListeners.GAIN_DENSITY.remove(player.getUUID());
            player.doTick();
            Double during = TestEventListeners.GAIN_DENSITY.get(player.getUUID());
            helper.assertTrue(during != null && during >= 0.3 * plain - 1e-6 && during <= 0.35 * plain,
                    "during the surfacing the body gathered as at " + during + ", the cloud being " + plain);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(body(space) != null, "no surfaced wreck yet: " + run(space)))
                    .thenExecute(() -> {
                        ServerSubLevel ship = body(space);
                        DiscoveryRun now = run(space).orElseThrow();
                        helper.assertTrue(now.state().hasUUID("body") && now.state().getUUID("body").equals(ship.getUniqueId()),
                                "the run does not hold its wreck: " + now.state());
                        helper.assertTrue(DriftingRocks.where(ship).distanceTo(centre) < 6, "the wreck is at " + DriftingRocks.where(ship) + ", not " + centre);
                        List<RelicScanner.Mark> marks = RelicScanner.scan(space, middle, 1_000);
                        helper.assertTrue(marks.stream().anyMatch(mark -> mark.size() == RelicScanner.Size.SMALL.ordinal()
                                        && mark.signal().equals(RelicSignal.DISTRESS) && Vec3.atCenterOf(mark.at()).distanceTo(DriftingRocks.where(ship)) < 2),
                                "the scanner does not mark the surfaced wreck at " + DriftingRocks.where(ship) + ": " + marks);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(run(space).isEmpty(), "the run is still under way"))
                    .thenExecute(() -> {
                        ServerSubLevel ship = body(space);
                        boolean heard = ship != null && RogueWreckDiscovery.heard(space).stream().anyMatch(h -> ship.getUniqueId().equals(h.body()));
                        TestEventListeners.GAIN_DENSITY.remove(player.getUUID());
                        player.doTick();
                        Double after = TestEventListeners.GAIN_DENSITY.get(player.getUUID());
                        // Where the body is now: it may have drifted a little over the run.
                        double cloudNow = field.sample(player.getBoundingBox().getCenter()).density();
                        if (ship != null) {
                            DriftingRockGameTests.remove(space, ship);
                        }
                        TestEventListeners.GAIN_DENSITY.remove(player.getUUID());
                        TestPlayers.remove(player);
                        helper.assertTrue(ship != null, "the surfaced wreck went when its run ended");
                        helper.assertTrue(heard, "the scanner no longer hears the wreck its run left");
                        helper.assertTrue(after != null && Math.abs(after - cloudNow) < 1e-6, "after the surfacing the body gathered as at " + after + ", the cloud being " + cloudNow);
                    })
                    .thenSucceed();
        });
    }

    /** With rock at the cloud's centre the wreck comes up beside it, still where the cloud thins, and the rock is left as it was. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "wreck_surfacing_blocked")
    public static void aWreckSurfacesBesideTheRockInItsPlace(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        DiscoveryTicker.endAll(space);
        Vec3 far = new Vec3(1_565_000.5, 300, 0.5);
        Vec3 centre = DustField.of(space).sight(far, 4096, false).orElseThrow().centre();
        BlockPos middle = BlockPos.containing(centre);
        TestAreas.inEntityTickingArea(helper, space, middle, 10, () -> {
            DriftingRocks.named(space, WreckSurfacingDiscovery.NAME).forEach(ship -> DriftingRockGameTests.remove(space, ship));
            List<BlockPos> rock = BlockPos.betweenClosedStream(middle.offset(-1, -1, -1), middle.offset(1, 1, 1)).map(BlockPos::immutable).toList();
            rock.forEach(at -> space.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState()));
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, centre.x + 8, centre.y + 8, centre.z + 8);
            helper.assertTrue(DiscoveryTicker.start(space, TEST, centre.add(100, 0, 0)).isPresent(), "the test surfacing did not start");
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(body(space) != null, "no surfaced wreck beside the rock yet: " + run(space)))
                    .thenExecute(() -> {
                        ServerSubLevel ship = body(space);
                        double away = DriftingRocks.where(ship).distanceTo(centre);
                        boolean whole = rock.stream().allMatch(at -> space.getBlockState(at).is(Blocks.STONE));
                        DriftingRockGameTests.remove(space, ship);
                        rock.forEach(at -> space.removeBlock(at, false));
                        TestPlayers.remove(player);
                        DiscoveryTicker.endAll(space);
                        // The test entry thins 64 blocks round its spot: its nearest other places are 16 off.
                        helper.assertTrue(away > 8 && away < 64, "the wreck surfaced " + away + " blocks from its spot");
                        helper.assertTrue(whole, "the surfacing took blocks of the rock in its place");
                    })
                    .thenSucceed();
        });
    }
}
