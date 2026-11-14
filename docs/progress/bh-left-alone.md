## Black holes: a test of what the edge leaves alone (2026-11-14)
A test-only PR that closes three of the four cases in PR 7's known issue "The left-alone cases for a body's mirror, a carried entity, a player's mount and an entity in a ship's plot have no GameTest of their own". The new GameTest `BlackHoleLooseGameTests.whatTheEdgeLeavesAloneIsNotTaken` (batch `black_hole_pull`) puts four things a few blocks inside the edge of the black hole nearest spawn, below its middle on -x +z, clear of the other tests' sides: a cow a test player rides (the player is tagged `NO_BLACK_HOLE`, so only the cow's own rule is tested), a Drone body's mirror (`HostRole.MIRROR`), an emerald item another mod carries (`CarriedEntities.FLAG`) and a coal item nothing carries. Once the edge has taken the coal, and 10 ticks after, the other three are still alive and the player still rides the cow.

The fourth case, an entity in a ship's plot, has no test: a plot lies where Sable puts it, never by a black hole a test can choose.

The first draft checked only that each was not removed, and two faults got through it: a living thing the edge kills is dying for a second before it is removed. It now checks that each is alive.

Fault checks, 3 of 3 caught (`tools/fault.py`, cold, all in `blackhole/BlackHoleLoose.java`): the rider rule off in `leftAlone` (the edge took the cow a player rides: dying); the mirror rule off in `ignores` (the edge took the body's mirror: dying); `CarriedEntities.isCarried` off in `ignores` (the edge took the item another mod carries: DISCARDED). The first two were caught only once the test checked each was alive.

## Known issues
- An entity in a ship's plot that the edge leaves alone still has no GameTest of its own (see above).
