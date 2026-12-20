package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.discovery.DiscoveryClock;
import com.voidreclaimer.discovery.DiscoverySky;
import com.voidreclaimer.discovery.DiscoveryTicker;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What a level tells its clients of its discoveries (discovery-hud, {@link DiscoverySky}), with the test pack's entries, which come only by
 * command: {@code test_warned} is told 60 s ahead, {@code test_notice} not at all. Its own batch: a level has one clock.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DiscoverySkyGameTests {
    private static final ResourceLocation NOTICE = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_notice");
    private static final ResourceLocation WARNED = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_warned");

    private DiscoverySkyGameTests() {}

    /** An entry inside its warning shows as coming, a run as under way at its spot, and both go as the run ends and the plan is dropped. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "discovery_sky")
    public static void theSkyTellsWhatIsComingAndWhatIsUnderWay(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        DiscoveryTicker.endAll(space);
        DiscoveryClock clock = DiscoveryClock.of(space);
        try {
            long now = space.getGameTime();
            clock.plan(WARNED, now + 40 * 20);
            clock.plan(NOTICE, now + 40 * 20);
            DiscoveryTicker.second(space);
            DiscoverySky sky = space.getData(ModAttachments.DISCOVERY_SKY);
            helper.assertTrue(sky.coming().equals(java.util.List.of(new DiscoverySky.Coming(WARNED, now + 800))),
                    "40 s ahead, only the entry told 60 s ahead is coming: " + sky);

            Vec3 spot = new Vec3(1_556_000.5, 300, 0.5);
            helper.assertTrue(DiscoveryTicker.start(space, NOTICE, spot).isPresent(), "the notice did not start");
            sky = space.getData(ModAttachments.DISCOVERY_SKY);
            helper.assertTrue(sky.under().size() == 1 && sky.under().get(0).entry().equals(NOTICE) && sky.under().get(0).where().equals(spot),
                    "the run under way is not told at its spot: " + sky);

            DiscoveryTicker.endAll(space);
            clock.forget(WARNED);
            clock.forget(NOTICE);
            DiscoveryTicker.second(space);
            sky = space.getData(ModAttachments.DISCOVERY_SKY);
            helper.assertTrue(sky.under().isEmpty() && sky.coming().stream().noneMatch(c -> c.entry().equals(WARNED)),
                    "the ended run or the dropped plan is still told: " + sky);
        } finally {
            DiscoveryTicker.endAll(space);
            clock.forget(WARNED);
        }
        helper.succeed();
    }
}
