## UI: a plate behind the docking block (2026-12-11, docking-plate)

- The UI redo's docking step (docs/design/ui.md, "Redo (2026-12)"; the 12-02 audit's "Prograde marker and docking block": "5 rows of small text over the scene with no backdrop"). The docking block's five rows under the crosshair now stand on a kit 3 plate (`HudPlate`, as solid as `hud.plateOpacityPercent`), as wide as the widest row shown plus its shadow and the pad, from 2 px over the first row to the block's bottom (`DockingLayer.plate`). The block keeps its place, so the action bar and the hint card that keep under it keep under the plate too; the target's corners still draw over it.
- The audit's DOCK pane in the vessel's cluster (in place of the speed row) was not built: the rows run to about 125 px ("READY: TOUCH THE CLAMP", the yaw and level row), and the cluster is 62 px wide at GUI 320 and 116 at 427, so they would wrap into many rows or be cut. A question row asks what the owner wants.
- Tests: `DockingLayerTest.thePlateHoldsTheRowsAndKeepsTheBlocksPlace` (seeded, 5,000 screen sizes and row widths: each row and its shadow inside the plate with its pad, clear of the crosshair, ending where the block does). Faults: 2 of 2 caught (the shadow's column left out, the left pad short).
- Client look: see below.
- Known issues: none.
- Ref: owner's 12-02 UI redo; audit `~/Projects/reclaimer-audit/ui-1202/audit-1202.json`, "Prograde marker and docking block".

## Decisions pending (for the owner)
- n1211n-da-docking-plate: the docking block's rows stand on a kit 3 plate under the crosshair, as wide as the widest row shown. (Decided alone: layout.)
- n1211n-q-docking-pane: the audit moves the five docking rows into the vessel's cluster as a DOCK pane in place of the speed row, but the cluster is 62 px wide at GUI 320 and 116 at 427 against rows of about 125 px. Options: keep the block under the crosshair on its plate (recommended; built) / the pane in the cluster where it fits (GUI 640 wide and up), the block elsewhere / the pane everywhere with short codes for each row. Default taken: the block stays under the crosshair.
