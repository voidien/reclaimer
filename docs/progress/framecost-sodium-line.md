## Debug: the framecost report names the performance mods that are not loaded (2026-12-10, `framecost-sodium-line`)
- The report's line was right, not wrong: a dev run does not load Sodium. Sodium 0.8.13's Modrinth jar is a `LIBRARY` launch service (`sodium_service`, a pre-launch check) that nests the real mod in `META-INF/jarjar/net.caffeinemc.sodium-neoforge-0.8.13+mc1.21.1-mod.jar`; FML's `JarSelector` warns "Attempted to select a dependency jar for JarJar which was passed in as source: sodium" and keeps the outer jar, so the nested mod is dropped. The log's discovery list still names "Sodium 0.8.13+mc1.21.1 (sodium)", but no Sodium code runs (no Sodium line in a client's `debug.log`), and `ModList.isLoaded("sodium")` is false.
- `FrameCost.drawnBy` now takes the expected list and says what is missing: "Performance mods loaded: modernfix, ferritecore, immediatelyfast; not loaded: sodium (a dev run's Sodium jar is its launch service only: docs/toolchain.md)". `docs/toolchain.md` says so under "Performance-mod compatibility"; `docs/debug-commands.md`'s framecost row too.
- Test: `FrameCostTest.anAbsentPerformanceModIsNamedWithWhy`, and the existing head test now checks the "not loaded" part.
- Fault check (`tools/fault.py "unit *FrameCostTest"`): FAULTS
- Closes: n1201f-framecost-sodium-line
- Not seen in a client: the line is in the report file only and is pure, tested above; the client logs of eight runs (w21, w25) already show the old line's "sodium" gap.

## Decisions pending (for the owner)
- (Decided alone: tools.) The report says Sodium is missing rather than the build being changed to load it: loading the nested jar in dev runs changes every client look and client test from now on, so it is the idea below, not this PR.
- (Still a question: tools, but it changes every check.) Every client look so far ran without Sodium, though `CLAUDE.md` says the dev runs always carry it. A build step that unpacks the nested Sodium jar (and its four nested Fabric API jars) into `localRuntime` would make it real; then a round of client looks would show whether anything of ours breaks under Sodium.
