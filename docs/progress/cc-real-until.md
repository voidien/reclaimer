## Tests: the real-computer tests stop on what the program has shown, not after so many seconds (2026-11-15, the T14's hand-over)
- **Why:** a program that never ends (a monitor) was stopped by a `sleep` of a few seconds. CC's timers count game ticks, and the GameTest server runs those as fast as it can, while the program runs on CC's own thread in real time. So under load the seconds could be gone before the program had printed what the test reads. That already failed the-count's turtle test once (2026-11-15), and `startupUntil` and `pace()` fixed it there. The T14 handed the five other timed tests to the Omen.
- **`CCRealComputerGameTests`:**
  - `startup(command)` now runs only a program that ends on its own. Its timed form is gone, so no new test can race CC's thread that way.
  - `startupUntil` gives its Lua condition two more helpers: `shows(text)`, whether a line of the window holds `text`, and `heldFor(asks, ok)`, whether `ok` has held on more than that many asks (a tick each).
  - Each test now stops on what it has shown:
    - `roll-call` once it says it listens (`shows('Listening.')`);
    - `advisory` once it has said the store is steady;
    - `orbit-keeper` once it has warned (`shows('Careful:')`);
    - `shelter` once it has said the sky is clear;
    - `furnaces` 60 ticks after its first line (`heldFor(60, shows('The Furnaces:'))`), so it looks again after the first board and must still say no change.
  - Every wait on a real computer in the class now starts with `pace()`.
- **Others:** `CCRealPocketGameTests` calls `startup("readings")` and `startup("status")`. `CCRealTurtleGameTests.start` has lost its unused seconds form. The signatures of `startComputerWith`, `printed` and `pace`, which the T14's `CCRelayModemGameTests` calls, are unchanged.
- **Docs:** `docs/testing.md` ("A real computer in a GameTest") and the `gametest` skill now name the helpers, and say the timed stop is gone.
- **Tests:** all 11 of `CCRealComputerGameTests` pass cold. They also end sooner: roll-call in 20 ticks, advisory in 36, furnaces in 101.
- **Seen to fail** (`tools/fault.py`, one cold run of two):
  - with `shows` never true, roll-call's test failed: the program was never stopped, so the computer had not written `out.txt` (nothing else stops it now);
  - with `furnaces.lua` printing a line on its second look only, the furnaces test failed on what it printed: the 60 ticks it runs on reach a second look.

## Known issues
- None new.

## Decisions pending (for the owner)
- None.
