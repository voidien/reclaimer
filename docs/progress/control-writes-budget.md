## Remote control: Control Panel renames and pins share the write budget (2026-12-12, control-writes-budget)

- A Control Panel rename (`RenameBlockPayload`) and a HUD pin or unpin (`PinBlockPayload`) now take from the same per-player write budget a tick as setting writes (`ControlSettingPayload.WRITES_PER_TICK`, 4; `ControlSettingPayload.spend`): one past it is dropped unanswered before any gate runs, so a client flooding renames at a far-grid block no longer runs the network gate's whole plan each time. Each payload gets a `receive(player, payload)` that its handler calls. A hand never sends 4 writes in a tick, so play does not change.
- Fixes the known issue `control-writes-unbudgeted` (its file deleted, the list rebuilt). `control/CLAUDE.md` names the budget.
- Tests: the GameTest `ControlSettingWriteGameTests.renamesAndPinsShareTheWriteBudget` (6 renames in one tick: 4 taken; a pin and a setting write that tick dropped; a pin the next tick taken). Seen to fail with `tools/fault.py`, two faults run in the ship's hold: a rename that skips the budget, a pin that skips it.
- Not seen in a client: no text a player reads changed.
- Ref: `control-writes-budget`.

## Decisions pending (for the owner)
- (n1212b-da-control-writes-budget) Decided alone (an implementation detail a player does not see): renames, pins and unpins share the setting writes' budget of 4 a tick, rather than a budget each. Keep or Undo it.
