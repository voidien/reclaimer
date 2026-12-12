## Debug: `/vrphoto markers top`, a crowd of labelled marks at the top edge (2026-12-12, vrphoto-markers-top)
The owner's "Build it" on `n1212b-idea-vrphoto-markers-top` (2026-12-12): the label-top-edge fix's look needed a hand patch and a client restart to crowd marks at the top.

- `/vrphoto markers top` (`client/hud/DebugMarkers.TOP_SPOTS`): eight labelled fake marks within 8 degrees of straight ahead, four pinned to the top edge (pitch 58 to 70) and four just under it (pitch 22 to 25), so a look at how mark labels keep under the top edge (`KeepOut`'s `SCREEN_TOP`) and stack is one command. `markers true` shows every kind as before; `markers false` hides either set.
- Tests: unit test `DebugMarkersTest.theTopCrowdIsLabelledMarksAtTheTopEdgeAndJustUnderIt`. Fault (a pinned mark moved into view): caught ("expected <8> but was <7>").
- `docs/debug-commands.md`, the `markers` row.
- Not seen in a client: a debug command's marks; owed to the 12-12c batch look (`/vrphoto markers top`).

Closes: n1212b-idea-vrphoto-markers-top

Known issues: none.
