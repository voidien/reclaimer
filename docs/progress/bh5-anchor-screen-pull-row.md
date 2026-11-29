## Black holes Phase 5, PR 6: the Anchor screen's use line counts holding against a pull (2026-11-29)
- **What changed (client UI, one step):** the Station Anchor screen's use line, right of the state while it holds, said its upkeep share and how long the reserve lasts on that alone ("10 FE/t, 2 min"), so near a black hole it promised minutes where there were seconds. `StationAnchorScreen.use` now reads the menu's hold-cost slot (PR 5, `StationAnchorMenu.holdCost`): with stops paid of late it says both and the time left with both, "10+13 FE/t, 52 s" (new lang key `screen.void_reclaimer.station_anchor.use_pulled`); with none, the line is as before. There was no room for a row of its own (the state line at y 34, the page line at 44), so the spec's "Holding against the pull" row became this compact line.
- **Decided alone (screen layout and wording):** the compact line in place of a new row, and its words "%s+%s FE/t, %s". Row `n1129f-da-anchor-screen-use-pulled`.
- **Tests:** `StationAnchorScreenTest.theUseLineCountsWhatHoldingAgainstAPullCostsInTheTimeLeft` (20,000 FE at a share of 10 and 13 more for stops lasts 43 s, not 100; no stops gives the old line; free; stops alone drain a free upkeep; no line while switched off). The server's side of the number is PR 5's GameTest (the screen's slot says 13 at 4.9 r). RESULTS
- **Fault checks (`tools/fault.py`):** FAULTS
- Not seen in a client: CLIENT

## Decisions pending (for the owner)
- None.
