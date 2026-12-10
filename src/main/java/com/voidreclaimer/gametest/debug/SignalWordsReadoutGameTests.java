package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.relic.SignalWords;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A signal's broken words as heard, in {@code debug signalwords} (debug-signal-words). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SignalWordsReadoutGameTests {
    private SignalWordsReadoutGameTests() {}

    /**
     * {@code debug signalwords distress 0} says only the far-heard words of the distress line, {@code 1} all of it, a closeness between
     * what the Signal Map's own {@link SignalWords} hears there; with no closeness it gives five, from 0 to 1; a kind with no words says so.
     */
    @GameTest(template = "empty")
    public static void debugSignalWordsSaysTheWordsAsHeard(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        String marked = Language.getInstance().getOrDefault(SignalWords.key(VoidReclaimer.id("distress")));
        String prefix = "void_reclaimer:distress at ";

        List<String> far = TestCommands.run(server, "void_reclaimer debug signalwords distress 0");
        helper.assertTrue(far.size() == 1 && far.get(0).startsWith(prefix + "0.00: "), "one line at 0.00: " + far);
        helper.assertTrue(far.get(0).contains("To anyone") && far.get(0).contains("Please take the seeds.") && !far.get(0).contains("receiving"),
                "from far only the marked words: " + far);

        List<String> near = TestCommands.run(server, "void_reclaimer debug signalwords void_reclaimer:distress 1");
        helper.assertTrue(near.equals(List.of(prefix + "1.00: " + marked.replace("*", ""))), "on the wreck the whole line: " + near);

        List<String> half = TestCommands.run(server, "void_reclaimer debug signalwords distress 0.5");
        helper.assertTrue(half.equals(List.of(prefix + "0.50: " + SignalWords.heard(marked, 0.5))), "at half what the map hears: " + half);

        List<String> steps = TestCommands.run(server, "void_reclaimer debug signalwords distress");
        helper.assertTrue(steps.size() == 5 && steps.get(0).equals(far.get(0)) && steps.get(4).equals(near.get(0))
                && steps.get(2).equals(half.get(0)), "five steps from 0 to 1: " + steps);

        List<String> none = TestCommands.run(server, "void_reclaimer debug signalwords void_reclaimer_test:no_such_signal 0.5");
        helper.assertTrue(none.size() == 1 && none.get(0).startsWith("No words for void_reclaimer_test:no_such_signal"), "a kind with no words: " + none);
        helper.succeed();
    }
}
