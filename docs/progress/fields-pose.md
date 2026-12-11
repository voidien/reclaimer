## Debug: /vrphoto fields says what placed each gravity field (2026-12-11, fields-pose)

- From the debug-tools backlog's "The rest" (n1127d-photo-fields-pose, the owner's Later of 2026-11-27: "a word on each row of `/vrphoto fields`"), under the briefing's read-only Laters: `/vrphoto fields` adds a line counting what placed the server's fields (your game's own view of their vessels, the place the server sent for a vessel your game hasn't got, the world, or nothing, so flight leaves it out), and each "server only" row ends with its own. The rule is flight's own (`GravityFields.placedBy`, beside `poseOf`), so the readout and the placing agree. A known issue on held bodies asked for this check; it took two outputs read side by side.
- Tests: `GravityFieldsPlaceTest.whatPlacesAFieldIsTheWorldTheGamesOwnVesselTheServersPlaceOrNothing`, `ClientGravityFieldsTest.fieldsSaysWhatPlacedTheServersFieldsAndEachServerOnlyRowToo` (new).
- Seen to fail: `tools/fault.py`, 5 of 5 caught: the server's place taken ahead of the game's own view, a field with no place said to be placed by the server, the counts swapped (missed until the fixture's counts differed), a row without its word, a placing line with no list.
- Not seen in a client: a debug readout in chat, its lines covered by the tests; to be looked at in the stretch's batch.
- Known issues: none.
- Ref: `fields-pose`.

## Decisions pending (for the owner)
- None.
