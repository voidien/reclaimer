## 2026-12-22: A jump takes a drone that hovers over the ship (`drone-aboard-jump`)
- The owner's pick on the Running Decisions page (`n1222z-q-drone-aboard-reach`, "2.5 for both"): a jump takes a Helper Drone up to 2.5 blocks off the hull (`HelperDrone.HOVER` plus `helper.reach`), as the Atmospheric Portal does. It took only those within 1 block before, so a drone at a tall chest stayed behind.
- `ShipPortalTravel.dronesAboard` holds the rule once, for both; `Jumps.looseRound` asks it for every hull that goes. `debug jumpcheck` lists the same riders. Everything else loose keeps the 1 block.
- Test: `JumpCheckGameTests.aJumpTakesADroneThatHoversOverTheHull`: a drone 2 blocks over the hull goes; a drone 3 over it and a pig 2 over it do not. Green; seen to fail: 2 of 2 faults. The portal riders' 7 game tests stay green.
- Not seen in a client: a jump with a drone over a tall chest.
