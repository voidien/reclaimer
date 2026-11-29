## `debug anchor` reads the place a held station is put back to (a debug aid, decided alone, 2026-11-29)
- **What changed:** since `anchor-put-back` a held station is sent back to its place after a hit, but the place it is held at, how far it is off it and the step back it takes could be read only in the GameTests. `debug anchor` now gives them after its stop lines: the kept place (the station's centre of mass as its place puts it), how far and how many degrees it is off it beside the tolerance it counts as there within (`AnchorHold.AT_PLACE` or Sable's float grid far out, so a station chasing the grid shows), and then that it is at its place, the step back put-back would take now (its speed and turning), or that it is past 8 blocks or 30 degrees and so held where it is from the next step; and the way back sent last step. The T14's idea n1128t-debug-anchor-place, built with its yes under the standing yes for read-only debug commands.
- **Reads only:** `AnchorHold.placeLines` reads the kept place and the way back sent; it never calls `wayBack`, which takes and resets the place. The offset and the step are worked out by one function, `AnchorHold.back`, which writes nothing, and which `wayBack` now uses too, so the readout cannot drift from the real put-back (the code moved as it was: the order of the checks, lost then there, is kept).
- **Saved data:** none changed.
- **Where:** `station/AnchorHold` (`back`, `Back`, `placeLines`; `wayBack` calls `back`), `station/StationAnchorBlockEntity` (`debugLines`), `docs/debug-commands.md` (`debug anchor`).
- **Tests:** GameTest `AnchorHoldGameTests.debugAnchorReadsTheKeptPlaceAndTheStepBack`: at rest the station is at its place with no step back; a tick after a hit it is off it by more than 0.05 blocks and under 8, with a step back. The put-back's own tests (`aHitStationIsPutBackWhereItIsHeld`, `aStationMovedOnPurposeIsHeldWhereItIsNow`, `aStationLetGoMidPutBackIsLeftStill`) hold `wayBack` through the move.
- Not seen in a client: the only new text is a debug command's output.
- Closes: n1128t-debug-anchor-place

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- **The kept-place lines in `debug anchor`**, their wording, are mine (a debug aid, decided alone): row `n1129c-da-debug-anchor-place` on the Running page (it was the T14's idea row `n1128t-debug-anchor-place`).
