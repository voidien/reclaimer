## 2026-12-22: The crash, harm and G-force tests no longer need the bodies that are going (body overhaul, step 3a: `crash-tests-move`)
- The tests that took the Ship as "a big body" now take the test pack's `freighter`, which has its numbers, or the Colossus: `CrashGameTests` (19 tests), `BodyHarmGameTests` (3) and `GForceGameTests` (11) the freighter; `ModuleWearGameTests` (3), `MainWreckGameTests` (2) and `GoneForGoodGameTests` (3) the Colossus, whose sections are crafted ones with a price to mend and which a wreck gives back. No game code changed.
- `CrashGameTests.aWildReportIsHeldToTheBodysSpeed` checked only a report that is no number, which hurt nothing with its guard gone too. It now also sends 2,000 blocks a second and reads that no more than half over the body's top speed counts.
- `aWornShipUnderTheSafeSpeedIsHarmedAndBreaksNothing` is `aWornBigBodyUnderTheSafeSpeedIsHarmedAndBreaksNothing`.
- Seen to fail with five groups of faults (`tools/fault.py`, 45 failures in all): every moved test but two of `GForceGameTests`, `aGForceEventCanSpareABody` (its fault was hidden by another in its group) and `aRockThatStrikesABodyReadsOnTheMeter` (no fault aimed at it); both pass on the same numbers as before, and their fault is still to run.
- Left for the next steps: the uplink and link tests, the held, parked and docking tests, and the test scenes, hover, portal, weather, body rule and unit tests that need a big body.
- Not seen in a client: tests only.
- Known issues: none.
