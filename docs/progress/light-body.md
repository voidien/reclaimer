## Lightning PR 3: a body in flight is struck (2026-11-19)

Build order step 8, lightning, last PR (the Lightning Calls page, row `n1119h-light-body`, answered as recommended on 2026-11-19: "a body loses a tenth of a section and a quarter of its energy, never fatal, no stun"; row `n1119h-light-target`: "the highest thing near a random spot: ships, bodies in flight, tall builds").

- `earth/Lightning.highest` now also looks at each body in flight within `earth.lightningSeek` (16) of the strike's spot (`Lightning.inFlight`: alive, off the ground, not seated, not creative or spectating). The top of each of its boxes (`BoxCollision.footprint`: a big body's hit boxes, or the one box of any other) counts as a block's top does, and a body higher than everything else there is struck (`Target.BODY`). A body standing or sitting on something is passed over: what it stands on is nearly as high. A raised Monolith or a lightning rod near the body still takes the strike first, so a rod guards a body as it guards a ship.
- The section hit is the one whose box was highest; a body with one box (a Drone, a Mech) is hit on one of its sections at random. It loses `earth.lightningBodySection` (0.1) of its condition, less by its wear resistance (new `Wear.hit`), and the body loses `earth.lightningBodyEnergy` (0.25) of a full energy store (`Lightning.afterHit`, pure). Neither goes below the last tenth (`Lightning.LAST_TENTH`), and what is already below it stays. The body's health is not touched, and nothing stuns it.
- `LightningStrikeEvent` gains `Target.BODY`, `getBody()`, `getSection()`, and settable `sectionLoss` and `energyLoss` (0 for anything but a body).
- `/void_reclaimer weather lightning` says whose section it hit; a survival body in flight that calls it is the highest thing there and is struck.
- Tests:
  - Unit test `LightningBodyTest`: a quarter of a full store goes; never below the last tenth, even at a share of 1; a store already under it keeps what it has; no share or no store takes nothing.
  - GameTest `LightningGameTests.aBodyInFlightIsStruckOnASectionAndLosesEnergyButNeverTheLastTenth`: a body in flight over a column is struck, not the column: one section loses up to a tenth and no other, the energy goes from full to three quarters; from 0.12 condition and a fifth of the energy, four strikes leave every section and the energy at the last tenth and the body alive and unhurt; standing, the body is passed over for the column; an addon that cancels is told of the body, its section and the losses, and nothing happens.
  - The light-storm GameTests' test player now counts as standing, so their strikes still find the blocks they test.
- Docs: `docs/design/earth.md` (the Lightning bullet), `docs/design/extension-points.md` (`LightningStrikeEvent`, `Target` in Fixed sets), `docs/debug-commands.md` (`weather lightning`), and the known issue "A body is never struck by lightning yet" is gone from `docs/known-issues.md`.

Seen to fail (`tools/fault.py`, 6 of 6 caught):
- `inFlight` without the ground check: "a strike near a standing body hit BODY";
- the event's cancel ignored: "a strike an addon cancelled still harmed the body";
- no body looked at: "the addon was told [BLOCK null 0.0/0.0]";
- the section's floor at 0 instead of the last tenth: "strikes wore section rotor_back_left to 0.019999996, below the last tenth";
- no `Wear.hit`: "the section hit, sensor_dome, is at 1.0";
- `afterHit` without its floor: `LightningBodyTest` failed.

Not seen in a client yet: the strike is server-side and its only new text is two config comments and the `weather lightning` line, which the GameTests read. A client look at a strike on a body in flight on Earth (the bolt, the HUD energy drop) follows on `main` with the drift client look, for this and light-storm together.
