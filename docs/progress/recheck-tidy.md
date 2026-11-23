## Three javadocs say what the code did before (2026-11-23, `recheck-tidy`)
From the decision row `t1123c-recheck-tidy` and the ideas `t1123b-gforce-javadoc` and `t1123b-stale-switch-comments` (known-issues-recheck4), built on the owner's answer of 2026-11-23 to the row, "Build the two comment fixes now, keep the other five on the list". Comments only, no code changed:
- `GForceMeter.blackHole` said only a player's flight and the ships are pulled by a black hole; since `bh-pull-loose` the loose things `#void_reclaimer:pulled_by_black_holes` names are pulled too, by `BlackHoleGravity.pullLoose`. It now says what the meter reads (a player's) and where the vessel and the loose things are pulled.
- `ToggleFlightSettingPayload.Setting.THRUSTERS` said a body with legs or a Mag Boots module switches and any other body's thrusters stay on; every body has the switch since the owner's answer of 2026-11-11 (`ThrusterFlight.hasSwitch`).
- `MagBootsGameTests.aBootsModuleGivesADroneTheSwitchAndTheHold` said a Drone has no thruster switch; it has no boots, and the test switches the thrusters off itself.
- Closes: t1123b-gforce-javadoc, t1123b-anchor-spectator-pages

Seen to fail: nothing to fail, comments only; compile and `fastTest` are the check that a javadoc `{@link}` still resolves.

Not seen in a client: nothing a player sees changed.

## Known issues
- Left alone on purpose, as the row says: the `!hasSwitch` guard in `ToggleFlightSettingPayload`'s `THRUSTERS` case can never run (`hasSwitch` is always true), so the idea `t1123b-stale-switch-comments` stays open for it; the test's own name and two of its assertion messages ("the module gave the Drone no thruster switch") and the javadoc of `ThrusterFlight.switchedOff` ("Any other body has no such switch") still say the old rule.
