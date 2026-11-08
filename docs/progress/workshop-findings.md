## Addon workshop: Phases 1 to 3 done (2026-11-07)
- The workshop is the private forge repo `voidien/reclaimer-workshop` (local copy `~/Projects/reclaimer-workshop`). It leaves this repo untouched apart from the api jar (`docs/progress/api-jar.md`, folded).
  - **Phase 1, the reference library:** `refs.lock` and `tools/refs.py` (pinned, scanned for a no-LLM AGENTS.md). There are pages for Ponder, Flywheel, Registrate, Create: Hypertubes, Create: Power Loader and Steam 'n' Rails (the 1.21.1 port, PoppyBlossom/Railway-1.21.1 0.3.0-beta.2, the version our 2026-10-30 spike loaded). Create, Sable and Aeronautics/Simulated get our own calls only.
  - **Phase 3, the addon template:** `addons/example` (it posts a chat line on `MilestoneReachedEvent`), the shared `gradle/addon.gradle`, `tools/new_addon.py` with its self-test, and the `/new-addon` skill.
- The example built against the api jar from `~/.m2` and through `-PreclaimerDir=../reclaimer-main` (a composite build; the substitution resolved to the project). A `runServer` smoke test loaded it and reached "Done".
- Full CI on `70f01a0f`: green (997 s).

### Known issues
- **A dev run without CC: Tweaked crashes on server start.** Outside production NeoForge registers our GameTests: `GameTestHooks.addGameTestMethods` reflects every holder's methods, and `CCPeripheralGameTests` names CC types, giving `NoClassDefFoundError: dan200/computercraft/api/peripheral/GenericPeripheral`. Players are unaffected (production registers no GameTests), and our dev runs always have CC. The workshop's addons now run with CC: Tweaked.

## Ideas for the owner
- **An api hook to suspend thruster flight (2026-11-07, from the Hypertubes reading).** Hypertubes moves a travelling player with `moveTo` on both sides, and the persistent-data flag `hypertube_travel` marks the trip (`TravelManager.hasHyperTubeData`). Our `ThrusterFlight.isActive` doesn't know about it, so client thrust and drag fight the tube, and `ServerFlightHandler`'s speed check corrects the player at tube speed. Compat can't reach `ThrusterFlight` through the api jar. A small api extension point fixes it: a registered predicate ("this entity's flight is held by something else") or a cancellable event. Hypertubes compat (Phase 5) needs it, and so would any mod that moves the player.
- **Keep CC types out of GameTest method signatures (2026-11-07).** Load them by reflection, or move those tests to a class registered only when `computercraft` is loaded. A dev run without CC (an addon's, or testing the "optional" claim) then starts. Small and test-only.

## Decisions pending (for the owner)
- **New Create addons and Create's AGENTS.md (2026-11-07).** Create's own repo carries the same no-LLM AGENTS.md as Sable and Simulated: it bars AI use, including comprehension and documentation. Default: Create's source is never fetched or read. Its workshop page lists only our own calls, and addons call its public API from our own code, as this mod already does. Is making new Create addons this way inside your line? My view: yes.
- **The Steam 'n' Rails target is a port (2026-11-07).** The 1.21.1 build is PoppyBlossom/Railway-1.21.1 (LGPL-3.0, no AGENTS.md), not the original team's repo, which stops at 1.20. Default: build its compat against the port.
