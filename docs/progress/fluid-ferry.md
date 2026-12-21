## 2026-12-21: The ferry carries fluid (`fluid-ferry`)

The owner's answers of 2026-12-21 (`n1221d-ferry-fluid-drone`, `n1221d-ferry-fluid-or-items`, `n1221d-ferry-fluid-carry`): the Helper Drone's ferry job carries fluid too, 5,000 mB a trip, items first and then fluid, one kind a trip.

- `helper/Ferry.takesFluid` (pure): fluid only on a load that took no items, with nothing aboard, a carry above 0 and a destination that does not refuse it.
- `HelperDrone`: the fluid aboard (`fluid`, saved; one that can't be read kept as saved), `fluidsAt` (reads only loaded chunks, as `inventoryAt`), loading from the source's first tank the destination would take, unloading into the destination's fluid handler, the status line "%s mB %s".
- New config `helper.fluidCarry` (5,000 mB; 0 = none). New data component `void_reclaimer:helper_fluid` on the drone's item.
- CC (the owner's answer `n1221g-cc-drone-fluid`): `getDrones`' `carrying` is true with fluid aboard too, and each drone has `fluid` (the id as saved, so a gone mod's fluid still names itself; nil for none) and `fluidAmount` (mB) (`docs/CC_PERIPHERALS.md`; `CCDroneJobGameTests.aComputerAtTheChargingPadGivesItsDronesTheirJobs`).
- Docs: `docs/design/plans.md` (helper drones), `docs/design/extension-points.md`.
- Tests: unit `FerryTest.fluidIsTakenOnlyOnALoadThatTookNoItemsWithNothingAboardAndAPlaceForIt`; GameTests `HelperFluidFerryGameTests` (two tanks in two trips; a Basin's stones first and no water for a chest; saved, on the item, a fluid no mod knows kept).

Not seen in a client: the only new text is the status line's "5000 mB Water", in the place the item count was.

The owner kept both choices made alone (`n1221g-ferry-fluid-names`: config `helper.fluidCarry` and component `void_reclaimer:helper_fluid`; `n1221g-ferry-fluid-refused`: a ferry never takes fluid for a loaded destination that takes none of it), 2026-12-21.
