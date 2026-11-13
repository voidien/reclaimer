# The ship layer (`ship/motion`)

Read `docs/design/ships-and-stations.md`, "The ship layer", before changing anything here. The rules reviews caught being broken:

- **Sable's public API only.** Sable's AGENTS.md is an unconditional no-AI policy: never read, write, build or debug Sable's code or its forks. Use `javap` signatures and measured behaviour, and report nothing to Sable.
- **`ShipLayer` is the only subscriber to Sable's physics events**, and it sets the order. Before each step come a returning ship's speeds (`ShipResume.arrive`, ahead of the sweep, so nothing in the step sees Sable's 90%), then the sweep (`ShipSweeper.beforeStep`). After it come the precision corrector, the sweep's give-back, the keeper, dust clouds' drag (`ShipDustDrag`), a test black hole's pull (`debug/DebugAttractor`), fields' pull on mass blocks (`station/MassPull`), a Station Anchor's hold (`station/AnchorHold`, after every push, so a held station ends each step still), the speed limit, then remembering each ship's speeds (`ShipResume.remember`), which the level saves. A new step goes into that order, never into a subscriber of its own.
- **The sweep never moves a ship.** It only slows one, by its share of the step, and gives the speed back after.
- **A stop is the stop rules' (`ShipStops`).** Change a rule only with `ShipStopsTest`'s fuzz passing. Before landing, raise its counts to a million on fresh seeds, then put them back. A hand-built GameTest misses what the fuzz finds in seconds.
- **Pure classes touch no Sable or game state** (`ShipSweep`, `ShipStops`, `ShipShape`, `ShipKinematics`, `debug/SweepTrace`), so they stay unit-testable.
- **Read speeds from Sable's handle on the server**, never from a client's poses: `logicalPose` minus `lastPose` is smoothed noise. `applyTorqueImpulse` and `applyImpulseAtPoint` take the ship's own frame, while `getLinearVelocity` and `getAngularVelocity` report the world's. A queued force group does nothing outside a physics tick.
- **Tests that fly ships fast** call `ShipSpeedLimitGameTests.sweepSetup()`, because config defaults don't reach an existing toml. They restore it in an `@AfterBatch`.
- **Measure motion from `ShipHistory`, not a test's own per-tick tasks.** Several tasks that reschedule themselves skip ticks, and at 200 b/s the history, sampled once a tick, can miss a mid-tick bounce by a step.
- **See what the sweep did** with `debug sweep [ship]`, `debug sweep passes <count>` and the ship overlay (O in photo mode) before guessing; **what a crash did** with `debug crash [ship]`.
