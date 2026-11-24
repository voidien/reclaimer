## The Ore Prospector's label placement is one tested function (2026-11-23, prospector-labels-pure)
**Asked by:** nobody: `prospector-label-own-dot` (affd49b1e) said its one changed line of the layer had no test, and the fault it fixed was found by a lucky second look. This closes that gap; nothing a player sees changes.

**Changed (client only, no change in what is drawn):**
- `KeepOut.labels` places all of a layer's labels from its marks' centres and its labels' widths: centred and kept on the screen, over or under as `labelOver` says, clear of every mark, label and top piece. It is the code that stood in `OreProspectorLayer.render`, moved whole; `HudKeepOut.labels` gives it this frame's labels and claimed boxes.
- `OreProspectorLayer.render` draws the marks, asks for the places and draws the labels. `HudKeepOut.label(..., dots)`, which only it called, is gone.

**Tests:** `KeepOutTest.noLabelOfALayerTouchesAMarkOfItALabelOrAPiece` places 20,000 seeded clusters of two to six marks, 4 to 33 px wide, on a 427 and a 320 wide screen under the dust meter, the pinned objective and the signal corner, and fails with the layout if a label touches a mark, another label or a top piece.

Seen to fail: two faults, two caught (`tools/fault.py`, unit): the marks not handed to a label ("label 0 is on a mark. round 0: dots [[152, 154], [192, 147], ...") and a placed label not remembered ("labels 0 and 1 overlap. round 0: ...").

Client look: (2026-11-23, the branch's worktree, a copy of `vrtest`, the four-ore cluster of `prospector-label-own-dot`) the same picture as after that fix: four marks clear, Quartz's and Zinc's labels over the cluster, Copper's and Iron's under it (`quick.sh compare` against that shot: 51 pixels differ, all in the two body models under the labels).

**Known issues:** none.
