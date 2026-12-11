## UI: the tether row in the warning band (2026-12-11, warning-band-tether)

- UI plan, the other HUD clusters: the warning band's third row. The tether's row (`client/hud/TetherHudLayer`) moves from the vessel's cluster at the bottom right into the warning band over the body's cluster at the bottom left (`BodyClusterLayer`), its lowest row, flying or seated: then the black hole row, then the G-force meter.
- Taut (from nine tenths of the leash, as before) it carries the style guide's ▲ before its amber words, as the band's other rows do (`TetherHudLayer.marked`, `taut`).
- It was cut on the smallest GUI ("TETHER 16/16 b" is 80 px in the 62 there). It now shows a short form where the room is short: "▲ 15/16 b", then "▲ 150/256" for a leash the config makes 100 b or longer; "RCL 120 b" recalling; "RCL 40%" and "TP 40%" for the recall hold (new keys `hud.void_reclaimer.tether.length.short`, `.length.tiny`, `.recalling.short`, `.hold_recall.short`, `.hold_teleport.short`).
- At a Helm on a ship at 320 x 240 the band (the tether and the G-force meter) met the pinned objective, because the cluster's lowest piece (the tool module) always showed. Now, while a warning shows, even the cluster's lowest piece waits when it would reach past the band's room (`HudSlots.bodyClusterKept`), so the band keeps its room before any of the cluster, as its rule says.
- Docs: `docs/design/ui.md` (the warning band bullet, the plan's "other HUD clusters" step).
- Tests: `TetherHudLayerTest` (new: taut from nine tenths, the ▲ when taut); `HudShortFormsTest.theTethersLastFormsFitOnTheSmallestGui` (new: the last forms with their widest numbers and the mark fit at GUI 320, and a leash under 100 b keeps its unit); `HudSlotsTest.withAWarningShowingEvenTheClustersLowestPieceGivesWay` (new), and the bottom check with the tether in the band, flying and seated, at every size, health and seat with the objective at its lowest; its band plate now ends where `HudPlate.draw` ends it (it was a pixel lower in the test, harmless while the cluster stood under the band).
- Seen to fail: `tools/fault.py`, 4 of 4 caught: the lowest piece kept under a warning (the new test and the bottom check), the mark dropped, the taut point moved to 95%, the tiny form given its unit back.
- Client look: see below.
- Known issues: none new.
- Ref: `warning-band-tether`, after `warning-band-black-hole` (7f8d32de0).

## Decisions pending (for the owner)
- n1211o-da-tether-band: the tether moves into the band flying and seated, its lowest row (under the black hole row and the G-force meter): it is the most lasting of them. Decided alone (layout).
- n1211o-da-tether-mark: a taut tether is marked ▲, like the band's other amber rows. Decided alone (wording).
- n1211o-da-tether-short: the tether's short forms "15/16 b", "150/256", "RCL 120 b", "RCL 40%", "TP 40%" on a small GUI, where the row was cut before. Decided alone (wording).
- n1211o-da-band-over-module: while a warning shows, the band keeps its room before even the cluster's lowest piece (at a Helm on a ship at 320 x 240 the tool module waits). Decided alone (layout).
