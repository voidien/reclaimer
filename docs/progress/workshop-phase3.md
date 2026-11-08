## Addon workshop Phase 3: the template finished (2026-11-07)
- The workshop's main is at `aba9556` (`voidien/reclaimer-workshop`, remote `origin`). Phase 3 now has all of the prompt's list:
  - The template is `addons/example_addon` (folder = mod id, so `:addons:<mod_id>` for every addon). It has a Create kinetic block with a block entity (the Spin Counter: it counts turns and takes 1 stress unit per RPM), a Sable-aware block (the Locator: it projects its position out of a ship through Sable Companion), a Ponder stub, datagen for lang, block states, models and loot, two GameTests (a Creative Motor turns the counter; the locator off a ship), and its own `CLAUDE.md` and `README.md`.
  - `--for-core`: `for_core` in an addon's `gradle.properties` chooses its kind. A general Create addon compiles against Create (and the Ponder, Flywheel and Registrate jars nested in it) and runs with Create, Sable and Aeronautics only. A for-core addon also compiles against the api jar, requires `void_reclaimer`, checks `VoidReclaimerApi.API_VERSION` at start, and runs with the whole mod. `tools/new_addon.py` drops or keeps the template's `for-core:start`/`for-core:end` regions.
  - Sable Companion 1.6.0 is jar-in-jar (from `https://maven.ryanhcode.dev/releases`, as Create: Power Loader does). `runGameTestServer` and `runData` are in `gradle/addon.gradle`, with only the addon's GameTest namespace enabled.
  - The `/new-addon` skill runs the first build and the GameTests.
- Checked: both kinds were built from the generator and passed both GameTests (a general addon's run takes about 15 s). The counter test fails when the counter stops counting. The generator's self-test makes both kinds, and fails when for-core stripping or the folder renames break.

### Known issues
- **The Ponder scene has not been opened in a client, and the Locator has not been tried on a ship.** Both compile; the Locator's GameTest covers it off a ship. Phase 4's ship harness would give a sub-level to test it on.
- **Whether a for-core addon still needs CC: Tweaked at dev runtime** now that only its own GameTest namespace is enabled is untested: it keeps CC.
