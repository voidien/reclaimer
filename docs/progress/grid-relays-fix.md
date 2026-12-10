## Control Panel: grid-relays fix, the review of Grid part 4 (2026-12-10, `grid-relays-fix`)
The post-merge review of `grid-relays` (CP 61, c94df0331) found one must-fix and four shoulds.

**M1, fixed:** a far grid lists its relay ship's whole gather: the ships its Mag Clamps hold, the rocks it tows and a listener's rows. But the write's listed gate (`RelayGrids.mayList`) let a block through only when its own ship carried a lit relay, so a chest on a wreck the relay ship clamps was listed yet refused as "not listed". The gate now lets through any block aboard a loaded ship that is not the player's own grid's, as long as a lit relay stands aboard some ship in some level. `RelayGrids.lists` decides, in the network gate's single read. This also fixes the review's NIT 1: a hidden or cut row of your own ship stops at LISTED again, not NETWORK.

**S1, fixed:** a test now fails without `RelayGrids.lists`. With the player tagged `vr_test_grid_edit` (`TestEventListeners.GRID_EDIT`), the listener drops the chest from the far grid. The chest stays in reach, so the write must stop at the network gate.

**S2, documented:** the `GridGatherEvent` javadoc and `docs/design/extension-points.md` now say it fires for up to 8 far grids, once per answer and once per write to a block on one; `getGrid()` cannot tell a far grid from your own; a far grid keeps 64 rows after the 256 cap; a listener's `void_reclaimer:block` row on a far grid is a write key (never a far open).

Not fixed, one line each:
- S3: renames and pins have no per-tick budget, and a write to a far grid's block runs a whole plan. Logged as a known issue (`docs/known-issues/control-writes-unbudgeted.md`).
- S4: far grids spend the answer's 256 settings before Remote, so Remote's rows can arrive without settings when far grids carry many.
- NIT 2: a lit relay aboard a loaded ship that is no grid (a loose rock) gets a "Vessel not loaded" header, which is wrong.
- NIT 3: a far grid whose rows were all listed above is sent as an empty "VIA RELAY: X 0/64" section with no cut line.
- NIT 4: the row budget counts far list rows that a far grid then takes from Remote twice against 512. It is harmless unless both caps are full together.
- NIT 5: "loads nothing for a ship not loaded" is tested only with ship ids that never existed, not a real ship Sable saved and unloaded.

Tests (`GridRelayGameTests`, aero, batch `grid_relays`):
- `aWriteToAChestOnAShipTheRelayShipClampsPasses` (new): the test deck, its Relay lit, clamps a wreck with a chest and no relay. The far grid lists the wreck's chest, and a write to it passes every gate.
- `aLitRelayInReachListsItsShipsGridAndOneOutOfReachDoesNot` gains the `GRID_EDIT` step (S1).

Fault checks: run in the ship's hold from `faults-grid-relays-fix.txt`.

Not seen in a client: no player text changed.

## Decisions pending (for the owner)
- Should far grids fire `GridGatherEvent` at all, or carry a flag in `GridInfo` saying a grid is a far one? Built as is: they fire, with no flag, so an addon that adds "its machine joined to the player's grid" rows adds them to every far grid too (kind: the API, still a question).
- The write's listed gate for a far grid passes any block aboard a loaded ship not your own grid's while a lit relay stands aboard some ship, and leaves the decision to `RelayGrids.lists` in the network gate. A row cut, dropped or not listed on a far grid is refused as out of reach (kind: implementation detail and wording, decided alone).
