## debug pins: each HUD pin as the server holds it, and what the resolve would make of it (debug-pins)

Control Panel plan PR 50, 2026-12-10. Debug aid, server, read-only; under the standing yes for read-only debug commands. Built on `pin-positions-sync` (PR 49).

## What was built
- `/void_reclaimer debug pins [player]` (`debug/PinsReadout`, you without a name): a header with the count (and the pins that can't be read, kept and never sent), then two lines a pin: in the world or a ship's plot (the ship loaded, not loaded or removed), its dimension and place, stable id, kind, last world point, the point last sent to the client (`PinPlaces.sentAt`) and whether it is past the 16 that show; then "now:", what the once-a-second resolve would make of it: "found at" (its world point and id, and "moved from" when a ship took it), "would drop" and why (its ship was removed; no holder of its id on loaded ground at its place or last world point; no block entity, or another block, at its place) or "not read now" and why (its dimension is not here; its chunk, or its id's search ground, not loaded).
- `marks/HudPins.readNow`: the resolve without giving a block an id (`BlockIdentity.existing` in place of `idOf`), so the readout marks nothing; `resolved` is now `resolved(player, pin, true)`, the same as before. The readout saves, sends and loads nothing.
- `docs/debug-commands.md` lists it.

## Tests
- `HudMarksGameTests.debugPinsSaysWhatEachPinWouldDo`: three pins (a chest, an empty place, a gone mod's dimension) read "found at", "would drop: no block entity at its place" and "not read now: its dimension is not here"; the pins are unchanged and the chest has no id after it. `DebugCommandsListedTest` passes.
- Fault-checked (tools/fault.py, 3 faults): the readout calling the id-giving resolve; a drop read as "not read now"; the gone dimension not told apart.

## Decisions pending (for the owner)
- (Decided alone: debug aid.) The command, under the standing yes for read-only debug commands; it takes the plan's `[player]`, you without one.
- (Decided alone: implementation detail.) `HudPins.readNow` shares the resolve's code with one flag, rather than the readout copying its rules, so the readout can't drift from what the resolve does.

Not seen in a client: a debug command's chat lines only.
