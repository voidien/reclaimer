package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.discovery.DiscoveryClock;
import com.voidreclaimer.discovery.DiscoverySchedule;
import com.voidreclaimer.discovery.DiscoveryTicker;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Discoveries (exploration phase, discovery-registry), with the test pack's {@code notice} entry, which comes only by command. A batch each:
 * a level has one clock, and the listeners' switches are shared.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DiscoveryGameTests {
    private static final ResourceLocation NOTICE = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_notice");
    private static final ResourceLocation GONE = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "gone_from_every_pack");

    private DiscoveryGameTests() {}

    private static void resetListeners() {
        TestEventListeners.DISCOVERY_LOG.clear();
        TestEventListeners.DISCOVERY_MOVE_TO = null;
        TestEventListeners.DISCOVERY_REFUSE = false;
    }

    private static boolean running(ServerLevel level, ResourceLocation id) {
        return DiscoveryClock.of(level).runs().stream().anyMatch(run -> run.entry().equals(id));
    }

    /** Started by the debug command where it runs: the start event fires, its player is told, and the clock ends it at its end tick. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "discovery_command")
    public static void aNoticeStartedByCommandTellsItsPlayerAndEndsOnTime(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_555_000, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            resetListeners();
            DiscoveryTicker.endAll(space);
            TestEventListeners.DISCOVERY_LOG.clear();
            var chat = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
            CommandSourceStack stack = space.getServer().createCommandSourceStack().withLevel(space).withPosition(player.position())
                    .withPermission(Commands.LEVEL_GAMEMASTERS);
            List<String> said = TestCommands.run(stack, "void_reclaimer debug discovery start void_reclaimer_test:test_notice");
            helper.assertTrue(said.size() == 1 && said.get(0).startsWith("Started " + NOTICE), "the command said " + said);
            helper.assertTrue(running(space, NOTICE), "no run under way: " + DiscoveryClock.of(space).runs());
            DiscoveryRun run = DiscoveryClock.of(space).runs().stream().filter(r -> r.entry().equals(NOTICE)).findFirst().orElseThrow();
            helper.assertTrue(run.endTick() - run.startTick() == 2L * DiscoverySchedule.TICKS_A_SECOND, "it lasts " + (run.endTick() - run.startTick()) + " ticks");
            helper.assertTrue(TestEventListeners.DISCOVERY_LOG.equals(List.of("start " + NOTICE + " at 1555000 300 0")),
                    "the events were " + TestEventListeners.DISCOVERY_LOG);
            helper.assertTrue(chat.stream().anyMatch(packet -> ((ClientboundSystemChatPacket) packet).content().getString().equals("A test notice has begun")),
                    "the player was not told: " + chat);
            List<String> listed = TestCommands.run(stack, "void_reclaimer debug discovery list");
            helper.assertTrue(listed.stream().anyMatch(line -> line.startsWith("under way: " + NOTICE)), "list said " + listed);
            helper.runAfterDelay(80, () -> {
                TestPlayers.stopRecording(player);
                helper.assertFalse(running(space, NOTICE), "still under way after its end tick: " + DiscoveryClock.of(space).runs());
                helper.assertTrue(TestEventListeners.DISCOVERY_LOG.equals(List.of("start " + NOTICE + " at 1555000 300 0", "end " + NOTICE)),
                        "the events were " + TestEventListeners.DISCOVERY_LOG);
                Long next = DiscoveryClock.of(space).next().get(NOTICE);
                helper.assertTrue(next != null && next == DiscoverySchedule.NEVER, "an entry of 0 seconds was planned for " + next);
                TestPlayers.remove(player);
                resetListeners();
                helper.succeed();
            });
        });
    }

    /** With {@code discovery.rateScale} at 0 no discovery is planned, one already planned included; with it back above 0 each is planned again. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "discovery_rate")
    public static void discoveriesComeAgainOnceTheRateIsBackAboveZero(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        // The pack's one entry that comes by itself, years apart: it sets the mod's own to 0 seconds, so none comes during a test.
        ResourceLocation timed = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_timed");
        double before = Config.DISCOVERY_RATE_SCALE.get();
        try {
            Config.DISCOVERY_RATE_SCALE.set(1.0);
            DiscoveryClock.of(space).plan(timed, space.getGameTime() + 1_000L);
            Config.DISCOVERY_RATE_SCALE.set(0.0);
            DiscoveryTicker.second(space);
            Long off = DiscoveryClock.of(space).next().get(timed);
            helper.assertTrue(off != null && off == DiscoverySchedule.NEVER, "at a rate of 0 it is still planned for " + off);
            Config.DISCOVERY_RATE_SCALE.set(1.0);
            DiscoveryTicker.second(space);
            Long back = DiscoveryClock.of(space).next().get(timed);
            helper.assertTrue(back != null && back > space.getGameTime(), "with the rate back it is planned for " + back);
        } finally {
            Config.DISCOVERY_RATE_SCALE.set(before);
        }
        helper.succeed();
    }

    /** A listener moves a start or cancels it, the end command ends a run, and a saved row no pack has is kept and never started. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "discovery_listeners")
    public static void aListenerMovesOrRefusesAStartAndARowNoPackHasIsKept(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        DiscoveryTicker.endAll(space);
        resetListeners();
        Vec3 moved = new Vec3(1_555_100.5, 310, 20.5);
        try {
            TestEventListeners.DISCOVERY_MOVE_TO = moved;
            var run = DiscoveryTicker.start(space, NOTICE, new Vec3(1_555_000, 300, 0));
            helper.assertTrue(run.isPresent() && run.get().spot().equals(moved), "the spot was not moved: " + run);
            CommandSourceStack stack = space.getServer().createCommandSourceStack().withLevel(space).withPermission(Commands.LEVEL_GAMEMASTERS);
            List<String> said = TestCommands.run(stack, "void_reclaimer debug discovery end");
            helper.assertTrue(said.equals(List.of("Ended 1 discovery run")), "end said " + said);
            helper.assertFalse(running(space, NOTICE), "the end command left it");
            helper.assertTrue(TestEventListeners.DISCOVERY_LOG.equals(List.of("start " + NOTICE + " at 1555100 310 20", "end " + NOTICE)),
                    "the events were " + TestEventListeners.DISCOVERY_LOG);

            TestEventListeners.DISCOVERY_MOVE_TO = null;
            TestEventListeners.DISCOVERY_REFUSE = true;
            helper.assertTrue(DiscoveryTicker.start(space, NOTICE, Vec3.ZERO).isEmpty(), "a refused start started");
            helper.assertFalse(running(space, NOTICE), "a refused start left a run");

            DiscoveryClock.of(space).plan(GONE, 0L);
            DiscoveryTicker.second(space);
            helper.assertTrue(Long.valueOf(0L).equals(DiscoveryClock.of(space).next().get(GONE)), "the row no pack has was changed or dropped: "
                    + DiscoveryClock.of(space).next());
            helper.assertFalse(running(space, GONE), "a row no pack has was started");
            List<String> listed = TestCommands.run(stack, "void_reclaimer debug discovery list");
            helper.assertTrue(listed.contains("kept: " + GONE + ", no pack has it, never started"), "list said " + listed);
        } finally {
            DiscoveryClock.of(space).forget(GONE);
            DiscoveryTicker.endAll(space);
            resetListeners();
        }
        helper.succeed();
    }
}
