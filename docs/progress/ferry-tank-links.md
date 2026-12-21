## 2026-12-21: A ferry links to tanks, by hand and by computer (`ferry-tank-links`)

- Bug: since `fluid-ferry` a ferry carries fluid, and since `dust-fluid` dust with it, but its item and the pad's `setFerry` still linked inventories only, so a ferry between two tanks could not be made in play (the GameTests set its links in code). Found by the endgame gap check of 2026-12-21.
- Sneak-use now links any block with items or fluid. A Dust Tank on a drone with no source is still a collector's tank; a second tank used after it makes the first the ferry's source (`HelperDroneItem.ferryFromTank`). Setting a collect point after the second tank still gathers to the second, as before.
- A source and a destination that share nothing (a chest and a tank) are refused with the reason, by hand and in `setFerry`; a miner still needs an inventory. What a block holds is `helper/Goods`.
- Bug: a pad gave a drone with fluid aboard a new job, though its help says a loaded drone refuses one. It refuses now (`DroneJobs.busy`).
- Tests: GameTest `HelperFluidFerryGameTests.sneakUseLinksAFerryBetweenTanksAndItCarriesTheirDust` (the links by hand, the refusals, and a drone that carries 30 Carbon Dust between two Dust Tanks) and more checks in `CCDroneJobGameTests.aComputerAtTheChargingPadGivesItsDronesTheirJobs`. Faults: a second tank is never a destination, a chest taken as a tank's destination, a miner sent to a tank, only inventories link, a drone with fluid aboard takes a new job, `setFerry` links a chest to a tank; caught (6 of 6).
- Client look: LOOK.

## Decisions pending (for the owner)
- (n1221j-ferry-tank-gesture) A Dust Tank used first on a drone is a collector's tank, and a second tank turns the pair into a ferry. Default: as built, no new key or mode.
