## A label never covers a mark, whichever layer drew it (2026-11-24, labels-clear-every-mark)
**Asked by:** the owner, in the briefing of the stretch of 2026-11-24 (06:19): Build it on the Running page's row `n1123r-labels-clear-every-mark`.

**Why:** since 2026-11-23 an Ore Prospector's label steps past the other ores' marks. Wrecks, shells, stations, relics, the death mark, the dust cloud's marks and the pulse's echo, the Gravimeter, the way home, black holes and the debug marks still placed each label as its own mark was drawn, clear of the labels before it and of nothing else: a station's label could cover a wreck's mark, or an ore's, and a label never knew of a mark a later layer would draw.

**Changed (client only):**
- New layer `void_reclaimer:mark_labels` (`client/hud/MarkLabels`), drawn after every marker layer. A layer draws its mark and hands it over with `MarkLabels.add(x, y, label, colour)`; the rocks, which have no label, hand theirs over too. The layer places every label of the frame together with the Ore Prospector's rule (`HudKeepOut.labels`, `KeepOut.labels`) and writes them.
- The eleven layers that draw marks hand them over: wrecks and shells, black holes, the Gravimeter, relics, ores, the death mark, the way home, stations, the debug marks, the Dust Sensor (core, edge and the pulse's echo) and the rocks. `HudKeepOut.label`, the old one-label placer, is gone.
- What a player sees change: a label now goes over a mark in the lower half of the screen and under one in the upper half in every layer (the Relic Scanner's always went under), two marks close together send their labels the same way, and a label steps past any mark in its way. Marks far apart are labelled as before.
- `docs/design/ui.md` ("HUD slots") says the rule.

**Tests:** `KeepOutTest.noLabelOfAFrameTouchesAnyLayersMarkALabelOrAPiece`: 20,000 seeded frames of two to ten marks on a 427 and a 320 wide screen, a quarter with no label, a third crowded on one stretch of an edge, labels 30 to 139 px wide: no label on a mark, on a label, in a top piece or off the screen.

Seen to fail: 4 of 4 faults caught by the new test alone (`tools/fault.py`, `KeepOut.labels` and `KeepOut.label`): the marks left out of what a label steps past ("label 5 is on a mark"), a placed label not remembered ("labels 5 and 7 overlap"), the label not kept on the screen ("label 3 leaves the screen"), a top piece no longer moving it ("label 0 is in a top piece"). The placer itself is the Ore Prospector's of 2026-11-23; the layers' handing over is client drawing, which the look below covers.

Client look (2026-11-24, `reclaimer-w25`): `/vrphoto markers true` at 427 x 240, and the HUD sweep `quick.sh hud labels markers` at all eight GUI sizes down to 320 x 240, fifteen fake marks of every kind: every label is written, none lies on a mark, on another label or in a top piece, and the rocks' marks have none. In the station scene the real layers hand over as the fake ones do: the station's mark and label from 200 blocks, a Carbon cloud's core and edge marks, and a pulse's echo. What the crowd costs: at the two smallest GUIs (427 x 240 and 320 x 240) three marks pinned to the bottom edge under two marks in view sent their labels up three to five lines, so "Black hole 26000 b" stands 45 GUI pixels above its mark, told by its colour; before, it lay on the relic's mark.

**Known issues:** none new.
