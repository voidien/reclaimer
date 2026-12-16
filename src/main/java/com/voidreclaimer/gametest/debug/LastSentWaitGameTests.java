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
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * {@link TestPlayers.Recorder#untilLastSent} (ci-wait-helper): a wait on the last payload of a kind a test player was sent, not on any;
 * and the recorder's other readers (test-recorder).
 */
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
        TestPlayers.Recorder sent = TestPlayers.record(player, HudPanelsPayload.TYPE, DisplayScenePayload.TYPE);
        PacketDistributor.sendToPlayer(player, panels(1));
        PacketDistributor.sendToPlayer(player, panels(0));
        PacketDistributor.sendToPlayer(player, new DisplayScenePayload(new DisplayChange.ClearAll(Displays.WORLD_ID)));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(sent.everySent().size() == 3, "the test player was sent " + sent))
                .thenExecute(() -> {
                    helper.assertTrue(sent.lastSent(HudPanelsPayload.class).panels().isEmpty(),
                            "the last panels sent read as " + sent.lastSent(HudPanelsPayload.class));
                    // Every one of a kind, oldest first, and how many: another kind recorded beside it is not counted.
                    List<Integer> panelCounts = sent.all(HudPanelsPayload.class).stream().map(payload -> payload.panels().size()).toList();
                    helper.assertTrue(panelCounts.equals(List.of(1, 0)) && sent.count(HudPanelsPayload.class) == 2
                                    && sent.count(DisplayScenePayload.class) == 1 && sent.everySent().get(2) instanceof DisplayScenePayload,
                            "the recorder read panels " + panelCounts + ", " + sent.count(HudPanelsPayload.class) + " panels and "
                                    + sent.count(DisplayScenePayload.class) + " scenes, in all " + sent);
                    TestPlayers.LastSentWait<HudPanelsPayload> wait = sent.untilLastSent(helper, HudPanelsPayload.class, 5,
                            "one panel", payload -> payload.panels().size() == 1);
                    String first = wait.check(1_000);
                    helper.assertTrue(first != null && !wait.gaveUp(), "the wait passed on the first panels sent, not the last: " + first);
                    String nearly = wait.check(1_004);
                    helper.assertTrue(nearly != null && !wait.gaveUp(), "the wait gave up 4 ticks in, before its 5: " + nearly);
                    String late = wait.check(1_005);
                    helper.assertTrue(late != null && wait.gaveUp() && late.startsWith("one panel: the last of 2 HudPanelsPayload sent is ")
                                    && late.contains("gives up at 5"),
                            "at 5 ticks the wait " + (wait.gaveUp() ? "gave up" : "did not give up") + ", saying: " + late);
                    TestPlayers.LastSentWait<HudPanelsPayload> early = sent.untilLastSent(helper, HudPanelsPayload.class, 50,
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
                .thenWaitUntil(sent.untilLastSent(helper, HudPanelsPayload.class, 20, "one panel again",
                        payload -> payload.panels().size() == 1))
                .thenExecute(() -> {
                    TestPlayers.LastSentWait<HudPanelsPayload> again = sent.untilLastSent(helper, HudPanelsPayload.class, 5,
                            "one panel", payload -> payload.panels().size() == 1);
                    helper.assertTrue(again.check(2_000) == null, "with one panel sent last the wait still waits");
                    // Cleared, it has nothing: no last one of a kind, none counted.
                    sent.clear();
                    helper.assertTrue(sent.lastSent(HudPanelsPayload.class) == null && sent.count(HudPanelsPayload.class) == 0
                            && sent.everySent().isEmpty(), "cleared, the recorder still holds " + sent);
                    TestPlayers.stopRecording(player);
                    TestPlayers.remove(player);
                })
                .thenSucceed();
    }
}
