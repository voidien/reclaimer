## Ships: crash-shake, the camera shakes aboard a crashing vessel (2026-12-18, crash-shake)

PR 2 of the crash plan (`docs/design/ships-and-stations.md`, "Crash damage: the feel, the warning and the Repair Bay"; the owner's answer: a short shake aboard by the hit's g-force, with a client setting to turn it down or off).

- `ship/CrashShake`: `ShipCrash` calls it once a tick for a vessel whose blocks met something over the safe speed, whether or not any broke; everyone aboard (`ShipPortalTravel.crewOf`) is sent `CrashShakePayload(g)`, the speed lost in one tick's hit in g (`GForce.impact`).
- `client/camera/CrashShake` and the pure `ShakeMath`: the hit's severity runs from 0 at 5 blocks a second (62.5 g) to 1 at 150 (1,875 g); the shake peaks at 0.4 to 3 degrees, lasts 0.3 to 1.2 seconds, rises over its first 6% and falls eased to nothing, on yaw, pitch and a little roll, timed by the clock. A new hit takes over only when it shakes harder than what is left of the last. Never in photo mode. `CameraSettle` adds it after working out its roll, so the shake is never eased as a roll jump; `CameraOrderTest` holds that it has no listener of its own.
- Client config, "motion": `crashShake` (on) and `crashShakeStrength` (1.0, 0 to 2).

Tests: `ShakeMathTest` (severity from g, degrees and time, the strength, the envelope); `CameraOrderTest.theCrashShakeIsAddedOnlyByCameraSettle`; `EveryPayloadRoundTripsTest` sample; GameTest `ShipCrashGameTests.aCrashBreaksWhereItsPilotMayBuild` now also checks the seated pilot is told a hit over the safe speed.
Faults: see the ship's fault run.
Not seen in a client: the shake is to be felt with the stretch's batch client look.
Left: nothing.

## Decisions pending (for the owner)
- (n1218k-da-crash-shake-tuning) The crash shake: 0.4 to 3 degrees, 0.3 to 1.2 seconds, from a hit at 5 blocks a second to one at 150, yaw, pitch and a little roll; on by default, with `crashShake` and `crashShakeStrength` (0 to 2) in the client config's "motion" group. Decided alone (feel and the setting's id; the owner asked for the setting).
