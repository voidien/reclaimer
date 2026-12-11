## UI redo: the black hole marks on the marker base (2026-12-11, marker-black-holes)

- UI redo: the black hole marks move onto the one marker base (`docs/design/ui.md`, "Marker layers"). `client/hud/BlackHoleMarkLayer` is now a `MarkSource` drawn by a `MarkLayer`, as the Wreck Finder's marks are. Its key (hide and show), its frame-cost probe (`FrameCost.BLACK_HOLE_MARK_TICK`), its `ClientResets` entry and its public `known()` and `hidden()` are unchanged.
- `shown` holds the old checks: not hidden by the key, the server says the player is in deep space with black holes found, and the client's own level is deep space. `marksOf` gives the marks: the black-hole shape in lilac, nearest first, the nearest 3 labelled with their distance.
- No change a player should see: the base draws the same shape, margins, keep-out and labels the layer drew itself.
- Tests: `BlackHoleMarkLayerTest` (2 tests).
- Seen to fail (`tools/fault.py`, 5 of 5; the label count was caught once the test named 3 itself, not the constant).
- Client look: (2026-12-11, w86 with orbit-ship merged, the `scene orbit hole aboard`) "Black hole 28 b" and "Small black hole" in lilac with the hole shape, at the screen's edge when the holes were off to the side and over them when in view; the labels did not overlap the Test Dock mark.
- Known issues: none.
- Ref: `marker-black-holes`, commit 6ed839c4b.

## Decisions pending (for the owner)
- None.
