package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.discovery.DiscoveryFinds;
import com.voidreclaimer.discovery.DiscoveryTicker;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.replicator.MilestoneCriteria;
import com.voidreclaimer.replicator.Replicator;
import java.util.List;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A player finds a kind of discovery by coming near a run of it while it is under way ({@link DiscoveryFinds}), and the milestone criterion
 * {@code discovered} then holds for them. The test pack's {@code test_notice} (type {@code notice}) comes only by command. Its own batch: a
 * level has one clock.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DiscoveryFindsGameTests {
    private static final ResourceLocation NOTICE_ENTRY = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_notice");
    private static final ResourceLocation NOTICE_TYPE = VoidReclaimer.id("notice");

    private DiscoveryFindsGameTests() {}

    /**
     * Started beside one player, the run is found by them at once and not by one 300 blocks off; that one finds it on the clock's next second
     * once they come near. The milestone check sees the find, and the debug command lists it.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "discovery_finds")
    public static void aRunIsFoundByThePlayersNearIt(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_561_000, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer near = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerPlayer far = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 300.5, origin.getY(), origin.getZ() + 0.5);
            try {
                DiscoveryTicker.endAll(space);
                near.setData(ModAttachments.DISCOVERY_FINDS, DiscoveryFinds.NONE);
                far.setData(ModAttachments.DISCOVERY_FINDS, DiscoveryFinds.NONE);
                MilestoneCriteria.Discovered criterion = new MilestoneCriteria.Discovered(NOTICE_TYPE);
                helper.assertFalse(criterion.isReached(Replicator.context(near, Replicator.data(near))), "found before any run");

                helper.assertTrue(DiscoveryTicker.start(space, NOTICE_ENTRY, near.position()).isPresent(), "the notice did not start");
                helper.assertTrue(near.getData(ModAttachments.DISCOVERY_FINDS).types().equals(List.of(NOTICE_TYPE)),
                        "the player beside it found " + near.getData(ModAttachments.DISCOVERY_FINDS));
                helper.assertTrue(far.getData(ModAttachments.DISCOVERY_FINDS).types().isEmpty(),
                        "the player 300 blocks off found " + far.getData(ModAttachments.DISCOVERY_FINDS));
                helper.assertTrue(criterion.isReached(Replicator.context(near, Replicator.data(near))), "the milestone check does not see the find");

                var stack = near.createCommandSourceStack().withPermission(Commands.LEVEL_GAMEMASTERS);
                List<String> said = TestCommands.run(stack, "void_reclaimer debug discovery found");
                helper.assertTrue(said.equals(List.of("Found 1: " + NOTICE_TYPE)), "the command said " + said);

                far.teleportTo(origin.getX() + 200.5, origin.getY(), origin.getZ() + 0.5);
                DiscoveryTicker.second(space);
                helper.assertTrue(far.getData(ModAttachments.DISCOVERY_FINDS).types().equals(List.of(NOTICE_TYPE)),
                        "200 blocks off, the clock's second found " + far.getData(ModAttachments.DISCOVERY_FINDS));
            } finally {
                DiscoveryTicker.endAll(space);
                TestPlayers.remove(near);
                TestPlayers.remove(far);
            }
            helper.succeed();
        });
    }
}
