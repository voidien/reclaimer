## Control Panel: Control rows carry their settings (`control-setting-rows`, 2026-12-09)
Control Panel plan PR 42, on `control-setting-write` and `control-rows-state`. Server side and the payload only; no screen shows the settings yet (`control-tab-settings`).

- `network/ControlRowsPayload`: each `Row` gains `settings`, a list of `Setting` (its id in `void_reclaimer:control_setting`, a `Kind`, a value text `Component` built on the server, and `active`). `Kind` is a sealed set matching `ControlSetting`'s fixed kinds: `Toggle(on)`, `Choice(options, chosen)` (the index of the option now, -1 for none) and `Slider(min, max, step, bigStep, value)`, its range read when the row is sent. Caps: 16 settings a row, 256 an answer (`MOST_ROW_SETTINGS`, `MOST_SETTINGS`, held by the constructor), 8 options of at most 32 characters a choice, and a value text of at most 128 bytes on the wire (`fit`: a longer one is sent as its plain text cut to 32 characters). The row's nine-argument constructor (`control-rows-ids`'s, ending with the id) stays, with no settings, so its callers (the debug screens, `ControlLayoutTest`) are unchanged. The codecs now take a `RegistryFriendlyByteBuf` (text needs one).
- `network/ModPayloads`: `PROTOCOL_VERSION` 2 to 3, as an existing codec changed again after `control-rows-ids` (PR 62, 24eadb4a6) made it 2 (`cp-protocol`).
- `control/ControlRows`: a block row read in a loaded chunk carries its block entity's settings (`Controls.settingsOf`, in row order), only those shown now; a choice the payload cannot carry is left off; once the answer holds 256 settings the rows after carry none, the grid's rows first.
- `docs/design/ui.md`: a sub-bullet under the rows' payloads.
- The plan differed from the code in one place: the generator's switch (`gravity_generator/on`, order 0) now stands first, so a point generator's row is on, mode, shape, radius, strength.
- Merged with `control-rows-ids` (PR 62): `Row` is now place, block, kind, distance, status, strength, name, lines, id, settings, and its codec writes the settings last, after the id; the new types `Setting` and `Kind`, the constants after `STATUS_CHARS`, `fit`, and the settings count in the payload's constructor. Files: `ControlRowsPayload.java`, `ControlRows.java` (its `row` method takes the answer's settings budget), `ModPayloads.java`, `EveryPayloadRoundTripsTest.java`, `ControlRowsGameTests.java`, `docs/design/ui.md`.

Tests:
- `ControlRowsGameTests.aGeneratorsRowCarriesItsSettingsInOrderAndTheSidesOnlyForABox`: a point generator's row carries on, mode, shape, radius and strength in that order, each kind and value as the block has them, the shape inactive; as a box in plane mode the width, height and depth follow and the shape is active; a chest's row carries none.
- `ControlRowsGameTests.aRowsRangeFollowsTheConfig` (batch `control_rows_setting_range`, config put back after it): the radius's range runs to 20, then 40, as `gravityMaxRadius` is set.
- `EveryPayloadRoundTripsTest`: the Control rows sample moves to `gameSamples()` (it holds text) and carries every kind, settings at their caps; the size test (now in the full unit run only) checks the answer at its caps still fits one packet and that `fit` cuts a value text over its cap.
- Both new GameTests and the 9 older `ControlRowsGameTests` pass (aero, 11 of 11); `EveryPayloadRoundTripsTest` 6 of 6 with the game started, none skipped.
- Seen to fail (`tools/fault.py`, 7 of 7 caught): the shown check dropped (the row listed the box sides for a point generator), every setting active (the shape active in point mode), the settings reversed (strength first), a choice always its first option (the box sent as sphere), the range fixed at 32 (the config test at 20), the value text cap doubled (the cut text test) and the settings left out of the row's encoding (the round trip).

Not seen in a client: no screen shows the settings yet (`control-tab-settings` does); the change has no text a player reads.
Known issues: none.

## Decisions pending (for the owner)
- (decided alone, implementation) A setting not shown now is left off the row instead of being sent with a `shown` flag the plan listed: `ControlSetting`'s own javadoc says a row leaves it off, and it keeps the answer smaller.
- (still a question: a number a player can meet) The caps: 16 settings a row, 256 an answer (a ship of 32 generators with every setting shown; later rows carry none), 8 options of 32 characters a choice (a larger choice is left off the row), a value text of 128 bytes (else its plain text, 32 characters): with the rows' own caps the largest answer stays under the 1 MB a packet may take.
- (decided alone, implementation) A choice's current option is sent as its index in the options (-1 for none), not as its id again.
