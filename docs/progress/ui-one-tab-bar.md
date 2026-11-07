## UI 4.1: one tab bar on the AI's screens (2026-11-07)
- The first step of Phase 4 (the AI's own screens), approved by the owner on 2026-11-07. The inventory and the Replicator had different tab rows: the inventory's was Inventory, Replicator, Body, Logs and a Break Down button that looked like a tab; the Replicator's was its five recipe categories, Logs and Body, with Inventory as a button in the corner, and E did nothing inside it.
- Now both share one bar (`client/screen/AiTabs`): Inventory, Replicator, Body, Logs, in the same place in the frame's title row, the open tab lit. The Replicator's title plate is gone (the lit tab says where you are); its low-power warning sits right of the bar.
- Under the bar each tab keeps a row of its own: the Replicator's categories as chips (still from the `void_reclaimer:replicator_category` registry; many share the row), and the Body tab's 3D view button. The Replicator tab of the bar goes back to the last category chosen.
- Keys: E opens the Inventory and R the Replicator from either screen; the key of the tab already open closes it. Esc closes.
- Break Down (the owner's answer) is an action at the foot of the inventory's slots, not in the tab row.
- New-design dots sit on a tab's or chip's top right corner, clear of its label (the dot on "Modules" used to sit on the word); away from the recipes, and on the inventory, the bar's Replicator tab carries it.
- Tests: `AiTabsTest` (3: the bar fits beside the low-power warning, the tabs sit in order, chips share the row for 1 to 20 categories). Fault caught: chips kept at 30 px overflow the row at 10. All 1222 unit tests pass.
- Seen in a client (1280x720, GUI 3): the same bar on both screens, `quick.sh gui` reports no overlaps on either; Body tab shows its 3D view button in the row; E from the Body tab opens the inventory, R from there the Replicator, R from Logs goes to the recipes, R again closes.
- **In-game checklist:** press E: the bar reads Inventory (lit), Replicator, Body, Logs, with Break Down at the bottom of the slots. Press R: the same bar, Replicator lit, categories as chips under it. Click Body, press E, press R, press R.

## Known issues
- The inventory has an empty band under the bar, where its tabs were. Its slots' places come from `BodyInventoryMenu` (shared with the server), so moving them up is a change of its own; for 4.3 (one style).
- The Logs tab's row under the bar is empty until the Codex (4.2) gives it sections.

## Decisions pending (for the owner)
- **The bar in the title row, with no title** (made without the owner): the lit tab names the screen. The alternative was the bar under a title plate, which needed a third row and less room for the recipe list.
- **R from Body or Logs goes to the recipes; R on the recipes closes** (made without the owner), and the same for E on the inventory. Esc always closes.
- **The bar's Replicator tab returns to the last category** (made without the owner), not always to Tools.
