## Jump drive PR 5a: the list's server side (2026-11-20)

Build order step 8, the jump drive (the Jump Drive page, rows `n1119l-jump-*`: "a list with distance, cost and safety"; "started by a seated pilot or a computer"). The plan's PR 5a, after the computer's jump (4b); the screen itself is 5b.

- `ship/jump/JumpList`: one list of places for the pilot's jump, the computer's and the screen: the player's marks, then the places they have been near, then their own Backup Cores (always known; a core aboard a vessel that is not loaded is left out, its place unknown). A place is found by name, ignoring case, the first of that name in this order. Each row: name, kind, distance from the vessel's middle, the cost now, and why a jump there could not start now (a `JumpRefusal` key, empty when it could).
- The list is read from the vessel the player is aboard (held, or at its Helm), else from the vessel carrying a Jump Drive within 8 blocks of their eyes (to look, not to jump), else from none (every row `no_vessel`).
- `network/AskJumpListPayload` (client asks, with the drive it was opened at), `JumpListPayload` (the rows, at most 256, whether read from a vessel, the drives, pooled charge and capacity, the spool's place and ticks left), `ChooseJumpPayload` (a place, or cancel). A choice goes through the pilot's own start (`Jumps.startFor`), so it needs the player aboard; a cancel with nothing spooling says so.
- `Jumps.startFor`, `startByComputer` and the CC `getPlaces`/`canJump`/`jump` now read the places from `JumpList`, so Backup Cores are places for a computer too. `Jumps.lookAt(level, ship)`; `JumpDrives.pool(level, ship)`. 4a's `JumpPlaces.named` and `Target` are gone, `JumpList.named` in their place.
- Tests: `JumpGoGameTests.aPilotsListShowsEachPlaceWithItsDistanceCostAndWhyNot`; `JumpListTest` (by name, ignoring case, the first in the list's order) in place of `JumpTargetsTest`.
- Docs: `docs/design/ships-and-stations.md` (the plan: 5a built; 5b the screen, 5c a Helm key).
- Not seen in a client: nothing a player sees yet; the screen (5b) comes next, and right-clicking a drive still shows its readout.
