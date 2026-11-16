## 2026-11-15: the Blueprint Printer's status says what is true: done with no power, not done near an unloaded chunk
Two known issues of the printer's PR, both about what it reads.

- **Done with no power:** it looked at its power before anything else, so one with less FE than a block costs read "no power" even when its schematic was done, or every cell left was out of its reach. `BlueprintPrinterBlockEntity.step` now looks at the power only once it has a cell to print, just before it walks its pass. Done, far, and what a pass that printed nothing found (missing, blocked) read as they are with no FE; "no power" means there is a cell in reach it would print now.
- **Unloaded chunks:** a pass read no cell in a chunk that was not loaded, and counted none of them, so a schematic reaching into one could read done while those cells were still empty. The new `SchematicPrint.unloaded` counts the plan's cells in chunks not loaded, without reading or loading them, and the printer adds them to what is left: such a schematic reads far, not done, until the chunk loads. The Swarm is unchanged (it prints only near the body).
- **Test:** `BlueprintPrinterGameTests.thePrinterPrintsABlueprintFromTheStorageBesideIt` now starts out of range with no power and reads far, reads no power once the cells are in reach, and once done, with a block costing more than it holds, still reads done. Then the blueprint is moved 4,096 blocks off, where no chunk is loaded: it reads far with 26 cells left, and the chunk stays unloaded.
- **Faults seen to fail:** the power check moved back above the pass fails on "with every cell out of range and no power it reads NO_POWER"; `scan()` without `SchematicPrint.unloaded` fails on "deployed in a chunk not loaded it reads DONE with 0 left" (`tools/fault.py`, 2 of 2 caught).
- Docs: "The Blueprint Printer" in `docs/design/ships-and-stations.md` (Status, and "Unloaded chunks" in place of its known issue); `getLeft()` in `docs/CC_PERIPHERALS.md`; both known issues in `docs/progress/blueprint-printer.md` marked fixed.

## Known issues
- None new.

## Decisions pending (for the owner)
- None new.

## Ideas for the owner
- None new.
