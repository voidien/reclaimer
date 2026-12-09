## 2026-12-09: Test harness, one shared helper runs a command and hears its chat (`readout-run-helper`)
- New harness class `gametest/TestCommands`: `hearing(line -> ...)` is a command source that hands on every line it is sent, success and failure, and tells no admins; `run(server, command)` runs a command in the overworld as a game master and gives back its lines as text; `run(stack, command)` and `heard(stack, command)` run it from a stack the test built (level, place, permission) and give back text or the lines as sent. It joins `GameTestPlacementTest.HARNESS`, and the gametest skill names it.
- Ten GameTest classes had each copied the same anonymous `CommandSource`; they use it now: `RelaysReadoutGameTests`, `SignalWordsReadoutGameTests`, `LookupTrapGameTests`, `SectionWatchGameTests` (debug), `AnchorLookGameTests`, `JumpCheckGameTests`, `SweepWhyGameTests`, `HollowLocateGameTests`, `DimensionLockGameTests` and `AeronauticsGameTests.command`. A pure refactor: every assertion, command text, permission level and source position is as it was; the ones that call the dispatcher straight (to read its result or a syntax error) keep doing so, with the shared source.
- Closes: n1209m-idea-readout-run-helper
- Tests: `tools/verify.sh` passed on 9b4176245 (build and unit tests, `GameTestPlacementTest` with the new harness class; both GameTest suites in full, main 2318 and aero 291 passed, which runs every touched class). No fault check: a pure refactor with no new behaviour to break, and the touched tests were run as they stand.
- Not seen in a client: tests only.

## Decisions pending (for the owner)
- None.
