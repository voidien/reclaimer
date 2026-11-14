## 2026-11-13: An event just before a Spire's pulse is paid (`SpirePulseCostEvent`, i034)
From the approved list (`docs/approved-ideas.md`, i034: "an event just before a pulse is paid, so addons can change or cancel its cost"); its other half, one tower at work per sector, was built before.

- **`SpirePulseCostEvent`** (`api.event`, cancellable), posted by `terraform/SpireBlockEntity` when its charge is full, just before it takes the cost: the Spire's block, the sector the pulse will restore, and the catalysts, Purified Water and Bio-Nutrient Slurry it is about to take (the config's amounts until changed; none below 0). Cancelled, nothing is taken, no pulse leaves and the charge ends, so the tower can be started again. The cost is still taken whole or not at all.
- Starting a charge still checks the config's cost on hand; the event changes only what the firing takes. In `docs/design/extension-points.md` and `docs/design/earth.md`.
- **Tests:** GameTest `SpireCostGameTests.anAddonCanRefuseOrChangeAPulsesCost` (refused: no pulse, the stock whole, the tower starts again; made free: the pulse leaves and the stock is whole; asked once each time with the config's amounts). The test listener acts only on the Spire the test names.
- **Fault checks (`tools/fault.py`, 2 of 2 caught):** the cancel ignored ("a refused pulse: charging false, running true"); the config's catalysts taken in place of the event's ("a free pulse took something"). All 32 Spire GameTests pass with it.

## Decisions pending (for the owner)
- **A refused pulse ends the charge** (the shaft's turning is spent), rather than holding the full charge until the addon allows it. Default: end it, so the tower can be started again and nothing waits on an addon. Row `n1113z-spire-refused` on the Running page.
