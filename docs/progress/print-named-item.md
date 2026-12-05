## Control Panel: a print sets down a named item's block with its name (2026-12-05, print-named-item)
- From row(s): n1205c-names-print-named-item (the owner, 2026-12-05: the placed block takes the item's name). Stacked on `names-kept-on-break`.
- Closes: the known issue `print-named-item` (its file is deleted here).
- **What changed:**
  - `registry/SavedStacks.namePrinted(level, pos, paid)`: after a print places a block, a `minecraft:custom_name` on the paying item goes onto the block entity, by `applyComponents` over what the block entity itself gives back (`collectComponents`) plus the name, so only the name changes; a block with no block entity, or an item with no name, changes nothing.
  - Called by the four ways a paid item becomes a block: `nanite/SchematicPrint` (the Swarm's print), `blueprint/BlueprintPrinterBlockEntity.printOne`, `blockwear/SwarmRefill` and `helper/RepairWork`; each after the place was accepted and before it pays.
  - Docs: `docs/design/replicator-and-tools.md`.
- **Tests:** `SchematicPrintGameTests.theSwarmPrintsADeployedBlueprintFromTheBottomUp` and `BlueprintPrinterGameTests.thePrinterPrintsABlueprintFromTheStorageBesideIt` now pay their chest with one named "Strongbox", and the printed chest must be named so (and still empty).
- Seen to fail: 2 of 2 faults caught by `tools/fault.py` (baseline green): the Swarm's print and the Blueprint Printer each without the `namePrinted` call ("the chest printed from a named one is not named Strongbox").
- Left: the Swarm's refill and a drone's repair are not tested with a named item; they call the same helper the two tested prints do.
- Not seen in a client: no text a player reads changes; the name shows as any anvil name does.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1205c-da-print-named-item-1: the Swarm's refill of a worn-out block and a drone's repair also name the block from the paying item, not only the two prints the answer named. Why: they pay and place the same way, and leaving them out would keep the same silent loss there.
- Decided alone, yours to undo: n1205c-da-print-named-item-2: the name is put on through the block entity's own component round trip (`collectComponents`, then `applyComponents`), not by writing it into one block's own field. Why: every block of ours and vanilla's named containers then take it the way they take an anvil name when set down by hand.
