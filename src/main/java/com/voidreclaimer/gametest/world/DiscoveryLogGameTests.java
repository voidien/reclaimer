package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.discovery.DiscoveryFinds;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The discovery log (discovery-log): the built-in milestone {@code found_comet}, as the game loads it from the generated data, is reached on
 * the milestone check by a player whose finds hold a comet, and not by one whose finds do not; the Codex's Comet page opens at it.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DiscoveryLogGameTests {
    private DiscoveryLogGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCometFoundReachesItsMilestone(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_562_000, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            ServerPlayer finder = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerPlayer other = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 3.5, origin.getY(), origin.getZ() + 0.5);
            try {
                finder.setData(ModAttachments.DISCOVERY_FINDS, DiscoveryFinds.NONE.with(VoidReclaimer.id("comet")));
                other.setData(ModAttachments.DISCOVERY_FINDS, DiscoveryFinds.NONE.with(VoidReclaimer.id("rock_shower")));
                helper.assertTrue(Milestones.get(helper.getLevel().registryAccess(), Milestones.FOUND_COMET) != null, "no found_comet milestone loaded");
                Replicator.checkMilestones(finder);
                Replicator.checkMilestones(other);
                helper.assertTrue(Replicator.data(finder).isUnlocked(Milestones.FOUND_COMET), "a comet found did not reach found_comet");
                helper.assertFalse(Replicator.data(other).isUnlocked(Milestones.FOUND_COMET), "found_comet reached with no comet found");
                helper.assertFalse(Replicator.data(finder).isUnlocked(Milestones.FOUND_ROCK_SHOWER), "found_rock_shower reached with only a comet found");
            } finally {
                TestPlayers.remove(finder);
                TestPlayers.remove(other);
            }
            helper.succeed();
        });
    }
}
