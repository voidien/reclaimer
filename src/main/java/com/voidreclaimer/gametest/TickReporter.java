package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GlobalTestReporter;
import net.minecraft.gametest.framework.LogTestReporter;
import net.minecraft.gametest.framework.TestReporter;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.gametest.GameTestHooks;

/**
 * Says the game tick with every GameTest failure (i020). The game's own report gives the test and the place; a flake that
 * depends on two things landing in the same tick needs the tick too, to set a failure against the log lines around it and
 * against another test's. It adds a line after the game's own and changes nothing else. On the GameTest server only:
 * {@link GameTestPack} puts it on the game bus there.
 */
public final class TickReporter implements TestReporter {
    private final TestReporter games = new LogTestReporter();

    private TickReporter() {}

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        if (GameTestHooks.isGametestServer()) {
            GlobalTestReporter.replaceWith(new TickReporter());
        }
    }

    /** The added line: the test, the game tick it failed in, and how long it had run. */
    static String line(String test, long gameTick, long ranMillis) {
        return test + " failed in game tick " + gameTick + ", " + ranMillis + " ms into the test";
    }

    @Override
    public void onTestFailed(GameTestInfo info) {
        games.onTestFailed(info);
        VoidReclaimer.LOGGER.error(line(info.getTestName(), info.getLevel().getGameTime(), info.getRunTime()));
    }

    @Override
    public void onTestSuccess(GameTestInfo info) {
        games.onTestSuccess(info);
    }

    @Override
    public void finish() {
        games.finish();
    }
}
