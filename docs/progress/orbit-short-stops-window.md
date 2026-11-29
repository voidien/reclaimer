## Test fix: a station judged before its stops first ran short (2026-11-29)
- **What changed:** `BlackHoleOrbitGameTests.aStationWhoseStopsRunShortIsNeverCountedHeld` failed once in the hooks PR's verify (main suite, under load): "a station whose stops ran short was counted HELD at 4.92 r at tick 3301", the deck's second fed tick, with every later look right. The test judged every look from the first feed on, and at that moment the Anchor had made no stop yet, or only one the first feed paid for in full, so the station was held, paid in full, and counted HELD rightly. The look comes before or after the first stop as the test's start falls in the tick, which is why the class's own runs and the last full CI passed.
- The test now judges the station from the tick after its stops are first seen to run short (`AnchorHold.paidInFull` false), and asks for over 40 such looks, not just one; the rest is as it was. A test-only change: the game's rule is unchanged.
- **Tests:** the test itself, cold: passes (the fault run's baseline).
- **Fault checks (`tools/fault.py`):** 1 of 1 caught: the station counted held without its stops paid in full (`BlackHoleOrbits`, `paidInFull` left out of the held check): "counted HELD at 4.89 r at tick 61", judged 67 times after running short.

## Decisions pending (for the owner)
- None.
