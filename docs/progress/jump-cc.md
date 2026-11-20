## Jump drive PR 4b: the computer's jump (2026-11-20)

Build order step 8, the jump drive (the Jump Drive page, rows `n1119l-jump-*`: "started by a seated pilot or a computer"; "CC reads the charge and places, asks can-jump with a reason, jumps and cancels, and hears spooling and jumped events"). The plan's PR 4b, after the jump itself (4a).

- The Jump Drive remembers who placed it (`owner`, saved with the block); one with none (placed by a machine, or before this PR) is claimed by the first player to right-click it. A computer at it jumps to the owner's places, read while the owner is online, as the pilot's are: a mark first, then a known place, by name ignoring case.
- `compat/cc/JumpDrivePeripheral`: `getPlaces()` (each place's name, kind, dimension and point, and aboard a vessel its distance, cost and why a jump there could not start now), `canJump(name)`, `jump(name)` (true, or false and the reason's name), `cancel()`, `getSpool()`, `listen()` and `stopListening()`. `docs/CC_PERIPHERALS.md`.
- `ship/jump/Jumps`: `startByComputer` (no pilot), `lookFrom` (a `Look` gathers what a jump would meet once, the drives and clamps aboard, the range and the pull where it is, and is asked of each place), `placesOf`, `spoolOf`; every spool that ends with no jump goes through one `stop`, which tells the pilot and posts the event.
- `api/event/ShipJumpEvent.Spooling` (the checks passed: the ticks to go and the cost) and `Stopped` (the reason's name; nothing paid), and `Post.getPlace()`; `CCEventBridge` turns them and `Post` into `vr_jump_spooling`, `vr_jump_stopped` and `vr_jumped` on the computers listening to a drive on that vessel. `docs/design/extension-points.md`.
- Tests: `JumpGoGameTests.aComputerJumpsToItsOwnersPlaceAndHearsHowItWent` (no owner knows nothing; the list with distance, cost and `too_far`; can-jump; a start, a second refused, a cancel heard, a start and a jump heard); `CCPeripheralGameTests.theJumpDriveIsAPeripheral` lists the new functions.
- Docs: `docs/design/ships-and-stations.md` (the plan: 4b built).

## Decisions pending (for the owner)
- (n1120u-jump-computer-places) **Whose places a computer jumps to.** Places are kept per player, and a computer has none. Default taken: the player who placed the drive, while they are online (in singleplayer, always); a drive with none (placed by a machine) is claimed by the first right-click. Option: the places of every player aboard the vessel; or a way to hand a drive to another player.
