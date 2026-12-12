## Remote control: a station's blocks are in reach from inside its grid (2026-12-12, station-reach)
The owner's answer to `n1212b-q-station-reach` (2026-12-12): "Count the blocks of the station whose grid you are in as in reach, as blocks aboard your own vessel are". Seen in look-rest-1212b: 4 blocks from a Station Core with no Range Module, every row of that station read "out of reach" and a rename said "No signal reaches that block from here".

- `control/ControlReach`: `aboard` and the listed gate count any grid the body is in (`Grids.of`: the ship it is aboard, or the world station whose heart stands within `station.range` of it), not ships alone, so a write to a station's block from inside its grid skips the network read. `control/ControlRows`: such a grid's rows show in reach at full signal (`FarScreenRow.aboard`). A far open of a grid row (`FarMenus`) follows `ControlReach.aboard`, so it does too.
- Tests: GameTest `ControlWriteGameTests.aListedBlockRenamesFromAfarAndEveryRefusalKeepsItsName` now expects the anchor station's chest, with the relay gone, still in reach: counted in the grid, renamed, and its Control row READY at full signal (it expected "out of reach" before, the rule the answer changed). Faults (baseline green, 2 of 2 caught): `aboard` back to ships only ("the station's chest is not counted in the grid the body is in"), and `ControlRows`' plan back to ships only ("the station's chest row, with no relay, is not in reach at full signal").
- Docs: `docs/design/ui.md` (writes from afar), `control/CLAUDE.md`, the javadocs.
- Not seen in a client: the rows' "in reach" is the same status the ship's rows already show; the batch look can open the Control tab beside a Station Core.

Known issues: none.
