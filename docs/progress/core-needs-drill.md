## Dense Core: it needs a drill (2026-11-10)
The owner's answer on the page "Next Phase Calls 11-10d" (`core-break`: it needs a drill).

- **Finished:** a new block tag `#void_reclaimer:needs_drill` (all asteroid rock and the Dense Core). `asteroid.Drilling` and the tool modules' dig speeds go by it instead of the rock tag, so a Dense Core is untouched by a bare hand, digs at a drill's, laser's or harvester's speed, costs their energy and wear, and drops itself. Helper drones and fracture still go by the rock tag, so they leave it alone as before.
- **Extension point:** the tag is in `docs/design/extension-points.md`; a datapack can add its own blocks to it.
- **Tests:** `MiningLaserGameTests.aDenseCoreNeedsADrillAndComesOutWhole`.
- **Other answers on that page that need no change:** `core-field` (8 blocks at a quarter, as built), `core-old` (only test worlds exist), `preview-save` (client-only), `pull-in` (as built).
