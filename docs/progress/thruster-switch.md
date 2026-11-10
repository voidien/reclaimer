## Mag Boots 4.1a: the thruster switch on X (2026-11-10)
The first PR of held bodies plan step 4.1 (the owner's answer on "Stretch Calls 11-10b": X toggles thrusters and boots together). The boots themselves come next; this is the switch they hang on.

- `FlightSettings.thrustersOff` (saved as `thrusters_off`, off in old saves, synced with the other toggles) and `ToggleFlightSettingPayload.Setting.THRUSTERS`, which only a body with legs (`Bodies.walks`) can toggle. The action bar says "Thrusters: OFF. You walk, jump and drift." or "Thrusters: ON."
- `ThrusterFlight.switchedOff`: such a body does not fly (`isActive`), cannot engage (`canEngage`) and is never engaged (`engagedNext`), in zero-G too, where it drifts. So in a field's hold Space jumps instead of taking off.
- Keys: `ModKeyMappings.TOGGLE_THRUSTERS` on X in the body's key context; `TOGGLE_RCS_LOCK` moved to the Helm's context, so X at the Helm is still the RCS lock and neither fires for the other. NeoForge's Controls screen marks the two red, as it does Left Alt's pair.
- Tests: `FlightInputTest.theThrusterSwitchRoundTripsAndIsOnForOldSaves`; GameTest `FlightGameTests.aMechSwitchesItsThrustersOffAndADroneCannot` (two faults caught: the check in `isActive`, the legs check in the toggle).
- Not seen in the client yet: the key press itself (the `client-test` skill), with the boots PR.

## Decisions pending (for the owner)
- **X away from the Helm no longer toggles the RCS lock.** It did, from anywhere; now it is the thruster switch there (bodies with legs only) and the RCS lock only while seated. Default taken: split by seat, as the plan says. Say if the RCS lock should stay reachable on foot under another key.
