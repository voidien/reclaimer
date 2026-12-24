## 2026-12-24: the tests name whoever leaves a ship at Earth's gate, and take it away (`left-vessel-landing`)
- The owner's answer: Build it (row n1224a-idea-left-vessel-landing). Test code only.
- After every GameTest batch, a ship left within 96 blocks of the gate on ruined Earth, where every portal test's ship comes out, is taken away, and a `VR_LEFT_AT_GATE` line names it and the test that left it: the one whose own code made it, or made the ship of that name that went through. Before, one left there made about a dozen later portal tests fail in two full runs, with nothing said of the test at fault.
- A ship that was there before the batch began stays, and a restart test's first half keeps its ships for the second.
- `gametest/LeftAtGate`, `mixin/GameTestRunningMixin` (says which test's code runs); `tools/gametest.sh` prints the lines; a row in `docs/debug-commands.md`.
- Test: `LeftAtGateGameTests`; seen to fail with `tools/fault.py` (4 faults).
- Client look: none needed (test code).
