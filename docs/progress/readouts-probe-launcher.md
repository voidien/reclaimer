## Control Panel, readout kinds: the Probe Launcher (2026-12-05, readouts-probe-launcher)
- From row(s): cp-readout-coverage (a readout for each far screen block, one PR each), cp-trial-rows (decide and log); the Control Panel plan's PR 33. Builds on `readouts-fabricator`.
- **What changed:**
  - `display/ReadoutKinds`: a new titled kind, `probe_launcher` (`PROBE_LAUNCHER`, a method reference to `probeLauncher`), reading the nearest Probe Launcher, or the pinned one, through the existing pin (`nearest`).
  - `display/Readouts`: the pure formatter `probeLauncher` and its snapshot `ProbeLauncher`, in the goggles' order: "PROBE LAUNCHER", "Ready to fire" or what it lacks in its screen's words ("Needs a payload", "Not enough power", an unknown word as "Can't fire: ..."), "Payload: NAME" when loaded (cut with ~ past 39 characters), "N casings", "Energy X / Y FE", "Range: R blocks, with C coils" ("1 coil"), then "Fires blind, the way it faces" or "Aimed at x y z".
  - `probe/ProbeLauncherBlockEntity.missing()` is public, so the readout says what its goggles say.
  - `datagen/ModDataMapProvider` + `readout.json`: the Probe Launcher mapped; `datagen/ModLangProvider` + `en_us.json`: "Probe Launcher".
  - Docs: `docs/design/extension-points.md` (the `readout` row's built-ins), `docs/design/plans.md` (the built-in readouts), `docs/design/ships-and-stations.md` (the Probe Launcher's readout).
- **Tests:**
  - `ReadoutsTest` (unit): `theProbeLauncherSaysWhatItLacksItsLoadPowerReachAndAimAsItsGogglesDo`, `theProbeLauncherFitsWithALongNameAndTheLargestNumbers` (every state word and an unknown one, an 80-character name, the largest numbers, within 8 lines of 48 characters).
  - `gametest/control/BlockReadoutGameTests.aProbeLaunchersReadoutFollowsItsLoadAndItsEnergy` (538_000, 80, 10_000): a new launcher needs a payload, has 0 casings and no energy; a payload and 3 casings loaded move it on to "Type where to aim" with the payload named; 100 FE and a target show on its energy and aim lines.
  - `BlockReadoutCoverageGameTests`: the Probe Launcher off `STILL_MISSING` (one left: the Data Monolith). `ourKindsWithATitleSayTheyHaveOne` takes it as titled with no change (it has no list).
- **Seen to fail:** unit, 3 of 3 (light lane): "1 casings"; a target shown over blind fire; the payload name not cut. GameTests, 3 of 3 (baseline 3 of 3 green): the energy read as 0 ("given 100 FE and a target it reads"), the casings read as 0 ("loaded it reads"), and the launcher's line taken out of the generated `readout.json` ("void_reclaimer:probe_launcher has no readout entry"). The first unit fault's first run "proved nothing" because a GameTest compile in the same worktree raced its `compileJava`; it was caught on its rerun.
- Not seen in a client: one batch look at the stretch's end (the holo look command).
- Left: the client look (the stretch's batch look). From the one check (main session, 2026-12-05, no must): the state words in `Readouts.probeState` are English copies of the screen's `screen.void_reclaimer.probe.*` lang lines, as the other kinds' lines are server-side English; a change to one wording does not reach the other (a test could hold them equal, or the readout could send translatable lines).
- Old wording: none.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1205f-da-readouts-probe-launcher-1: the lines are the goggles' in their order (title, ready or what it lacks in the screen's words, energy, range with coils, blind or "Aimed at x y z"), with "Payload: NAME" and "N casings" added after the state. Why: the goggles' own words, plus the load the plan asks for, which the goggles do not show.
- Decided alone, yours to undo: n1205f-da-readouts-probe-launcher-2: a payload name is cut with "~" at 39 characters. Why: the longest that keeps "Payload: " within 48 characters, as the Fabricator's names are cut.
- n1205f-readouts-probe-launcher-q1: the plan's "the last launch's state" would need the launcher to remember its last shot (new saved data). Built: no new field; the state line is whether it can fire now and what it lacks. Recommended: keep it so; a remembered last shot only if you want one.
