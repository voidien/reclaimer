## Control Panel: setting rows taken whole, and the caps tested (2026-12-10, `setting-rows-caps`)
- From the review of control-setting-rows (CP 42): a row's settings are now taken all or none (`ControlRows.whole`): a row that no longer fits whole in the answer's 256 carries none, never a part with nothing on the wire to say so, and a later row that fits whole is still carried. No codec change, so no protocol bump.
- `ControlRowsCapsTest` holds the caps that keep the payload's constructor from throwing (on the deferred ask, in the server tick): whole or none, an answer never past 256, a choice carried only within 8 options of 32 characters (`ControlRows.carried`, the check moved out of the row builder unchanged).
- `docs/design/extension-points.md`'s `control_setting` row says what a row can carry (16 a block, 256 an answer, 8 options of 32 characters, value text over 128 bytes sent plain and cut).
- Fault checks (`tools/fault.py`): see the PR body.
- Not seen in a client: no text a player reads (`control-tab-settings` shows the settings).

## Decisions pending (for the owner)
- (Decided alone: implementation detail.) All or none per row, not a per-row "cut" count on the wire: no codec change, and a cut row would be a half-working row on the Control tab.
