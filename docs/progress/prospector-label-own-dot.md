## An Ore Prospector's label sent back down no longer lands on its own mark (2026-11-23, prospector-label-own-dot)
**Asked by:** nobody: a second client look at `prospector-labels-clear-dots` (994e0c6a1), the same evening, found it. A follow-up to that fix; on the Running page under the same row, `n1123r-prospector-labels`.

**Why:** with four ores in one small cluster (Iron, Quartz, Zinc and Copper within two blocks, 24 blocks away) and an objective pinned at the top left, Copper's label stepped up past the three marks over it, met the pinned objective's box, and was sent back down, as a top piece does. Coming down it stepped past the other ores' marks and stopped on its own, which was not among the marks it kept clear of.

**Changed (client only, one line of the layer):** a label is given every mark of the layer, its own too (`OreProspectorLayer.render`). Where a label starts, over or under its own mark, touches nothing, so nothing moves in the plain case; one that comes back down goes on to its place under its own mark. The comments in `KeepOut` and `HudKeepOut` say so.

**Tests:** `KeepOutTest.aLabelSentBackDownStepsPastItsOwnMark` holds the rule the layer leans on: a label's two starting places are clear of its own mark, and a label that comes down onto its own mark goes under it, with and without a top piece in the way. The layer's own line (which marks it hands over) has no test: it is seen in the client.

Seen to fail: two faults, two caught (`tools/fault.py`, unit). A mark's keep-out cut to its upper rows passed every test at first, since each test's label met its mark from above; an assertion for a label on a mark's lower rows was added, and the fault then failed it ("expected: <128> but was: <126>"). The step past a mark switched off failed three tests, the new one with "expected: <135> but was: <121>".

Client look: (2026-11-23, the worktree at main 931808ff5, a copy of `vrtest`, a Mech with an Ore Prospector, "Complete Shell" pinned) before: "Copper Asteroid Ore 24 b" lay across Copper's own mark, with "Iron Asteroid Ore 24 b" under it. After (the change swapped into the running game): all four marks clear, Quartz's and Zinc's labels over the cluster, Copper's under its mark and Iron's a line under that.

**Known issues:** none new. In that look Iron's label stands five lines from Iron's mark, told apart by its colour: the line on crowded labels standing far from their marks is already in `docs/known-issues.md` ("UI and HUD").
