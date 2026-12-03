## Ships: one rule for "the ship you are on or seated at", shared (2026-12-03, aboard-shared)
- From row(s): n1203g-cp2-trial-rows (the decide-and-log rule holds for this phase); the Control Panel plan's PR 8, a refactor with no change of behaviour, so the Control Panel's grid and the Uplink (n1203g-cp2-uplink-aboard, a later PR) can ask flight's own rule.
- **What changed:**
  - New `ship/Aboard`: `shipOf(Player)` is the ship a player is on or seated at: the ship its hold is in (a hold in the world's own frame, `Holds.WORLD`, names none), else a Helm seat's ship, else the ship Sable counts the body as on within `flight.shipFrameRange` of its box. Moved word for word from `ShipFrame`'s private `aboard`, with the test seam `trackedBy` and the box-distance maths (`Aboard.distance`).
  - `flight/ShipFrame`: `aboard` and `distance` delegate to `Aboard`; its own `trackedBy` field is gone (its readout reads `Aboard.trackedBy`). `ShipFrameTest` is unchanged.
  - `AeronauticsGameTests`: the range test's seam is `Aboard.trackedBy`; `helmShip` is package-private for the new tests.
  - `docs/design/ships-and-stations.md`: a bullet for the rule, under the ship layer.
  - `Jumps.trackedBy` (the black hole's catch-up) stays a separate seam for the same Sable call: joining it would rewrite `BlackHoleCatchUpGameTests` in a PR meant to change no behaviour.
- **Tests:** `AboardGameTests` (aero suite): a player held in a ship's frame is on that ship; a Helm seat's rider is on the Helm's ship; the ship Sable counts the body as on is its ship half the range off and not 40 blocks past the range; a player held in the world's frame standing on a deck it rides (`Holds.vesselOf` names the deck) is on no ship. Each sets what Sable says for the player, so only the case under test can put it aboard. The existing frame tests (`aShipSableStillCountsABodyAsOnIsItsFrameOnlyWithinRange`, `theDampenerStopsABodyAtTheSpeedOfTheShipItLeft`) pass unchanged.
- **Seen to fail:** 5 of 5 faults caught (`tools/fault.py`, cold, aero): the hold not asked (a held player was on no ship); a Helm seat not asked (its rider on no ship); the range check dropped (a ship 88 blocks off still the body's); Sable's tracking not asked (a ship 24 blocks off, within range, not the body's); a hold answered by `Holds.vesselOf` (a world-held player on the deck it rides).
- Not seen in a client: a server and flight refactor with no change of behaviour; nothing is drawn.

## Decisions pending (for the owner)
- (n1203k-da-aboard-seams) Decided alone (test aid): `Aboard.trackedBy` and `Jumps.trackedBy` stay two test seams over the same Sable call for now. Why: merging them would rewrite the catch-up's tests in a PR that must change no behaviour; joining them is an idea for later.
