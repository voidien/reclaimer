## Tests: one check that a Control Panel setting writes what its screen's button does (2026-12-08, control-setting-checks)

- **The owner's Build it (2026-12-08, row n1208d-cp-setting-matches-button):** `gametest/control/ControlSettingChecks.matchesButton` clicks a button of a block's own screen on one twin block, writes what it left there to the other through the setting (`Controls.apply`), and fails, naming the click, unless the write is applied with the button's value and the two blocks agree. A new setting's test is one call.
- `ControlSettingGameTests`: the Artificial Mass setting is now checked against all four of its screen's buttons (+, -, Shift-+, Shift--), not only the two +; the Station Anchor's Hold setting is checked against the screen's Hold button on a twin Anchor, clicked twice (off, then on again).
- Seen to fail (`tools/fault.py`, 2 of 2 caught): the mass setting writing one step more than asked fails the new check on the first + ("a write of the button's 0.35 gave 0.4"); the Hold setting flipping the switch instead of setting it fails the Hold test, at its older check of a write of on to a switch already on, before the new twin-Anchor clicks.
- Not seen in a client: a test helper.
- Known issues: none.

## Decisions pending (for the owner)
- None.
