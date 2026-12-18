## Debug tools: walker-overlay, the trunk box and a walker line in photo mode's box overlay (2026-12-18, walker-overlay)

- `debug/BoxOverlay` now draws a walker's (the Colossus's) trunk, its vanilla box, in blue beside its arm boxes, and adds a "walker" line under its heading line: on or off the ground, landed or not (as `ThrusterFlight.engagedNext` has it, a wall a frame's field pulls it toward counting), engaged or not ("no pilot" for a body no player flies), and whether its arm boxes meet anything (off on the ground or held in a frame, as `BoxCollision.boxes` has it). Read only. Row in `docs/debug-commands.md` ("Ship overlay"); the backlog line is gone.

Tests: `BoxOverlayWalkerLineTest` (4 unit tests of the pure `BoxOverlay.walkerLine`); 4 of 4 faults caught.
Not seen in a client: a read-only overlay.
Closes: n1120z-walker-overlay
Left: nothing.

## Decisions pending (for the owner)
- n1218h-da-walker-trunk-colour: the trunk box is drawn light blue (0xFF50C0FF), apart from the arm boxes' green and red, with no in-a-block check of its own (it stands on blocks); decided alone, a debug aid's look.
- n1218h-da-walker-line: the line reads "  walker: on the ground, landed, not engaged, arms off (on the ground), trunk blue", under the heading line; decided alone, a debug aid's wording.
