## Tools: bay-datacheck, which block data a Repair Bay's copy keeps and whether it would load

- `debug bay datacheck [ship]` (`debug/BayDataCheck`, `ModCommands.bayDataCheck`), the named vessel or the nearest: of its copy at a Repair Bay (bay-copy-saved), how many blocks keep block data, counted by block (the 8 commonest); how many tags would load, each loaded as a repair loads it into a block entity of its own made apart from the level and dropped, and which would not (the first 5 named); how many are for a block of a mod that is gone (kept as saved) or a block with no block entity; and any whose kept data holds items, which a copy must never keep (the owner's answer of 2026-12-19). Nothing is placed, marked or saved.
- The copy-saved review's idea (row `n1219b-idea-bay-datacheck`), built under the standing yes for read-only debug commands once the stretch's approved work was built or queued; the row says so.
- Tests: `BayDataCheckTest` (the readout's lines, the cut list, the inventory keys) and `BayDataCheckGameTests.aCopysKeptDataIsReadLoadedAndItsItemsNamed` (a copy made by hand: a sign's text loads, stone with data and a gone mod's block are told apart, a chest whose data holds a diamond is named). Listed in `docs/debug-commands.md`.
- Not seen in a client: a debug command's chat lines only.

## Decisions pending (for the owner)
- None.
