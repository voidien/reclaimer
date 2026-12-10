## Control Panel: the Gravity Generator settings from afar (2026-12-09, control-settings-gravity)

Control Panel plan PR 39 of 64 (`cp-plan-final.json`, `control-settings-gravity`).
- `control/ControlSettings`: the Gravity Generator's built-in settings, in row order: `gravity_generator/on` (a Toggle through `setOn`, first, as `cp-generator-onoff` and `cp-settings-shown` set), `mode` (Choice point/plane), `shape` (Choice sphere/box, greyed in point mode), `radius`, `strength` (-1 to 1 in tenths, Shift 0.5) and `width`/`height`/`depth` (shown only while the field is a box). Sizes run 1 to `gravityMaxRadius`, read at each call; steps are the screen's (1, Shift 8). Each write is the setter its screen button calls.
- Lang: `control_setting.void_reclaimer.gravity_generator.*` (On, Mode with Point/Plane, Shape with Sphere/Box, Radius, Strength, Width, Height, Depth). The rows' values reuse the screen's own words (`screen.void_reclaimer.gravity_generator.blocks`, `.percent`, `.switch_on`/`_off`, `.shape.*`).
- `docs/design/ships-and-stations.md`: the generator's settings from afar.
- Tests: `ControlSettingGameTests.theGeneratorsSettingsSetWhatItsScreensButtonsSet` (each button against its write on a twin, the steps, shape inactive in point mode, the box sides hidden unless a box), `aGeneratorWriteChangesItsFieldInTheSameTick` (`GravityFields.changed`: the field's new radius and the switch's dark in the same tick), `theOnSettingNeverOverridesRedstone`, `theGeneratorsSizesFollowTheConfiguredLargestRadius` (batch `control_setting_config`), and the lingering-plot test now carries a generator too. `ControlSettingLangTest` covers the new keys.
- Not seen in a client: the settings show in the Control tab only once control-setting-rows (PR 42) lands; looked at then.

## Decisions pending (for the owner)
- `n1209n-da-gen-shape-choice`: the shape is a Choice of `sphere`/`box` ("Sphere"/"Box"), not a "Box" toggle, so the row reads as the screen's Shape button does (layout and wording; the plan named no shape options).
- `n1209n-da-gen-radius-shown`: the radius row stays shown while the field is a box, as the owner's `cp-settings-shown` lists it without a condition (the screen hides its radius stepper then); a write to it keeps the sphere's radius for when the shape goes back.
- `n1209n-da-gen-value-words`: the rows' values reuse the screen's words ("16 blocks", "30%", "On"/"Off", the shape the field is now), the mode's the new option names "Point"/"Plane" (wording).
