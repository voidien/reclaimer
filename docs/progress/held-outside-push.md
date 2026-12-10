## Debug: `debug held` says what pushed a held body from outside and the ships near a world hold (held-outside-push)

2026-12-10, debug tools under the owner's standing yes for read-only debug commands (both ideas answered "Later" on the Running page; listed in `docs/debug-tools-backlog.md`), after `held-rest-all` (907ac6857).

Closes: n1127d-debug-held-outside-push, n1128f-debug-held-ships-near

## What was built
- `debug held` says what pushed a held body from outside its own walk, as `debug flight`'s outside-push line does for a flying body: how many knocks since it was taken, the last and the largest, each in its frame's coordinates and how many ticks ago, or "never since it was taken". A knock is what `Holds.travel` and `Holds.tickLoose` already fold into the frame (the change of its world speed since the hold last wrote it, over vanilla's rounding); `Hold.noteKnock` notes it there, inside that branch only, so nothing is written on a tick with no knock. Not saved or sent; a new hold starts at none. Unlike `debug flight` it keeps no sum over the last second (that would be a write every tick).
- `debug held`, for a body held to the world's own blocks: "ships near: N parts of M ships" (or none), the ships' blocks its sweep would meet within `BodyBoxes.MOST_PUSH` (0.25) of its box (`Holds.shipsMet`, the same `shipsNear` and `shipParts` the sweep uses, read when asked).

## Tests
- `HoldReadoutOutsideTest` (unit): never pushed, one knock, several (last and largest), the ships-near wording, and `Hold.noteKnock` keeping the last and the largest.
- `HeldWorldGameTests.debugHeldSaysWhatPushedAHeldBodyFromOutside` (new GameTest): a pig standing held on a world wall says never; pushed 0.4 along the wall, says once, (0, 0, 0.4) in its frame.
- `HeldWorldGameTests.shipMovesIntoTheHeldPig` (both its tests, extended): two blocks short of the ship the pig's hold meets no ship; pushed by the ship it meets its blocks, of one ship.
- Faults (`tools/fault.py`), 5 of 5 caught: the knock not noted in `Holds.travel`, `shipsMet` counting no parts, the ships read 2.5 blocks round the box, the largest knock kept wrong, "1 parts". The note in `Holds.tickLoose` (a body that is not living) has no GameTest of its own: it is the same one call.

## Decisions pending (for the owner)
- Decided alone (tools, tests and debug aids): the outside-push line keeps the count, the last and the largest since the hold was taken, not `debug flight`'s sum over the last second, which needs a write every tick (the task's read-only limit).
- Decided alone (tools, tests and debug aids): "ships near" reads round the body's box (its world box, `getBoundingBox`) out to 0.25, not the exact reach of its last sweep (which also follows its speed), so it is read when asked with nothing kept.

Not seen in a client: a debug command's chat lines, read by the GameTests and the unit test.
