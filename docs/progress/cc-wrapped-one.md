## Tests: one wrapped startup for the CC GameTests (cc-wrapped-one)

2026-12-10, a follow-up to cc-whole-files (test helpers, standing yes). The "run in a window, write out.txt" startup Lua had three copies, which cc-whole-files had to patch the same way three times.

## What was built
- `CCRealComputerGameTests.wrapped(String run)` is now public and documented as the one copy of the wrapper: it runs `run` in a `pcall` with the terminal redirected into a window and writes `out.txt` whole (the `pcall`'s `ok result` line, the window's 40 lines, `END`).
- `CCRelayModemGameTests` lost its private copy (and a dangling javadoc left over from it) and calls the shared one.
- `CCDataDiskGameTests`' startup for the probe program goes through `wrapped`. Its program lines are the same; the copies differed only in where the program text sat. Its reader of `out.txt` now uses `CCRealComputerGameTests.read` in place of its own channel loop, with the same failure message. The class's other `read(Mount, ...)` helper reads read-only disk mounts and stays.
- No other copy under `gametest/` (grep for `window.create(term.current()`).

## Tests
- A pure refactor: no new test or fault check. Every assertion and message is unchanged. The text each program writes is unchanged, so the touched tests are the check: `tools/gametest.sh main CCRealComputer,CCRelayModem,CCDataDisk` ran green cold, and `GameTestWholeFilesTest` still passes in fastTest (one shared `fs.open` in `WRITE_WHOLE`).

## Decisions pending (for the owner)
- (decided alone, tests) The data-disk test's own `out.txt` channel loop was replaced by the shared `CCRealComputerGameTests.read` too, a fourth near-copy beside the three named.

Not seen in a client: test code only.
