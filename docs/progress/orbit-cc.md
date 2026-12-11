## Black holes: the Cortex's getOrbit(), the Orbital Computer's CC call (2026-12-11, orbit-cc)

- Orbital Computer plan, PR (6) (`docs/design/plans.md`, "The Orbital Computer"; the owner's answer `n1211b-orb-cc`, "one call on the body's peripheral with the same numbers"): the Cortex pocket peripheral (`compat/cc/CortexPocketUpgrade`) gets `getOrbit()`.
- With a module carrying the Orbital Computer fitted (`blackhole/OrbitalComputer.fitted`), power for the body's systems, and the body within the pull of a black hole it has found (the nearest, as the Helm's `getOrbit()` picks one), it gives the Orbital Computer's readouts from `space/OrbitPlot.readout`, built by the pure `compat/cc/OrbitReadings.computer`:
  - the black hole's `x`, `y`, `z`, `kind`, `edge`, `reach` and the body's `distance`, all under the Helm's names;
  - `speed`, `circularSpeed`, and `closest` and `farthest` (the passes from the edge);
  - `period`, `returns`, `noReturn` and `dipsNoReturn`;
  - `burn = { prograde, radial, size, seconds, x, y, z }`.
- `farthest`, `period` and `seconds` are left out when infinite, as the Helm leaves out its infinite numbers.
- Otherwise it gives `nil` and why, as the Jump Drive's `canJump` does (`MethodResult.of(null, reason)`): `no_orbital_computer`, `low_power`, `nowhere` (a vessel's plot with no vessel loaded) or `no_black_hole`. With no body holding the computer it throws the error every other Cortex call throws.
- How the server reads the body:
  - Place: the middle of the body's box in the world (through `Ships.inWorld`), where the pull measures from.
  - Velocity: `FlightTracker.motion()`, how far the body went a tick over the last five ticks (a ship's carrying included), times 20.
  - Thrust: `Handling.of(player).acceleration()` in blocks a second squared, as the HUD's point of no return reads it.
- Docs: `docs/CC_PERIPHERALS.md` (the Cortex table's new row), `docs/design/extension-points.md` (the Cortex row now lists `getGravity` and `getOrbit`), `docs/design/plans.md` (the "Built:" line).
- Tests:
  - `CCCortexOrbitGameTests.theCortexGivesTheBodysOrbitOnlyWithTheOrbitalComputer`, within a found black hole's pull: a plain Gravimeter gives `nil, "no_orbital_computer"`; one carrying the Orbital Computer gives the table for that black hole, with the body's distance from the middle of its box, and a body at rest reads speed 0, a closest pass inside the edge, not returning, and a burn the circle's speed; out of the pull it gives `nil, "no_black_hole"`.
  - `CCRealPocketGameTests.aComputerNoBodyHoldsIsToldSoByEveryReadingButIsHeld` now covers `getOrbit` too.
  - `OrbitComputerReadingsTest` (new, 3 tests): an ellipse that comes round, with every key and number; what is infinite is left out; a falling body is told to push outward.
- Seen to fail: `tools/fault.py`, 7 of 7 caught, each failure read:
  - Unit faults (4): `circularSpeed` renamed; infinities kept; the radial burn's sign flipped; the burn's `x` taken from `z`.
  - The radial sign was missed at first, because the first two tests only met a radial of 0, so `aFallingBodyIsToldToPushOutward` was added and then caught it ("expected 3.0 but was -3.0").
  - GameTest faults (3): the fitted check skipped ("a body with a plain Gravimeter was told" a table); the reach check dropped ("a body out of the pull was told" a table); the body's feet read in place of the middle of its box ("it read another black hole or place").
- Not seen in a client: a CC call, read by a GameTest through the real peripheral; no screen or text a player reads changes.
- Known issues: none new.
- Ref: `orbit-cc`, rows `n1211b-orb-cc`, `n1211b-orbq-whom`.

## Decisions pending (for the owner)
- (n1211w-q-orbit-cc-keys) The call's table keys and reasons (the CC surface is the owner's): the Helm's names where they overlap (`x`, `y`, `z`, `kind`, `edge`, `reach`, `distance`, `speed`, `circularSpeed`, `period`), and the readout's own words elsewhere (`closest`, `farthest`, `returns`, `noReturn`, `dipsNoReturn`, `burn = { prograde, radial, size, seconds, x, y, z }`). The reasons are `no_orbital_computer`, `low_power`, `nowhere` and `no_black_hole`. The default taken: these. The Helm's `periapsis` and `apoapsis` stay the Helm's, since they count from the middle, while `closest` and `farthest` count from the edge.
- (n1211w-da-orbit-cc-body-only) The call reads the body that holds the computer, in the world, a ship's carrying included in its velocity. It never reads the ridden vessel's own orbit, which stays the Helm's `getOrbit()`. (Decided alone: the pocket peripheral reads its body, as its other calls do.)
- (n1211w-da-orbit-cc-found-only) Only a black hole the body's world has found counts, and the nearest whose pull reaches the body, as the Helm's call picks one. (Decided alone: the same rule as the Helm's call.)
- (n1211w-da-orbit-cc-low-power) In low power it gives `nil, "low_power"`, as the Gravimeter reads nothing then, and the call draws no energy of its own; the readout's draw (`blackHoles.orbitalComputerEnergy`) is PR (2)'s, while a readout shows. (Decided alone: matches the Gravimeter it rides on.)
- (n1211w-da-orbit-cc-nil-reason) A refusal is `nil` plus a reason word, the Jump Drive's `false, reason` form with `nil` for a table call. A body not holding it still throws the Cortex's usual error. (Decided alone: an implementation detail of the surface the `-q-` row covers.)
