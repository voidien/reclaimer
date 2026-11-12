## Station Anchor A2, part two: the chest (2026-11-12)

The Anchor has a chest, built to the owner's answer of 2026-11-06 (not the "nine slots" an earlier note of mine said): it starts small and grows with the station.

- **The chest** (`station/StationAnchorBlockEntity`, `AnchorRules.chestSlots`): `station.anchorChestSlots` (3) slots to start, one more for every `station.anchorChestBlocksPerSlot` (16) blocks of the assembled station, up to `station.anchorChestMaxSlots` (128). All 128 slots always exist; a slot past the open ones refuses items but gives up what it holds, so a shrinking station or a lowered config loses nothing. Saved as `chest`; dropped when the Anchor breaks; the item capability on every face; `HoldsItems`, so it keeps its items once aboard a station.
- **The menu** (`station/StationAnchorMenu`, `ModMenus.STATION_ANCHOR`): 27 slots a page, with previous and next buttons. The server's slots look into the chest at the player's page; the client's are a plain 27-slot handler, because slot contents reach a client before the page number does. Pages cover the open slots and anything a closed slot still holds.
- **A plain screen** (`client/screen/StationAnchorScreen`): the kit frame, the station's name, "Chest: N slots" (and "page P of Q" with the two buttons when there is more than one page). A plain right-click opens it, which is the owner's answer. The reserve, the switch, the upkeep and the warnings are part three; until then the old status line still goes to the action bar on open.
- **CC:** `getChestSize()` and `list()` on the Anchor's peripheral (`docs/CC_PERIPHERALS.md`).
- **Tests:** unit `StationAnchorMenuTest` and one more case in `AnchorRulesTest`; GameTests `AnchorChestGameTests` (`theAnchorsChestOpensOnlyItsSlotsAndTurnsItsPages`, `theAnchorsChestGrowsWithItsStation`), the Anchor added to `everyBlockThatHoldsItemsKeepsThemOnceAboardAStation`, and the two new names in the peripheral test.
- **Fault checks, each caught:** every slot open; no drop on break; the page button doing nothing; the chest not growing.
- **The review (one pass of the reviewer agent) found an item loss, fixed here:** the menu clamped its page whenever it was read, so a shift-click that emptied the last page changed the page in the middle of the click, and the click's last write emptied the same slot of the page before. The page now changes only between clicks (`settlePage`, from `broadcastChanges` and the page buttons). The test puts a stack in that slot first; with the old clamp back it fails: "emptying the last page wiped the first page's slot 13". The review found the rest sound: assembly with the menu open, drops, the update tag, old saves, closed slots.
- **Seen in the client:** the screen with three slots and no page buttons; with a stack in closed slot 40, "page 1 of 2", the two buttons, and the stack alone on page 2. `quick.sh gui` reports no overlaps.

## Known issues: the Anchor's chest
- A pipe, a hopper or CC sees all 128 slots; the closed ones refuse items. `list()` gives only the filled slots.
- A shift-click from the inventory fills only the page shown.
- The status line still goes to the action bar behind the screen (until part three moves it into the screen).
- Helper Drones were not tested against the chest; they reach it through the same item capability as a hopper.
- On a paged chest the page text ends right against the `<` button (no overlap, but tight); part three lays the screen out again.
- Rows two and three of the player's inventory draw dim in the screen (most likely the body's locked storage rows, as in the inventory screen); not looked into.

## Decisions pending (for the owner)
- **The Anchor's chest numbers (taken alone, placeholders):** starts at 3 slots, one more per 16 blocks, 128 at the 2,000-block limit. Your answer gave "1 to 5" and "about 128"; the step between is mine. On the running page as `n1112b-chest-numbers`.
- **The Station Core's growing storage is not built.** Your answer says it grows too, "from a bigger start to a bigger cap"; I need the two numbers, and whether it is the same paged chest. On the running page as `n1112b-core-storage`. Default: wait.

## Ideas for the owner
- From the reviewer: an item-count fuzzer for menus, a GameTest helper that opens any menu, fires a few hundred random clicks (pick up, shift-click, number keys, throw, buttons) and checks that the items in the block, the inventory, the cursor and the world still add up. It would have caught the page bug at once, and would cover the Station Core's storage to come.
- From the reviewer: keep the chest's filled-slot count in the block entity instead of scanning 128 slots each time it is asked; it also gives a `debug anchor` line its number.
- A closed slot that still holds something could be drawn with a red rim, so a player sees why nothing more goes in.
- `debug anchor`: one line with the chest's open and filled slots beside the reserve readout the reviewer asked for.
