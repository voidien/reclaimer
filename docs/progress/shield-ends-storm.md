## 2026-12-21: The Climate Shield ends the electricity addon's storm on Earth (`shield-ends-storm`)
- Once the Climate Shield is up, the storm of Create: Advanced Electricity ("stormy") no longer reaches a player on ruined Earth: no push on a flying body, no gusts, no wind sound. The Shield's own title says "The storms are over." Until it is up the storm blows as before (the owner's answer on row n1221j-storm-on-earth).
- `StormInSpace.blows` asks `ClimateShield.isUp` beside deep space, so the two mixins that already hook the addon's client (`StormInSpaceMixin`, `StormSoundInSpaceMixin`) need no new hook. The Shield's flag is synced to every client on Earth. Taken down with `debug shield down`, a storm that is still on blows again.
- Tests: `StormInSpaceTest.aStormBlowsNeitherInDeepSpaceNorUnderTheClimateShield`, `ClimateShieldGameTests.raisingItEndsTheAddonsStormOnEarth`. Seen to fail: two faults with `tools/fault.py`, one for each test, run in the ship before its verify, which stops on one not caught.
- Client look: a Drone at 200 over ruined Earth, dampener off, `/weather stormy`. Shield down: white gust particles, and `debug flight` read 2.10 b/s a second pushed from outside its flight step. `debug shield up` in the same storm (`/stormy`: 572 seconds left): no gusts, and nothing pushed in 10 s. The wind sound was not heard: the test client has none.
- Known issues: none.

## Decisions pending (for the owner)
- (n1221r-q-shield-turbines) The addon's wind turbines on ruined Earth still make more in one of its storms with the Climate Shield up. Default taken: left as built, only what the storm does to a player ends.
