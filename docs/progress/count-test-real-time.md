## The-count's GameTest stops its program by what it has done (2026-11-15, tests only)
- **A red test on `main`.** `CCRealTurtleGameTests.aRealTurtleCountsWhatACloudSiphonMadeIntoTheChestBelowIt` (cc-the-count, from the T14) failed in an Omen verify that ran both suites at once: "the-count printed 2 lines, not its start and at least two counts". 601 ticks went by in 418 ms. Its stopper was CC's `sleep(8)`, which is 160 game ticks, and each call the turtle makes waits for a tick and then for CC's thread in real time. So the ticks were gone after one count. Its batch of its own (`cc_real_count`) did not help: the ticks raced ahead of the computer even with nothing beside it.
- **The fix, in the test harness:**
  - `CCRealComputerGameTests.startupUntil(command, until)` stops a program that never ends once a Lua condition holds. The condition is asked each tick, whenever the program yields, and may call `lines(path)`, the number of lines in a file. The-count's test stops once `/count.log` holds two counts. A count prints and writes its line with no yield between, so the screen then shows the start and at least two counts.
  - `CCRealComputerGameTests.pace()`, called first in the test's wait, holds the server thread 3 ms each tick, so the 600-tick timeout is at least 1.8 s of real time for CC's thread.
  - `startup(command, seconds)` keeps its meaning (its body is now `wrapped(run)`). `CCRealTurtleGameTests.startWith` takes a whole `startup.lua`.
- **The gametest skill** ("A computer needs real time") names both helpers. The T14's ledger test, not landed yet, has the same exposure and will use them.
- **Seen to fail:** it passes cold in 119 ticks, and it still fails for a broken script: 1 of 1 fault caught (`tools/fault.py`, cold), the-count's first count written without what came in: "the first count: Count 1: 15 in 1 s. Density 0.00, shaft 0 rpm."
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- The other real-computer tests that stop a program after so many seconds (`startComputer(..., seconds, ...)`: roll-call after 4 s, advisory after 3, the orbit keeper after 4, the shelter after 10) have the same exposure under load. They passed so far because their programs are short or their batches are slow. Moving each to `startupUntil` and `pace()` would close it before one of them goes red the same way. It is a test-only PR per class.
