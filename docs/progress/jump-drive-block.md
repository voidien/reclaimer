## Jump drive PR 3: the Jump Drive block, its charge and CC (2026-11-20)

Build order step 8, the jump drive (the Jump Drive page, rows `n1119l-jump-*`: "a ship block any vessel carries, stations too"; "FE by mass times distance at a capped rate, the drives on one vessel pooled, saved, filling only while loaded"; "Dyson tier 3; made in the Fabricator from Superconductors, Void Alloy and a Dense Core"). The plan's PR 3, after the places (2b, 2c). The jump itself, its riders and its safety are PR 4.

- `ship/jump/JumpDriveBlock` and `JumpDriveBlockEntity` (`void_reclaimer:jump_drive`): takes Forge Energy from any side, at most config `jump.chargeRate` (200 FE) a tick from every source together, up to `jump.buffer` (2,000,000 FE), held in a long saved under `charge`; it gives none back (a cable can't drain it) and fills only while its chunk ticks. `spend(amount)` takes at most what it holds, for PR 4. Right-click and Engineer's Goggles read it: its own charge and rate, and the pool of the drives that jump with it.
- `ship/jump/JumpDrives`: the drives aboard one vessel (`Ships.blocksOf`) pool their charge; a drive on no vessel is a pool of one.
- Registered with the Hull Battery's pattern: block, item, block entity, the creative tab, the Forge Energy capability on all six sides, a Display Link can read it (the `stores` list), mineable with a pickaxe, magnetic, drops itself, mass 2 (`physics_block_properties/jump_drive.json`), a placeholder texture (a dark hull block with a violet ring; `docs/art/ASSETS.md`).
- Recipe: the Fabricator, `fabricator/jump_drive`, gated at Dyson tier 3 (`docs/progression.md` row 7b): 4 Superconductors (by the component tag), 8 Void Alloy, a Dense Core, dust 60/60/60/60, 200 FE a tick for 60 s. A placeholder price.
- CC: `compat/cc/JumpDrivePeripheral`: `getEnergy`, `getEnergyCapacity`, `getChargeRate`, `getVesselEnergy`, `getVesselCapacity`, `getDrives` (`docs/CC_PERIPHERALS.md`). Can-jump, jump, cancel, the places and the events come with the jump (PR 4).
- No Ponder scene yet (`docs/ponder-catalog.md`, "Machines with no scene"); no screen, so no far screen. The list screen is PR 5.
- Tests: `JumpDriveGameTests.aDriveChargesAtItsRateKeepsItAndTheDrivesAboardOneVesselPool` (two drives on a deck pool, one off it is alone; one tick's cap across two sides; no drain; spend; a save), `CCPeripheralGameTests.theJumpDriveIsAPeripheral`.
- Docs: `docs/design/ships-and-stations.md` (the plan: PR 3 built), `docs/CC_PERIPHERALS.md`, `docs/progression.md`, `docs/ponder-catalog.md`.

Seen to fail (`tools/fault.py`): with the tick's cap counted per call, with the drives aboard a deck not pooled, with a cable able to drain a drive, and with the charge not saved, the test fails all four times.

Not seen in a client: the right-click readout, the goggles line and the placeholder texture; a look is planned in this stretch's client session (with `jade-sable-dev`).

## Decisions pending (for the owner)
- (n1120l-jump-drive-price) **The Jump Drive's price and mass.** The page named the inputs, not the numbers. Default taken: 4 Superconductors, 8 Void Alloy and a Dense Core, dust 60 of each kind, 200 FE a tick for 60 s in the Fabricator; mass 2 (a Hull Battery's is 1.2). Placeholders, to tune with the jump's cost (`n1120i-jump-numbers`).

## Ideas for the owner
- (n1120m-jump-mark-vessel) **Keep the vessel a mark was made aboard** (from the 2b review): an optional id on each mark, free now and old saves still read, so the jump and the list screen can tell a mark made aboard a station or a held rock is that vessel's own middle. Until then the jump lands at the nearest clear spot round it, never inside.
- (n1120n-debug-jumpmark-at) **`debug jumpmark <player> <name> at <x> <y> <z> [dimension]` and `debug jumpplaces <player> clear`** (from the 2b review): to seed the jump's tests and the list screen with 32 marks, a gone mod's dimension or a far point without flying there.
- (n1120o-jump-mark-event) **A cancellable event as a mark is made**, beside the planned `JumpPlaceEvent` (from the 2b review): an addon could refuse marks in some places, such as inside a black hole's reach.
- (n1120p-jump-shuttle-body) **Whether a body that is itself a big frame (a Shuttle, a Titan) jumps** (from the 2b review): it is no Sable vessel, so today it marks its own spot and carries no drive; a later PR could let a frame carry one.

