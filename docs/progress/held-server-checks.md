## Held bodies 2.4: the server's checks on a moving deck (2026-11-08)
- Most of plan step 2.4 came with 2.1. The server takes a held player's move in the ship's coordinates (`HeldMovePayload`, `Holds.acceptMove`), sweeps it among the ship's blocks and places the body by its own pose. The thruster flight checks (`ServerFlightHandler.checkSpeed`, `checkOverlap`, `FlightTracker.inFrame`) never run for a held player, who is never on thrusters. A flyer is never held.
- New GameTest `HeldPlayerGameTests.aHeldPlayerWalksOnAMovingDeckWithNothingSentBack` (batch `held_moving_deck`):
  - a 45° deck spins at 1 rad/s and drifts 3.4 b/s while a held player claims a walk across it, one claim a tick, its own tick run between;
  - result: 117.5° turned and 6.9 blocks drifted; every claim taken exactly; nothing sent back; the player's world position on the deck's pose to 0.0000 after each move and each tick;
  - halfway, a claim 0.5 into the deck stopped at its surface, and it alone was sent back.
- Fault-checked (`tools/fault.py`): without the place by the server's pose in `acceptMove`, "the server did not place the player on the deck by its pose".
- The audit of code that reads a player's speed as absolute: in our server code only `ThrusterFlight` (never for a held player), the void boundary (its push near the top or bottom of the world is taken as a knock, which is fair) and entities' own motion (debris, crates). Sable's own readers (its crash damage) are not ours to read (its licence) and stay unchecked.

### Known issues
- Still open from 2.1: a walk-speed window against the body's stats, like the flight check's, would be stronger than the bank. Left for later.
