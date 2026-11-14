## A body's stuck-in-blocks guards get their own tests (2026-11-14)
A test-only PR that closes three of the four cases in the known issue of "A body takes no melee, drowning or suffocation" (2026-11-12, i028): "The held-frame, carried, creative and flight-tracker guards have no test of their own". Three new GameTests in `BodyHarmGameTests`, at X 268,250 to 268,350 beside the others:
- `aCarriedBodyIsNotMovedOut`: a body stuck in stone with `CarriedEntities.FLAG` set stays where it is for two seconds of `BodyHarm.relieve`.
- `aCreativeBodyIsNotMovedOut`: the same for a body in creative.
- `aBodyMovedOutStartsItsFlightRecordAgain`: a stuck body with two flight positions recorded is moved out by one `relieve`, and its `FlightTracker` then holds none, so the speed check cannot read the move as flight and pull it back.

The carried and creative tests share a helper, `leftWhereItIs`, as the seated one could; the seated test is unchanged.

The fourth case, a body held in a ship's frame, still has no test of its own: it needs a Sable ship.

Fault checks, 3 of 3 caught (`tools/fault.py`, cold, all in `body/BodyHarm.java`), each by the assertion meant for it: `CarriedEntities.isCarried` off in `relieve` (a carried body is moved 3 blocks); `isCreative` off (a creative body is moved 3 blocks); the `FLIGHT_TRACKER` clear after the move taken out (2 positions kept from inside the stone). All 8 of `BodyHarmGameTests` pass.

## Known issues
- A body held in a ship's frame that `BodyHarm.relieve` leaves alone still has no GameTest of its own.
