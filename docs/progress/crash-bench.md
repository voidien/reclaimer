## A crash bench (i152, 2026-11-12)

- `ShipCrashGameTests.shipCrashYawBench` (run by name: `tools/gametest.sh main shipCrashYawBench`, about 30 s; no full run or CI includes it): a 9 by 9 deck yawed 0, 10, 30 and 45 degrees, still or spinning at 90 degrees a second, flown at 8, 15, 22 and 30 blocks a second into a glass wall 13 long. It logs 32 `CRASHBENCH` lines (glass broken, speed kept) and checks nothing. Listed in `docs/debug-commands.md`.
- First numbers (glass broken of 13; a flat-on deck meets 9 at most):

| Yaw | 8 b/s | 15 b/s | 22 b/s | 30 b/s | spinning, 8 / 15 / 22 / 30 |
|---|---|---|---|---|---|
| 0 | 9 | 9 | 9 | 9 | 5 / 7 / 10 / 9 |
| 10 | 4 | 7 | 8 | 9 | 2 / 5 / 5 / 6 |
| 30 | 1 | 1 | 3 | 2 | 1 / 2 / 2 / 2 |
| 45 | 3 | 3 | 3 | 3 | 1 / 1 / 3 / 3 |

- In every case the deck ended nearly stopped (under 2.5 b/s along its way), at 30 b/s too.

## Ideas for the owner
- **A corner-first crash breaks very little, at any speed (from the bench above):** a deck turned 30 or 45 degrees breaks 1 to 3 glass blocks at 8 b/s and the same at 30 b/s, then stops dead; flat-on it breaks all 9 it meets at every speed. So what a crash breaks goes by how many blocks touch, hardly by speed, between 8 and 30 b/s. If a fast crash should plough deeper, the bench is now there to tune it against. Nothing changed.
