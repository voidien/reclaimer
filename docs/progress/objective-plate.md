## UI: the pinned objective stands on a plate with a 3 px bar (2026-12-11, objective-plate)

- The UI audit's pinned objective (proposal: "it gets a plate and a 3 px bar"): the objective at the top left now stands on the HUD's dim plate (`HudPlate`, as the body's cluster and the vessel's), the bar's width, reaching a pad past the text on the top and sides and ending at the bar, which is now 3 px (was 2, the warning band's G-force bar is 3). The plate stops at the bar so the body's cluster under it keeps its room: with a pad under it too, `HudSlotsTest` found the cluster leaving out its toggles while flying at 320 x 240. `PinnedObjectiveLayout.BAR`; `HEIGHT` is one pixel taller. The audit's other half, a pin button in the Journal choosing which objective is pinned, is not built: it is saved (client-side), and which one shows is the owner's rule ("first one pinned").
- Tests: `PinnedObjectiveLayoutTest.itsHeightHoldsTheTitleTwoLinesAndTheThreePixelBarItsPlateEndsAt`, `HudSlotsTest` unchanged and passing; faults 2 of 2 caught.
- Client look (2026-12-11, test client, full and no-hints HUD): "First Dust" and its line stand on the dim plate, which reaches 2 px past the text above and to the left and ends at the bar; the bar is 6 screen px at GUI scale 2 (3 px), its empty track a little lighter than the plate (sampled: plate 8,12,16, track 21,23,30).

## Decisions pending (for the owner)
- n1211za-da-objective-plate: the pinned objective gets the HUD's dim plate (ending at its bar) and a 3 px bar, as the UI audit proposed; no Journal pin button. (Decided alone: screen layout.)
