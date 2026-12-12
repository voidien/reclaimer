## HUD: mark labels stay under the screen's top edge (2026-12-12, label-top-edge)
Fixes the known issue `mark-labels-top-edge` (look-batch-1212b: two wreck labels and an ore label piled on one spot at the top of a geode's cavern). The cause, found with a seeded case: marks pinned at the top edge send their labels up, past the edge (a neighbour's way through `KeepOut.labelOver`, or the nearer other side of the mark), and nothing stopped a label there, so several ended above the screen (y -7, -17 in the first failing layout) and showed as a pile on its edge. The round limit was never reached in any of the seeded cases.
- `client/hud/KeepOut.label`: the screen's top edge counts as one more top piece (`SCREEN_TOP`), so a label sent up past it comes back under it (y 1) and, as with any top piece, goes on down past the labels and marks from there; the round limit counts it.
- Docs: `docs/design/ui.md` ("One label placer").
- Known issue `mark-labels-top-edge` removed, `docs/known-issues.md` regenerated.
- Tests: `KeepOutTest.labelsOfMarksCrowdedAtTheTopEdgeStayOnTheScreenAndApart` (20,000 seeded crowds of two to eight marks within 30 px of the top, with and without a top-centre piece: every label on the screen, clear of the others, of every mark and of the top pieces).
- Seen to fail: `tools/fault.py`, 1 of 1 caught: the edge piece taken out ("label 4 leaves the screen. round 0: ... labels [[307, 24], [269, 41], [295, 51], null, [265, -7], [247, -17], ...]").
- Client look: in the test client (`/vrphoto markers true` with six extra marks, kept out of the branch, four pinned to the top edge and two in view just under it), the labels stack clear of each other and of the top pieces, all on the screen; the same layout with the edge piece taken out (swapped in) looked the same, as only two of its labels went up and they fit over the marks, so the off-the-top case is shown by the seeded test, not this shot. Shot: ~/Projects/reclaimer-audit/solo-1212b/looks/label-top-edge.png.
- Known issues: none.
- Ref: look-batch-1212b; row n1212b-da-label-top-edge.

## Decisions pending (for the owner)
- (n1212b-da-label-top-edge) A mark label sent up past the screen's top edge comes back just under it and stacks downward from there, as under a top piece (screen layout, decided alone: the smallest change that keeps every label on the screen and apart; labels left after the round limit are not moved, since the seeded crowds never reach it). Keep / Undo it.
