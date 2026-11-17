## 2026-11-17: far machine screens, PR 2b: the paged chests from afar
PR 2b of "Next, far machine screens" (`docs/design/plans.md`), on PR 2a's `link/FarMenus`: the Station Core's and the Station Anchor's screens open from afar.
- **`station/PagedChestMenu`** is a `FarMenus.Menu`: opened from afar it shows a page of the chest and no body slots, takes no slot click of any kind and moves nothing by shift-click, so it is a view of the chest; the page buttons and the Anchor's hold switch still work. Its `stillValid` reads the network once a second through `FarMenus.Check`, with the block entity it was opened on. `StationCoreMenu` and `StationAnchorMenu` read the far flag after their position on the client and `FarMenus.opening` on the server; the two block entities are `FarMenus.Host`s and write the flag.
- **The screens** leave out the "Inventory" label when opened from afar (`StationCoreScreen`, `StationAnchorScreen`); nothing else of theirs reads the client's block entity.

Tests: GameTest `FarScreensGameTests.thePagedChestsOpenFromAfarAsAViewAndTheirControls` (batch `far_screens_chests`): by hand 63 slots; from afar 27, the client's menu read from the same bytes (same slots, every byte read, far); a click, a hotbar key and a shift-click move nothing; the next page turns; the Anchor's hold switch flips; a broken block closes it.
Seen to fail (`tools/fault.py`, 4 of 4 caught): the body's slots kept from afar (63 slots), a slot click let through, `stillValid` by distance from afar, and the Station Core not writing the far flag (the client's menu read past its bytes).
Filters run: `FarScreens,Station`, 29 of 29.
Not seen in a client: nothing sends the open yet (PR 3).
