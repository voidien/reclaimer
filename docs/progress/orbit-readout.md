## Black holes: the Orbital Computer's readout (2026-12-11, orbit-readout)

- The Orbital Computer, PR (3) (docs/design/plans.md, "The Orbital Computer"; the owner's answers `n1211b-orb-readout`, `n1211b-orbq-*`): while a module carrying the upgrade works in the body (`OrbitalComputerUpgrade.fitted`) and the body flies in a black hole's reach, a panel stands in the warning band right over the black hole row (`client/hud/OrbitalComputerHudLine`, `BodyClusterLayer`): a cyan "ORBITAL COMPUTER" title, the speed against a circle's speed here, the closest and farthest passes off the edge with the lap's time (or the closest only, then "LEAVES", on a path out of the reach; both passes, then "FALLS IN", on one that meets the edge first, a body at rest included: `OrbitalComputerLines.fallsIn`, seen in the client), the speed to add for a circle, which way and for how long at the body's thrust, and, red with its ■, "PATH MEETS THE EDGE" or "PATH DIPS PAST NO RETURN". Each row has a middle and a short form; the short forms fit the 62 px of the smallest GUI.
- The body's own orbit is worked out on the client each frame from `ClientBlackHole` and the body's velocity and thrust (`space/OrbitPlot.readout`); not at a Helm: a ship's orbit waits on the server's word, PR (2).
- `OrbitalComputerLines` (pure): the rows' forms, the burn's way (its bigger part: prograde or retrograde, else out or in), a lap from ten minutes in minutes, under 0.05 b/s "ON A CIRCLE".
- Tests: `OrbitalComputerLinesTest` (new), `HudShortFormsTest.theOrbitalComputersShortFormsFitOnTheSmallestGui` (new).
- Seen to fail: `tools/fault.py`, 6 of 6 caught: a ten-minute lap left in seconds, the circle threshold made 0.01 b/s, a ship's burn given a time, the way always along the way round, the edge warning dropped, an open path given a lap.
- CLIENT_LOOK
- Known issues: none new. The panel draws no energy yet: `blackHoles.orbitalComputerEnergy` comes with PR (2).
- Ref: `orbit-readout`.

## Decisions pending (for the owner)
- n1211w-da-orbit-readout-place: the panel sits in the warning band right over the black hole row: from the bottom the warning, the burn, the passes, the speed, then the cyan title; a body's own orbit only until PR (2). (Decided alone: screen layout.)
- n1211w-da-orbit-readout-words: the rows' words: "SPEED 4.3 b/s, CIRCLE 5.0 b/s", "PASSES 80 TO 300 b OFF THE EDGE, LAP 125 s", "FOR A CIRCLE: BURN 2.1 b/s PROGRADE FOR 3 s", "ON A CIRCLE: NO BURN NEEDED" under 0.05 b/s, red "PATH MEETS THE EDGE" and "PATH DIPS PAST NO RETURN"; a lap of ten minutes or more in minutes. (Decided alone: wording.)
- n1211w-da-orbit-readout-way: the burn's way is named by its bigger part: PROGRADE or RETROGRADE along the way round, else OUT or IN. (Decided alone: wording.)
