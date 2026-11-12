## Station Core: its chest grows with the station (2026-11-12)
The owner's answer to `n1112b-core-storage`: the Core's storage grows too, "start 9, cap 256".
- `StationCoreBlockEntity`: the chest is 256 slots (`SLOTS`), of which `chestSlots()` are open: `station.coreChestSlots` (27) and one more for every `station.coreChestBlocksPerSlot` (16) blocks of the assembled station, up to `station.coreChestMaxSlots` (256). `canPlaceItem` closes the rest, for hoppers and hands alike; a closed slot still gives up what it holds. The Core stays a vanilla container, so a save from before loads with every item where it was.
- `station/StationCoreMenu` (the shared `PagedChestMenu`) and `client/screen/StationCoreScreen`: the station's name, "Chest: N slots, page P of Q", 27 slots a page, the page buttons beside the name. They replace the vanilla three-row chest screen.
- The item capability is the Core's own `chest()` (`MachineSetup`); it drops everything when broken, closed slots too.
- CC: `getChestSize()` and `list()` on `station_core` (`docs/CC_PERIPHERALS.md`).
- Tests: `CoreChestGameTests.theCoresChestOpensOnlyItsSlotsAndTurnsItsPages` (fills only the open slots, the screen and its pages, a closed slot at 255, a 27-slot save, the drop) and `theCoresChestGrowsWithItsStation` (50 blocks: 30 slots), both in the aero suite; `theStationCoreIsAPeripheral` reads the chest by CC.
- Review (the reviewer agent, read-only): no item loss or duplication found; it checked the save's slot byte (0 to 255 round-trips), the drop, assembly and set-down, the paged menu over an `InvWrapper`, and that the client's menu gets its position. From it: the open count is worked out once a tick, the station items test (`everyBlockThatHoldsItemsKeepsThemOnceAboardAStation`) now puts the Core's items in slot 255, and the known issues below.
- Fault checks, all caught: `canPlaceItem` always true ("the open slots did not fill and no more"); the block count taken as 0 ("a chest of 27 slots, not 30"); CC `list()` empty ("the core's chest by CC: 27 slots, {}").
- Seen in the client, in the showcase world: a Core named "Outpost Seven" with an emerald in slot 40 showed "Chest: 27 slots, page 1 of 2" and, on page 2, the one emerald in an otherwise hidden page. The page buttons first sat on the slots line and covered its end; they moved beside the name, which is cut with an ellipsis when long.

## Known issues: the Station Core's chest (2026-11-12)
- A station must reach 3,664 blocks for all 256 slots at the placeholder step of 16.
- A hopper at a Core whose open slots are full tries all 256 slots every tick, since the empty closed slots keep the chest from reading as full (the review's find). The Core works its open count out once a tick, so each try is a comparison; the Anchor's chest (128 slots) still works it out for every slot. Not measured.
- A spectator can open the Core's chest (vanilla lets a spectator look into a chest) but sees only page 1: the server ignores a spectator's button presses, and the buttons still draw as live. The Anchor's screen refuses a spectator.
- CC: Tweaked gives every block with an item capability its own `list()` and `size()`, so the Core (and the Anchor before it) has two methods named `list`; both answer slot number to name and count, and which one a script reaches is not tested. CC's `size()` on the Core is now 256, not 27 (`docs/CC_PERIPHERALS.md` says to use `getChestSize()`).
- A save from this build opened by an older build loses what the Core holds past slot 27.

## Notes from the stretch of 2026-11-12
- The held-login bug was not reproduced in one try: `debug hold @s` on the Anchor exhibit's deck, the client stopped and started again; `debug held` and a photo both showed the hold kept, "0 moves sent back".
- The full showcase rebuild ended with "75 exhibits on build/showcase/index.png" and "0 exhibits failed to build". On the index picture every exhibit has a photo with something in it. Two things to look at again: `earth_spire`'s photo is taken from against a wall of ground (grey rock and sand fill the frame, no Spire in sight), and the relic wrecks are very dark against the sky (shapes can be told, details not).

## Decisions pending (for the owner)
- **The Station Core's chest starts at 27 slots, not 9** (page row `n1112i-core-start`). My page row said the Core's storage was "not built"; it already had a plain 27-slot chest, so "start 9" would close 18 slots of every Core already placed (nothing lost, but nothing more goes in until the station has 288 blocks). Default taken: start 27 (`station.coreChestSlots`), cap 256 as answered. Say "9" and it is one config default.
- **One more slot per 16 blocks, as the Anchor** (page row `n1112i-core-step`): 256 slots at 3,664 blocks. A placeholder (`station.coreChestBlocksPerSlot`).

## Ideas for the owner
- A row of the Core's screen could show the station's size and what the next slot costs ("412 blocks: next slot at 416"), so the growth is not a surprise.
- From the reviewer: the Core's chest is full-grown at 3,664 blocks, but a Core assembles up to 50,000, so past 7% of its size a station gets no more chest. A slower step (one slot per 200 blocks reaches the cap at the limit), or a cap tied to the block limit, would keep it growing all game.
- From the reviewer: `debug` readouts say "items N of 256 slots used" for a Core, which reads as 256 open slots; for a growing chest it could say "N used, M open of 256".
- From the reviewer: one once-a-tick open-slot count in `StationGoggles` would serve the Anchor's chest too (it has the same hopper cost at 128 slots) and keep the two chests' rules in one place.
- From the reviewer: a CC test that calls `list` through a real computer would show which of the two `list` methods a script reaches.
- The Anchor's and the Core's screens could share one screen class for the paged part, as the menus now do.
