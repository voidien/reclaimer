package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestAssertException;

/**
 * Test infrastructure only: a GameTest step that throws anything but an assertion fails its own test, not the server. Vanilla's
 * {@code GameTestSequence} catches only {@link GameTestAssertException}, so a slip in a test's own code (a {@code NullPointerException}
 * in a step) took the whole GameTest server down with a crash report, and every test still to run in that suite went unrun: on
 * 2026-11-30 one did so in a verify eight minutes in. {@code GameTestStepThrowsMixin} runs each tick of a sequence through {@link #run}.
 */
public final class StepThrows {
    private StepThrows() {}

    /**
     * Runs {@code tick}; an assertion goes on as vanilla takes it, and anything else a step throws is logged with its stack and handed to
     * {@code fail} (the test's own {@code GameTestInfo.fail}), so the run names the test and goes on.
     */
    public static void run(Runnable tick, Consumer<Throwable> fail) {
        try {
            tick.run();
        } catch (GameTestAssertException assertion) {
            throw assertion;
        } catch (RuntimeException | AssertionError thrown) {
            VoidReclaimer.LOGGER.error("A GameTest step threw {}: its test fails, the run goes on", thrown.getClass().getSimpleName(), thrown);
            fail.accept(thrown);
        }
    }
}
