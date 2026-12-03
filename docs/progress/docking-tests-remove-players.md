## Tests: four docking GameTests take their players offline at the end (2026-12-03, docking-tests-remove-players)
- From row(s): n1201d-docking-tests-leave-players (answered Later; built under the standing yes for test helpers when a stretch runs out of approved work, owner 2026-11-16: the UI redo's next step, the Control Panel, waits on its calls `n1203d-cp-*`)
- Closes: n1201d-docking-tests-leave-players
- **Why:** `aDroneDocksIntoItsMechAndLeavesWithNothingLost`, `aDockIsRefusedUnlessEveryRuleHolds`, `theSeparationKeyDocksIntoTheNearestFrameAndUndocks` and `aRightClickOnAParkedFrameDocksIntoIt` left their test players online, named by `VR_LEFT_PLAYERS` after their batch, riding through every later batch of the run.
- **What changed:** each calls `TestPlayers.remove(player)` just before `helper.succeed()`, as the escape and lost-body tests already did. Test code only.
- **Checked:** `tools/gametest.sh main` with the four: all 4 passed, and the run printed no `VR_LEFT_PLAYERS` line (`LeftPlayers` prints one only when a player is left).
- **Seen to fail:** not fault-checked: no test asserts the leftovers; the run's own `VR_LEFT_PLAYERS` report is the check.
- Not seen in a client: test code only.

## Decisions pending (for the owner)
- (n1203e-da-docking-tests-remove-players) Decided alone (a test fix): four docking GameTests take their players offline at the end, from an idea answered Later, under the standing yes for test helpers. Why: test code only; it stops four players riding through later batches.
