package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.discovery.DiscoveryTicker;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A cloud bloom (exploration plan, item 9, {@code discovery/bloom}): it starts at the centre of the nearest cloud, and while it runs a body
 * in its cloud gathers as from a denser cloud (at most twice as dense); once it ends, as before. The test pack's {@code test_bloom} has no ramp and reaches 2048 blocks, so it is at its full
 * height at once, and comes only by command. Its own batch: a level has one clock.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CloudBloomGameTests {
    private static final ResourceLocation TEST_BLOOM = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_bloom");

    private CloudBloomGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 200, batch = "cloud_bloom")
    public static void aBloomThickensTheCloudItStartsIn(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        DiscoveryTicker.endAll(space);
        DustField field = DustField.of(space);
        // A place 100 blocks off the cloud nearest a fixed far point, so the bloom has a cloud within its search to move to.
        Vec3 far = new Vec3(1_563_000.5, 300, 0.5);
        Optional<DustField.Sighting> cloud = field.sight(far, 4096, false);
        helper.assertTrue(cloud.isPresent(), "no cloud within 4096 blocks of " + far);
        Vec3 near = cloud.get().centre().add(100, 0, 0);
        Optional<DiscoveryRun> run = DiscoveryTicker.start(space, TEST_BLOOM, near);
        helper.assertTrue(run.isPresent(), "the bloom did not start");
        Vec3 spot = run.get().spot();
        DustField.Sample sample = field.sample(spot);
        helper.assertTrue(!spot.equals(near) && sample.inCloud(), "the bloom is not at a cloud's centre: " + spot + ", " + sample);
        // Off the centre, where the cloud is thin enough that twice as dense is still under full density, so the bloom shows.
        Vec3 at = spot;
        for (int step = 0; step < 200 && field.sample(at).density() > 0.4; step++) {
            at = at.add(2, 0, 0);
        }
        Vec3 point = at;
        double thin = field.sample(point).density();
        helper.assertTrue(thin > 0.05 && thin <= 0.4, "no thin part of the cloud near its centre: " + thin + " at " + point);
        TestAreas.inLoadedArea(helper, BlockPos.containing(point), 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, point.x, point.y, point.z);
            player.addTag(TestEventListeners.RECORD_GAIN_DENSITY);
            // The gain is read at the body's box centre, a little above its feet, after the tick's move: the cloud's own density there
            // is read at the same place once the tick is over (a body can drift a little in a tick).
            try {
                TestEventListeners.GAIN_DENSITY.remove(player.getUUID());
                player.doTick();
                Double during = TestEventListeners.GAIN_DENSITY.get(player.getUUID());
                double plain = field.sample(player.getBoundingBox().getCenter()).density();
                helper.assertTrue(during != null && during > plain + 1e-3 && during <= 2.0 * plain + 1e-6,
                        "during the bloom the body gathered as at " + during + ", the cloud being " + plain);
                DiscoveryTicker.endAll(space);
                TestEventListeners.GAIN_DENSITY.remove(player.getUUID());
                player.doTick();
                Double after = TestEventListeners.GAIN_DENSITY.get(player.getUUID());
                double plainAfter = field.sample(player.getBoundingBox().getCenter()).density();
                helper.assertTrue(after != null && Math.abs(after - plainAfter) < 1e-6,
                        "after the bloom the body gathered as at " + after + ", the cloud being " + plainAfter);
            } finally {
                DiscoveryTicker.endAll(space);
                TestEventListeners.GAIN_DENSITY.remove(player.getUUID());
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }
}
