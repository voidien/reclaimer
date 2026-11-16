## 2026-11-16: a Wired plate and a Wired Conduit also pull from a generator
The owner answered the Running page's row `n1115g-wired-pull` ("What "pull as well as push" means for the Wired plate and Conduit") as recommended: a run also pulls from a neighbour that offers energy, at the rate it passes it on.

- **What it does** (`WiredPlateBlockEntity.pull`, `WirePower.pull`): before a plate hands power on, it asks each touching block whose Forge Energy capability **gives power and takes none** (`canExtract` and not `canReceive`: a generator) for up to the rate it passes on (`shipBlocks.wiredPlateFePerStep`), at most the room in its buffer. A plate or a Wired Conduit (one block entity) beside a generator is then a wire with no cable. It pulls even when empty, which the push loop (it returns at once for an empty plate) could not do.
- **What it leaves alone:** wired plates and Hull Batteries (they even out by how full each is, as before), and any block that both gives and takes power (another mod's battery): that is only ever handed power, never pulled from, so the same power is not traded back and forth. Recorded below as a default taken alone.
- **Tests:** `WirePowerTest` (the ask is the room up to the rate, never negative); `HullGameTests.aWiredPlatePullsFromAGeneratorButNotFromABatteryThatTakesToo` (a stand-in generator west of a plate and a Wired Conduit fills both at no more than the rate a step, with every FE the generator gave in the plates; a stand-in that also takes, beside a plate of its own, is never drained). `GameTestPack.GIVES_ONLY` is a new stand-in switch: a test-pack battery that refuses energy. The test checks the rate two steps in (a pull of the whole room was not caught by a check made after 60 ticks) and counts what the stand-in battery gives out (`GameTestPack.EXTRACTED`), since a plate that pulled from it and handed the power straight back left the same end state. Both faults were caught with `tools/fault.py`: asking for all the room, and dropping the `canReceive` guard.
- **Docs:** the Wired Hull Plate line in `docs/design/ships-and-stations.md`.

## Known issues
- A generator that gives power and takes none and also pushes it out itself (our own Solar Panel does) is now both pushed and pulled: the plate gets the same power either way, so nothing is lost or counted twice.

## Decisions pending (for the owner)
- **A neighbour that both gives and takes power is never pulled from.** I took this alone: pulling from a battery that a plate also hands power to would trade the same power back and forth at the plate's rate (the Hull Battery avoids this by evening out by how full each is). The cost: a plate beside only another mod's battery still needs that battery to push. Default: as built. Alternative: pull from any neighbour that can give, and stop handing power to those that give too.

## Ideas for the owner
- None.
