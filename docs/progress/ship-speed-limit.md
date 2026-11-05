## The ship layer, part 4: the speed limit (`ship/motion/ShipSpeedLimit`)
- **Why:** the owner asked for 200 blocks a second, lower by 50 at a time if that caused trouble. It did.
  - Sable checks for contacts once a physics step. A one-block ship flown flat into a one-block plate (`shipSpeedLimitBench`, four step positions each) passed straight through:
    - at Sable's default two steps a tick: 200 b/s 3 of 4, 150 2 of 4, 100 2 of 4, 75 2 of 4, 50 0 of 4;
    - at five steps: 200 and 150 1 of 4 each; 100 and under none;
    - at six steps: 200 2 of 4; 150 and under none;
    - at ten steps: none at any speed.
  - Overlapping isn't enough: once the ship is more than halfway into the wall when a step lands, the push out sends it out the far side. A step must stay under about a block.
- **The owner's choice (2026-11-05):** our own sweep of fast ships' paths, then 200 with Sable back at two steps, since that is cheapest per tick. Until then, 100 at six steps.
- **Done:**
  - `ShipSpeedLimit`: a ship over the limit is cut back after each physics step, its direction and spin kept, flown or not.
  - The limit is the lower of config `ships.speedLimit` (100) and `SAFE_STEP`, 5/6 of a block a step: 16.7 b/s for each step a tick.
  - `ShipLayer.stepsPerTick` counts Sable's real steps from its post-physics events, so the limit follows whatever Sable's config says. The log warns once a level when the steps hold the limit under the config's, and names the line to set.
  - Gradle `sablePhysicsSteps` writes `sub_level_substeps_per_tick = 6` into `run/config` and `run-aero/config` before runs, so dev runs and CI play at six steps.
  - The keeper now counts its steadiness in seconds, not steps, so its 1.5 seconds hold at any number of steps.
  - The overlay's motion line shows the limit, Sable's steps a tick and how often the ship was held to it.
- **Cost of six steps,** on the heaviest test scene (`everyHeavyCaseBench`, 43 ships, 7,165 blocks):

  | Steps a tick | Tick (Sable's share) |
  |---|---|
  | 2 | 1.65 ms (0.85) |
  | 5 | 2.82 ms (1.88) |
  | 6 | 2.93 ms (2.02) |
  | 10 | 4.25 ms (3.25) |
- **Tests** (`ShipSpeedLimitGameTests`):
  - `aShipAtTheSpeedLimitNeverPassesThroughAThinWall`: at the limit, the configured limit set to 200 so the steps decide it. At six steps that is 100: 0 of 4 got through.
  - `aShipIsHeldToTheSpeedLimit`: sent at 150, it goes 100.0000 one step later, straight on, its spin as it was.
  - Both suites run at six steps.
- **Faults checked:** each was caught.

  | Fault | Caught by |
  |---|---|
  | the limit ignores Sable's steps | the wall test (2 of 4 through at 200) |
  | no limit | the hold test (150) |
  | the keeper counts steps as if there were two a tick | the lock test (kept one second in) |
- **For the owner:** your own game needs `sub_level_substeps_per_tick = 6` in `config/sable-server.toml`. Without it ships are held to 33 b/s, and the log says why.
- **Known:** a fast-spinning long ship's tips can move more than a block a step while its middle is under the limit. Only the sweep will cover that.
