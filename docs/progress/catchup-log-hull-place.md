## Debug tools: the catch-up logs an armed guest's place in the hull (2026-12-13, catchup-log-hull-place)
The owner's "Build it" on `n1212c-idea-catchup-log-hull-place`.
- The orbit catch-up's move (`ShipCatchUp.move`) now writes one server log line for each armed guest of the vessel: carried or not, their place in the hull's own coordinates as it woke (`Behind.wokeAt`, `wokeTurn`) and after the carry (where it lands, turned as it is now), and how many blocks apart the two are. A carried guest should read 0.00 apart (they keep their place to the hull, `carried-frame-turn`); one not carried reads how far the hull went from them. So a play test's server log alone shows whether a guest kept their place on a turning deck.
- New pure helper `ShipKinematics.inHull(point, middle, turn)`: the offset from the middle, turned back.
- No behaviour change: no saved data, payloads or player text.
- Tests: unit `ShipKinematicsTest.aPlaceInTheHullIsTheOffsetFromItsMiddleTurnedBack` (unturned, a quarter turn, and a guest carried by `keptPlaceBy` keeping the same place in the hull).
- Seen to fail: `tools/fault.py` with `~/Projects/reclaimer-audit/solo-1213a/catchup-log-hull-place/faults.txt` (the turn not undone; the middle not taken off).
- Not seen in a client: a log line only; the next LAN look or play test reads it.
- Closes: n1212c-idea-catchup-log-hull-place
- Ref: `catchup-log-hull-place`.

## Decisions pending (for the owner)
- None.
