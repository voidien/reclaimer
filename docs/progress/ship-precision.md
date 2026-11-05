## Sable precision, measured (`shipPrecisionBench`)
- **Why:** the owner asked for it before asteroids drift as ships. SpaceSimulation's notes claimed slow motion is lost to single precision.
- **Measured:** a small ship drifting at 0.1 to 8 blocks a second, at 1,000 to 315,000 blocks from the origin, and spinning far out. Each run builds the ship, lets it rest 20 ticks, pushes it through the centre of mass (as `debug shipspeed` does), and runs for 100 ticks.

  | Out from the origin | 0.1 b/s | 0.5 b/s | 1 b/s | 4 b/s | 8 b/s |
  |---|---|---|---|---|---|
  | 1,000 | asleep (35%) | 97% | 101% | 100% | 91%, then left the loaded area |
  | 5,000 | 0% | 70% (fixed steps of 0.0176) | 105% | 97% | 91%, then left the loaded area |
  | 50,000 | 0% | 0% | 0% | 70% | 105% |
  | 315,000 | 0% | 0% | 0% | 0% | 0% |

  - Spins far out: 0.2 and 0.5 radians a second are exact (steps within 0.2%). 0.05 falls asleep at tick 41.
- **What it means:**
  - **The claim holds, for moving in a line.** A ship's step is rounded to a size that grows with its distance from the origin; turning is not affected.
  - **Sleep:** a ship slower than about 0.1 blocks or 0.1 radians a second stops after two seconds.
  - **Drifting asteroids:** they must stay near the origin, or move faster than the step at their distance. Slow docking far out sticks for the same reason.
  - **Tests:** GameTests that move a ship in a line must run within a few thousand blocks of the origin. The held-bodies spike's "drifting" decks, 300,000 blocks out, only ever turned. Its carry results hold for spin, not drift.
- **Also found:** `addLinearAndAngularVelocity`, as Fracture uses it, and an impulse both set a ship's speed. The far-out failures came from the rounding, not from the call.
- **Docs:** `docs/design/plans.md` takes the owner's answers on the Space Engineers ideas, components, wear and G-force, the three follow-ups, and the reviewed build order. `docs/design/ships-and-stations.md` gets a "Sable precision" note, and `docs/debug-commands.md` the bench.
