## 2026-12-22: The schematic from Starship is called First Ship (`first-ship-name`)
- The Create schematic a player gets at Starship is named "First Ship", the owner's answer to row n1222y-q-first-ship-name. It was built as "First Vessel", because a ship made of blocks is a vessel in every other text. The Codex's "First vessel" page keeps its title and names the First Ship in its last paragraph.
- Old wording: "First Vessel"
- Tests: `ShipWordsTest` lets that name through as written and still refuses "ship" anywhere else on the line; `CodexEntryTest.theFirstVesselPageGivesTheSteps`; `MilestoneRewardGameTests.starshipGivesTheFirstShipsSchematic`.
- Seen to fail: `ShipWordsTest`, 2 of 2 (another "ship" on the name's own line, and the name not let through). Two more: the old name on the Codex page (`CodexEntryTest`), and on the schematic (`starshipGivesTheFirstShipsSchematic`).
- Known issues: none.
- Not seen in a client: one word changes in a tooltip, a chat line and a Codex page that were looked at in `first-ship-gift`.
