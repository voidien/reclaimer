## The old thruster-switch rule is gone from its last four places (2026-11-23, `stale-switch-comments`)
From the idea `t1123b-stale-switch-comments` and the known-issues line `recheck-tidy` left for it (the sweep of the Omen's lane, 2026-11-23). Every body has the thruster switch since the owner's answer of 2026-11-11 (`ThrusterFlight.hasSwitch` is always true); four places still ran or said the old rule (only a body with legs or a Mag Boots module switches).
- Closes: t1123b-stale-switch-comments
  - Closed idea, word for word: (t1123b-stale-switch-comments) **Two comments say the old thruster-switch rule:** `ToggleFlightSettingPayload`'s javadoc ("a body with legs or a Mag Boots module switches; any other body's stay on", its `!hasSwitch` branch can never run) and the javadoc of `MagBootsGameTests.aBootsModuleGivesADroneTheSwitchAndTheHold` ("a Drone has no thruster switch"). Comment and dead-branch cleanup.
- `ToggleFlightSettingPayload`: the `THRUSTERS` case no longer returns early for a body with no switch (the branch never ran). The javadoc of its `Setting.THRUSTERS` and the test javadoc the idea names were already right (fixed by `recheck-tidy`).
- `ThrusterFlight.switchedOff`'s javadoc no longer says "Any other body has no such switch"; `hasSwitch` stays as the one place that says so, and `switchedOff` and `debug thrusters` (`ModCommands`) still ask it.
- `MagBootsGameTests.aBootsModuleGivesADroneTheSwitchAndTheHold` is now `aBootsModuleGivesADroneTheHold` (the Drone's switch is no longer news), and its two messages say what failed ("a bare Drone has boots, or its thrusters did not switch off"; "with the module in, the Drone's thrusters are no longer switched off"). Nothing else names the old test name.

Seen to fail: the renamed GameTest passed cold in the batch `mag_boots` (a comment and message change and one deleted branch; no new test logic, so no fault run). The payload branch could not run: `hasSwitch` returns true for every player.

Not seen in a client: a comment, a test name and a branch that never ran; no client look.
