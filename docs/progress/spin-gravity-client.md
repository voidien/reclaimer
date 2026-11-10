## Spin gravity 5.2a: a body on thrusters feels it (2026-11-10)
Held bodies plan, Phase 5, the client's half of the pull. A player's move is its client's, and a client has no word of a ship's spin, so 5.1's pull never reached a body on thrusters. A client now reads the spin from the poses it has seen of the ship and pulls its own body with it; the server's rule is unchanged.

- `SpinGravity.spin(then, now, ticks)` (pure): the turn between two orientations as radians a second in the world. `body/ShipMotion.spin(level, ship)`: that over the history this side keeps, up to 20 ticks. `SpinFields.fromPoses` and `turnsOn`: the pull from it, about the point the ship's pose turns on. `SpinFields.pull` uses them on a client. `ZeroGravity.onEntityTick` has every player watch the ships within 64 blocks each tick, so the history is there before the body is aboard.
- Measured, not assumed: a Sable pose's `rotationPoint` is the ship's centre of mass (the test compares the two on a lopsided, tilted deck).
- No saved data, no packet, no new extension point.
- Files (workflow rule 2's list, written here because the stretch was unattended): `space/SpinGravity`, `space/SpinFields`, `space/ZeroGravity`, `body/ShipMotion`, `SpinGravityTest`, `gametest/SpinGravityGameTests`, `docs/design/world-and-dust.md`.
- Tests: `SpinGravityTest.theSpinIsReadFromTwoOrientations`; `SpinGravityGameTests.theSpinReadFromPosesIsTheShipsOwn` (X 335_600: the spin from poses within 2% of Sable's, the turning point within 0.01 of the centre of mass, the pull from poses within 5% of the server's, nothing for a ship with no history). Faults caught, three of three; the third first passed uncaught because the test watched for longer than the history's window, so the test now watches 12 ticks.

## Known issues (spin gravity on a client)
- **Not seen in the client.** The GameTest runs the client's code path on the server's level; nobody has flown a body inside a spinning ship yet. There is no command to spin a ship for a look (see the idea).
- While a ship's spin changes, a client's reading is up to 20 ticks behind the server's, so a body's weight lags for a second after a ring spins up or stops.
- A body still is not held by spin gravity: it flies with weight toward the rim and does not walk it (5.2b).

## Ideas for the owner
- **`debug spin <rate>`:** sets the spin of the ship you are in or looking at, and with no number reads it back with the pull where you stand. A ring station to try spin gravity in would then be two commands (`scene ship`, `debug spin 1`).
