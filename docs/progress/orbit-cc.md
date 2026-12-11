## Black holes: the Cortex's getOrbit(), the Orbital Computer's CC call (2026-12-11, orbit-cc)

- Orbital Computer plan, PR (6) (`docs/design/plans.md`, "The Orbital Computer"; the owner's answer `n1211b-orb-cc`, "one call on the body's peripheral with the same numbers"): the Cortex pocket peripheral (`compat/cc/CortexPocketUpgrade`) gets `getOrbit()`.
- With a module carrying the Orbital Computer fitted (`blackhole/OrbitalComputer.fitted`), power for the body's systems, and the body within the pull of a black hole it has found (the nearest, as the Helm's `getOrbit()` picks one), it gives the Orbital Computer's readouts from `space/OrbitPlot.readout`, built by the pure `compat/cc/OrbitReadings.computer`:
  - the black hole's `x`, `y`, `z`, `kind`, `edge`, `reach` and the body's `distance`, all under the Helm's names;
  - `speed`, `circularSpeed`, and `closest` and `farthest` (the passes from the edge);
  - `period`, `returns`, `noReturn` and `dipsNoReturn`;
  - `burn = { prograde, radial, size, seconds, x, y, z }`.
- Left out when infinite, as the Helm leaves out its infinite numbers: `farthest` for a path that is not bound, `period` for one that does not come round (`returns` false), `seconds` with no thrust.
- Otherwise it gives `nil` and why, as the Jump Drive's `canJump` does (`MethodResult.of(null, reason)`): `no_orbital_computer`, `low_power`, `nowhere` (a vessel's plot with no vessel loaded) or `no_black_hole`. With no body holding the computer it throws the error every other Cortex call throws.
- How the server reads the body:
  - Velocity: `FlightTracker.motion()`, how far the body went a tick over the last five ticks (a ship's carrying included), times 20.
  - Place: where that velocity belongs, the middle of those ticks (the new `FlightTracker.motionMiddle()`, half way between the first and last places), plus the box's offset from the feet now, so the middle of its box, in the world (through `Ships.inWorld`). The review's must-fix: paired with the place now, a perfect circle 16 blocks out read a radial speed of 2.68 blocks a second and a closest pass of 5.85 blocks for 8.
  - Thrust: `Handling.of(player).acceleration()` in blocks a second squared, as the HUD's point of no return reads it.
- Docs: `docs/CC_PERIPHERALS.md` (the Cortex table's new row), `docs/design/extension-points.md` (the Cortex row now lists `getGravity` and `getOrbit`), `docs/design/plans.md` (the "Built:" line).
- Tests:
  - `CCCortexOrbitGameTests.theCortexGivesTheBodysOrbitOnlyWithTheOrbitalComputer`, within a found black hole's pull: a plain Gravimeter gives `nil, "no_orbital_computer"`; one carrying the Orbital Computer gives the table for that black hole, with the body's distance from the middle of its box, and a body at rest reads speed 0, a closest pass inside the edge, not returning, and a burn the circle's speed; out of the pull it gives `nil, "no_black_hole"`.
  - `CCCortexOrbitGameTests.aBodyFlownOnACircleReadsTheCircle`: a body set on a circle 2.5 edge radii out for 8 ticks, the server watching each, reads the circle's speed in blocks a second (within 1%), a radial burn under 2% of it, `returns` true, and `noReturn` for its own thrust in blocks a second squared.
  - `CCRealPocketGameTests.aComputerNoBodyHoldsIsToldSoByEveryReadingButIsHeld` now covers `getOrbit` too.
  - `FlightTrackerMotionTest` (new): the averaged motion paired with `motionMiddle()` reads no radial speed on a circle, and with the place now it does.
  - `OrbitComputerReadingsTest` (new, 3 tests): an ellipse that comes round, with every key and number; what is infinite is left out; a falling body is told to push outward.
- Seen to fail: `tools/fault.py`, 7 of 7 caught, each failure read:
  - Unit faults (4): `circularSpeed` renamed; infinities kept; the radial burn's sign flipped; the burn's `x` taken from `z`.
  - The radial sign was missed at first, because the first two tests only met a radial of 0, so `aFallingBodyIsToldToPushOutward` was added and then caught it ("expected 3.0 but was -3.0").
  - GameTest faults (3): the fitted check skipped ("a body with a plain Gravimeter was told" a table); the reach check dropped ("a body out of the pull was told" a table); the body's feet read in place of the middle of its box ("it read another black hole or place").
- Not seen in a client: a CC call, read by a GameTest through the real peripheral; no screen or text a player reads changes.
- Known issues: none new.
- Ref: `orbit-cc`, rows `n1211b-orb-cc`, `n1211b-orbq-whom`.

## Decisions pending (for the owner)
- (n1211w-q-orbit-cc-keys) The call's table keys and reasons (the CC surface is the owner's): the Helm's names where they overlap (`x`, `y`, `z`, `kind`, `edge`, `reach`, `distance`, `speed`, `circularSpeed`, `period`), and the readout's own words elsewhere (`closest`, `farthest`, `returns`, `noReturn`, `dipsNoReturn`, `burn = { prograde, radial, size, seconds, x, y, z }`). The reasons are `no_orbital_computer`, `low_power`, `nowhere` and `no_black_hole`. `period` here is given only when `returns` (the path comes round and clears the edge), where the Helm gives it whenever the orbit would come round. The Helm's `periapsis`, `apoapsis`, `bound`, `band` and `staysInReach` are the Helm's only (the first two count from the middle, where `closest` and `farthest` count from the edge). The default taken: these.
- (n1211w-q-orbit-cc-whom) Whose orbit the call reads. The owner's `n1211b-orbq-whom` says the ship you ride, the Helm's seat included, else your body. The default taken for now: the body that holds the computer only, in the world, a ship's carrying included in its velocity. Recommended: read the ridden vessel's orbit once PR (2) lands its server side.
- (n1211w-q-orbit-cc-low-power) In low power the call gives `nil, "low_power"`, as the Gravimeter reads nothing then. The call draws no energy of its own; the readout's draw (`blackHoles.orbitalComputerEnergy`) is PR (2)'s, while a readout shows. The default taken: this.
- (n1211w-da-orbit-cc-found-only) Only a black hole the body's world has found counts, and the nearest whose pull reaches the body, as the Helm's call picks one. (Decided alone: the same rule as the Helm's call.)
- (n1211w-da-orbit-cc-nil-reason) A refusal is `nil` plus a reason word, the Jump Drive's `false, reason` form with `nil` for a table call. A body not holding it still throws the Cortex's usual error. (Decided alone: an implementation detail of the surface the keys row covers.)
- (n1211w-da-orbit-cc-motion-middle) The server pairs the body's averaged speed with the middle of the ticks it is averaged over (`FlightTracker.motionMiddle`), the box's offset from the feet added. (Decided alone: an implementation detail with no effect a save keeps.)
