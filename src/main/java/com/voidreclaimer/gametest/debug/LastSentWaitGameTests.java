package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.marks.ProgramPanel;
import com.voidreclaimer.marks.display.DisplayChange;
import com.voidreclaimer.marks.display.Displays;
import com.voidreclaimer.network.DisplayScenePayload;
import com.voidreclaimer.network.HudPanelsPayload;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.PacketDistributor;

/** {@link TestPlayers#untilLastSent} (ci-wait-helper): a wait on the last payload of a kind a test player was sent, not on any. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LastSentWaitGameTests {
    private LastSentWaitGameTests() {}

    private static HudPanelsPayload panels(int count) {
        List<ProgramPanel> panels = new java.util.ArrayList<>();
        for (int computer = 1; computer <= count; computer++) {
            panels.add(ProgramPanel.empty(computer, "panel " + computer));
        }
        return new HudPanelsPayload(panels);
    }

    /**
     * One panel sent, then none, then a payload of another kind: a wait for one panel does not pass on the first one sent, and does not
     * take the other kind for the last; it gives up exactly {@code timeoutTicks} after its first try, naming the last one; once one panel
     * is sent again, a new wait passes at once, as a sequence's wait.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aWaitForTheLastPayloadSentPassesOnlyWhenTheLastMatchesAndGivesUpOnTime(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_401_000.5, 80, 0.5);
        List<CustomPacketPayload> sent = TestPlayers.record(player, HudPanelsPayload.TYPE, DisplayScenePayload.TYPE);
        PacketDistributor.sendToPlayer(player, panels(1));
        PacketDistributor.sendToPlayer(player, panels(0));
        PacketDistributor.sendToPlayer(player, new DisplayScenePayload(new DisplayChange.ClearAll(Displays.WORLD_ID)));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(sent.size() == 3, "the test player was sent " + sent))
                .thenExecute(() -> {
                    helper.assertTrue(TestPlayers.lastSent(sent, HudPanelsPayload.class).panels().isEmpty(),
                            "the last panels sent read as " + TestPlayers.lastSent(sent, HudPanelsPayload.class));
                    TestPlayers.LastSentWait<HudPanelsPayload> wait = TestPlayers.untilLastSent(helper, sent, HudPanelsPayload.class, 5,
                            "one panel", payload -> payload.panels().size() == 1);
                    String first = wait.check(1_000);
                    helper.assertTrue(first != null && !wait.gaveUp(), "the wait passed on the first panels sent, not the last: " + first);
                    String nearly = wait.check(1_004);
                    helper.assertTrue(nearly != null && !wait.gaveUp(), "the wait gave up 4 ticks in, before its 5: " + nearly);
                    String late = wait.check(1_005);
                    helper.assertTrue(late != null && wait.gaveUp() && late.startsWith("one panel: the last of 2 HudPanelsPayload sent is ")
                                    && late.contains("gives up at 5"),
                            "at 5 ticks the wait " + (wait.gaveUp() ? "gave up" : "did not give up") + ", saying: " + late);
                    TestPlayers.LastSentWait<HudPanelsPayload> early = TestPlayers.untilLastSent(helper, sent, HudPanelsPayload.class, 50,
                            "one panel", payload -> payload.panels().size() == 1);
                    String said = null;
                    try {
                        early.run();
                    } catch (GameTestAssertException expected) {
                        said = expected.getMessage();
                    }
                    helper.assertTrue(said != null && !early.gaveUp() && said.startsWith("one panel"),
                            "a wait whose last payload does not match " + (said == null ? "passed" : "said " + said));
                    PacketDistributor.sendToPlayer(player, panels(1));
                })
                .thenWaitUntil(TestPlayers.untilLastSent(helper, sent, HudPanelsPayload.class, 20, "one panel again",
                        payload -> payload.panels().size() == 1))
                .thenExecute(() -> {
                    TestPlayers.LastSentWait<HudPanelsPayload> again = TestPlayers.untilLastSent(helper, sent, HudPanelsPayload.class, 5,
                            "one panel", payload -> payload.panels().size() == 1);
                    helper.assertTrue(again.check(2_000) == null, "with one panel sent last the wait still waits");
                    TestPlayers.stopRecording(player);
                    TestPlayers.remove(player);
                })
                .thenSucceed();
    }
}
