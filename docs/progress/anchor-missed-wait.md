## Tests: the Anchor's missed-line restart test waits for its line (2026-12-11, anchor-missed-wait)

- Red `main` follow-up: GitHub run 48859292917 on d90ee2d02 failed one job, `restart (anAnchorsMissedLineOutlivesACrash)`: the line an Anchor writes for its absent owner was not there 10 ticks after the test made its reserve low. `RestartGameTests.anAnchorsMissedLineOutlivesACrashBeforeRestart` now waits for the line, up to 100 ticks (`SpireGameTests.until`), and on a timeout says the Anchor's state, its reserve and when it last ticked, so a second failure names the cause.
- Tests: `tools/restart-test.sh main anAnchorsMissedLineOutlivesACrash` here, before the landing.
- Known issues: the cause is not proven (`docs/known-issues/anchor-missed-line-late.md`, narrowing): the guess is that the deck's block had not ticked yet in a server 57 ticks old.
- Ref: `anchor-missed-wait`, run 48859292917.

## Decisions pending (for the owner)
- None.
