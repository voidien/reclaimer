## i113 groundwork: where spin is missing from the sweep (2026-11-16)

Read-only notes for i113 ("the sweep's `fast()` counts spin"), left for a stretch with the owner near (`ship/motion/CLAUDE.md`). No code changed. Line numbers are `ShipSweeper` at `956826f57`.

- **Spin is read but not swept.** `ShipSweeper.Moving` already reads the spin (`handle.getAngularVelocity`) and the centre of mass, and `pointVelocity(at)` adds `spin × arm`; `closingAt` uses it where two boxes touch, so a stop already sees the spin at the contact. What misses it is the path, in three places:
  1. **The gate** (`fast()`, line 339, and the re-check at line 516): `velocity.length() * seconds > ShipSpeedLimit.SAFE_STEP`, straight-line speed only. A ship spinning in place is never swept.
  2. **The path:** `Moving.step(seconds)` is `velocity × seconds × share`, and `ShipSweep.firstHit(boxes, step, obstacles, skip)` moves every box by that one step; `Obstacle.of(box, owner.step(seconds))` does the same for another ship's boxes.
  3. **The hold-back:** the share is applied as `addLinearAndAngularVelocity(-held, 0)` (line 297) and given back the same way (line 327, with the contact check at line 320 comparing linear speed only). A share can slow how fast a ship travels but never how fast it turns, so a share alone cannot keep a spinning tip out of a wall.
- **A sketch, for the owner's session:**
  1. Gate: fast when `(|v| + |ω|·R)·dt > SAFE_STEP`, R the farthest box corner from the centre of mass (the boxes are read once a step already; R can be worked out from them).
  2. Path: each box goes by its own step. At 90 degrees a second and 20 steps a second a box turns θ = 4.5 degrees a step. Its centre's `pointVelocity` × dt × share is the tangent: it ends about R·θ²/2 outside the arc, 0.003·R (0.15 of a block at R = 50), which errs toward sweeping too far. The chord to where the turned pose puts the box strays from the arc by R·(1 − cos θ/2), 0.0008·R (0.04 at R = 50). Either way, `firstHit` would take a step per box, and `Obstacle` a step per box of a ship that spins.
  3. Hold-back: hold back the same share of the spin (`addLinearAndAngularVelocity(-held, -heldSpin)`), give both back, and extend the contact check at line 320 to the angular speed.
  4. Tests: `ShipStopsTest`'s fuzz at a million fresh seeds before landing (the motion rule), a GameTest of a long deck spinning in place beside a wall (its tips must not pass it), and `shipCrashYawBench` before and after (its spinning column).
- **Cost:** gameplay-critical motion code, so the reviewer agent or a review workflow, the full CI after, and a stretch of its own.
