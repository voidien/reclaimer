## Two fixes from the parked client check (2026-11-13)
The two fixes on `forge/parked/client-check` (2026-11-01), parked "before moving machines" with no reason given; the audit of 2026-11-13 found them never landed.

- **Helper drones flew tail first** (5462fb12): the mining probe model's nose is its +Z, so `HelperDroneRenderer` turns it half round, as the Drone's rig spec already does (`body_rigs/drone.json`, `"yaw": 180`).
- **The launch muzzle was the tower top, not the gun's mouth** (from e279eff3): `LaunchPad.muzzle` is now where the model's barrel ends at full wind-up, 10.95 blocks up and 7.39 past the pad's centre (`MUZZLE_HEIGHT`, the new `MUZZLE_FORWARD`), so the launch smoke, sound and sky streak leave from the barrel (payloads leave as events, not as flying entities). `LaunchPadTest.theMuzzleIsTheMouthOfTheModelsGunAtFullWindUp` works the mouth out of `mass_driver.geo.json` and the wind-up angle (`LaunchAnimation.WINDUP_DEGREES`). The parked commit's other change, the test scene's motor speed, is on `main` another way (`Config.MASS_DRIVER_MIN_RPM`).

**Tests:** `LaunchPadTest` (the new model test, and the muzzle's place updated); the launch GameTests.

## Known issues
- Neither has been looked at in a client since 2026-11-01: the drone's nose and the smoke at the barrel's mouth want a look with `tools/client-test/quick.sh`.
