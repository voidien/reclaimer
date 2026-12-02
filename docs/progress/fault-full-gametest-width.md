## Fix: `tools/fault.py --full` prints a GameTest failure line whole too (2026-12-02)
- **What was wrong:** `--full` (fault-full-line, 775e6ccb0, this morning) took off fault.py's own 200-character cut, but a GameTest fault's line had already been cut by the runner: `tools/gametest.sh` and `tools/gametest-warm.sh` print each line cut at their width argument (300 by default, the log's prefix counted), so the line reached fault.py about 200 long. Seen by flyer-roll-crossing's builder: fault 4's line (`aCrewsViewTurnsWithItsHull`) stopped before its "told" part, the part the fault broke. The tests missed it because they hand fault.py a made-up run's output, never the runner's.
- **What changed:** under `--full`, `fault.command` gives the GameTest runners a width of 100,000 (`fault.WIDE`), so they print each line whole. Unit and tool runs had no such cut; restart tests have none either.
- **Tests:** `tools/test_fault.py`: under `--full`, a cold run's command is `tools/gametest.sh main aTest 100000` and a warm one's ends with the same width.
- **Faults (`tools/fault.py`, 1 of 1 caught):** the width left off under `--full`: "AssertionError: --full widens a cold run".
- Not seen in a client: a tool's output only, no player text.

## Decisions pending (for the owner)
- None.
