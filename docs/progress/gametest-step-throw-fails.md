## Tests: a GameTest step that throws fails its own test, not the whole server (2026-11-30)
- **What changed:** vanilla's `GameTestSequence` catches only `GameTestAssertException`, so a slip in a test's own code (a `NullPointerException` in a step) crashed the GameTest server, and every test still to run went unrun: on 2026-11-30 one did so eight minutes into a verify (`anArmedGuestInADecksHullIsCaughtUpWithIt`, fixed by `catchup-test-speed-first`), and the verify was lost. The new `GameTestStepThrowsMixin` runs each tick of a sequence through `gametest/StepThrows.run`: an assertion goes on as vanilla takes it, and anything else is logged with its stack ("A GameTest step threw") and fails that test (`GameTestInfo.fail`), so the run names it and goes on. Tasks run at a set tick (`runAfterDelay`, `onEachTick`) were already failed so by vanilla. Test infrastructure only: the mixin touches nothing but GameTest sequences.
- **Tests:** unit `StepThrowsTest` (a step that throws fails its test and throws no further; an assertion is thrown on, failing nothing; a step that runs fails nothing). The mixin is applied as the GameTest server starts, which would stop at once if its target were gone.
- **Docs:** a row in `docs/debug-commands.md` for the log line.
- Decided alone: row `n1130y-da-step-throw-fails` (tools and tests, the trial).

Not seen in a client: test infrastructure.

## Decisions pending (for the owner)
- None.
