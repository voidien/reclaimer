## A Launch Controller set into a ring line turns across it, and its goggles name the pad's side (2026-11-26, `controller-faces-pad`)
The owner's answer in the briefing of 2026-11-26 (row n1126b-controller-faces-pad, the recommended pick). Replay finding 67: set into the line of the ring while the player looked along it, the controller faced along the ring, not the pad, and nothing said so until the ring would not count.

- `LaunchPad.facingWhenSet` (pure): the controller faces the way its player looks, as before, unless a ring block (`#void_reclaimer:launch_frame`) stands on both sides along that look and on neither side across it; then it turns across the line, to the side the player looks toward more, so the line is the pad's near edge. `LaunchControllerBlock.getStateForPlacement` asks it with the player's own look (`Direction.orderedByNearest`; the placement context's list puts the clicked face's opposite first).
- Until it is assembled, the goggle lines name the side: "Its pad is to the north" (`goggles.void_reclaimer.launch.pad.<side>`), under "Not assembled".
- `LaunchPadTest.aControllerSetIntoARingLineTurnsAcrossIt` (seven cases) and GameTest `LaunchComplexGameTests.aControllerSetIntoARingLineFacesItsPad` (a real placement by a test player, the goggle line, and one ring block alone changes nothing).
- `docs/design/plans.md`, "Launch complex", says the rule.
- Closes: n1126b-controller-faces-pad
- Seen to fail (`tools/fault.py`, 3 of 3 caught): no turn ("it faces east"); the line naming the opposite side ("no goggle line names the pad's side"); one ring block counted as a line ("it should face the look, east: north").
- Not yet seen in the client: the goggle line is one more line of an existing readout; a look is taken with the Fabricator row's and written in its note.
