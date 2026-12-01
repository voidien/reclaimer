# The ship layer (`ship/motion`)

Read `docs/design/ships-and-stations.md`, "The ship layer", before changing anything here. The rules reviews caught being broken:

- **Sable: use it, never copy or edit it (owner, 2026-11-28; n1201a-r-sable-boundary).** Our code may use and hook Sable's internal classes (`ServerSubLevel`, `LevelPlotMixin`), tied to the pinned 2.0.x range. Reading its code for interop is fine (names, `javap`, a published sources jar). Never copy it into ours, never write, build or debug Sable's own code or its forks (its AGENTS.md no-AI policy), and report nothing to Sable.
- **`ShipLayer` is the only subscriber to Sable's physics events**, and it sets the order (`docs/design/ships-and-stations.md`, "The ship layer", the step's order). A new step goes into that order, never into a subscriber of its own.
- **The sweep never moves a ship.** It only slows one, by its share of the step, and gives the speed back after.
- **A stop is the stop rules' (`ShipStops`).** Change a rule only with `ShipStopsTest`'s fuzz passing. Before landing, raise its counts to a million on fresh seeds, then put them back. A hand-built GameTest misses what the fuzz finds in seconds.
- **Pure classes touch no Sable or game state** (`ShipSweep`, `ShipStops`, `ShipShape`, `ShipKinematics`, `debug/SweepTrace`), so they stay unit-testable.
- **Read speeds from Sable's handle on the server**, never from a client's poses: `logicalPose` minus `lastPose` is smoothed noise. `applyTorqueImpulse` and `applyImpulseAtPoint` take the ship's own frame, while `getLinearVelocity` and `getAngularVelocity` report the world's. A queued force group does nothing outside a physics tick.
- **Tests that fly ships fast** call `ShipSpeedLimitGameTests.sweepSetup()`, because config defaults don't reach an existing toml. They restore it in an `@AfterBatch`.
- **Measure motion from `ShipHistory`, not a test's own per-tick tasks.** Several tasks that reschedule themselves skip ticks, and at 200 b/s the history, sampled once a tick, can miss a mid-tick bounce by a step.
- **See what the sweep did** with `debug sweep [ship]`, `debug sweep passes <count>` and the ship overlay (O in photo mode) before guessing; **what a crash did** with `debug crash [ship]`.
- **A turn is swept in pieces** (`ShipSweep.pieces`); a share holds back spin too. A touch is judged at each ship's share (`heldClosing`); against blocks, `ShipStops.turnStop`, which adds no turning energy.
- **Sable does not carry a flyer** (a client look, 2026-11-30): one at rest on a keel, which Sable counted as on the ship, stayed put when `debug shipspeed 10 0 0` set the ship going, and was let go 23 blocks on; one 0.3 blocks off was never tracked. A flyer keeps a ship's speed only in its own momentum (`ShipFrame`); a move by no flight carries riders itself (`Jumps.carry`).
