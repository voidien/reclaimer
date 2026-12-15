# Blueprint Printer

It prints the deployed schematic it holds, one block every `printerTicks`, from the storage beside it (see "Blueprints" in `docs/design/ships-and-stations.md`). A computer reads what it is doing and pauses it; the schematic goes in and out by hand.

- `getStatus()`: what it is doing: `empty`, `unreadable`, `not_deployed`, `no_file`, `on_a_vessel`, `paused`, `no_power`, `missing`, `blocked`, `far`, `printing` or `done`
- `getEnergy()`, `getEnergyCapacity()`: Forge Energy in the buffer, and its size
- `getEnergyUse()`: Forge Energy each block costs
- `getRange()`: how far from it a cell may be, in blocks
- `getMissing()`: the id of the first item its last pass could not find beside it, or nil
- `getLeft()`: cells left to fill, in reach or not, as of its last pass; a cell in a chunk that is not loaded counts as left
- `getPrinted()`: blocks it has printed
- `isPaused()`, `setPaused(paused)`: whether a computer has paused it, and a pause or a go-on (a redstone signal pauses it as well)
