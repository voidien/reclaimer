## A landed hull on Earth never sleeps: found, not fixed (i119, 2026-11-12)

- Docs only. A GameTest written for i119, `RuinedEarthShipGameTests.aLandedHullSleepsOnEarth` (aero suite), drops a 2-block
  stone platform three blocks onto stone ground over ruined Earth and reads its speeds 300 ticks later.
- **It fails:** the hull lies on the ground (y 197.4) and is still awake, moving about 0.0006 blocks a second sideways.
- **With `WindDrift`'s push taken out it fails the same way** (about 0.003 a second, mostly downward), so the wind is not the
  only thing keeping it awake: a hull resting under gravity does not reach Sable's sleep either, or something of ours sets
  it going again each step.
- So over Earth `ShipRestedEvent` most likely never fires for a landed ship (CC's `vr_ship_rested` with it), and every landed
  ship is simulated for good.
- The failing test is not merged: it is commit 4e999b64 on branch `earth-rest`, to land
  with the fix.

## Known issues

- Landed ships on Earth stay awake (above). Not looked at yet: `ShipKeeper` (does it give a resting ship its speed back under
  gravity?), Sable's sleep threshold against gravity's jitter, and whether a longer wait (over 300 ticks) changes it.

## Ideas for the owner

- Once the cause is known, the wind should skip a ship that lies on ground (or ease to nothing at the ground), or a parked
  airship will creep however the sleep question ends: in the test the hull had crept about a tenth of a block in 15 seconds.
