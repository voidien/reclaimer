## A seeded walk over rough rock, as a test (2026-11-24, rough-rock-walk-test)
**Asked by:** nobody: the reviewer's idea from held-jam-stands, built under the standing yes for test helpers (a unit test; nothing a player has changes). Running page row `n1124e-rough-rock-walk-test`.

**Why:** the pinned Mech's fix and its refused first version were both judged in a scratch harness that walked a box over random rock. Kept as a test, the next change to held bodies is judged the same way.

**Changed (a test only):** `RoughRockWalkTest` walks a Mech's box on a turning course over ten seeded rocks whose up is the replay's (39 degrees off the block faces), 400 ticks each, on a pull of 0.08 and on a rock's 0.016, by the same `HeldWalk.step` and stepping `TurnedSweep.sweep` a body moves by, and asks the server's 0.01 probe of every place.

**What it measured, which the afternoon's notes did not say:** the jam rule does not end every stop. With it 2 of 10 walks at 0.08 and 1 of 10 at 0.016 still end stopped off the ground for two seconds; without it 6 and 3. So the test is a ratchet (no more than 2 and 1), not yet "none". And on about 4% of ticks the client's move says standing where the server's probe does not, with the rule and without: older than the rule, not asserted, cause not looked into. Both are in `docs/known-issues.md`, "Held bodies".

**Fault checks:** 1 of 1 caught. The jam rule never asked: "walks that stopped off the ground for two seconds, pull 0.08: Walks[stuck=6, ...]".

**No reviewer:** a test.

**Known issues:** the two above, in `docs/known-issues.md`.

- Closes: n1124e-rough-rock-walk-test
