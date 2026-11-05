## Fix: the gravity tests' pigs no longer wander
- **Red main, 7739f253:** `GravityGameTests.aFloorFieldBringsThingsDownAndLetsGoWhenOff` failed in `tools/ci-local.sh`: the pig had walked onto the generator, a block above the floor, and in a second local run it was mid-jump when the test looked.
- **Root cause:** the tests' pigs kept their goals, so they wandered and jumped after landing. The test helper now removes a mob's goals: it still falls and is pushed, but stays where the pull puts it (NoAI would stop it moving at all, which the Sable spike's bench showed). The strict check stays.
- **Checked:** the gravity suite passed three runs in a row, and the floor test still catches gravity left off (the pig floats three blocks up).
