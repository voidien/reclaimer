package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.discovery.DiscoverySky;
import com.voidreclaimer.discovery.DiscoveryTicker;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.DeepSpaceSun;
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
 * A comet's tail (exploration phase, comet-tail): while a comet passes, a body behind its head, away from the sun, gathers Comet Dust as in
 * a cloud; one on the sun's side gathers none, and once the comet has gone neither does the one behind.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CometTailGameTests {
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
}
