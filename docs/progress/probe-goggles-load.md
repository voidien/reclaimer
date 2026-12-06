## Probe Launcher: its goggles name the payload and the casings (2026-12-06, probe-goggles-load)
- The owner's Build-it `n1205f-idea-probe-goggles-load`: the Probe Launcher's goggles (and Jade, which shows the same lines) add "Payload: NAME" when one is loaded and "N casings" ("1 casing" for one) under its ready-or-lacking line, in its readout's order (`display/Readouts.probeLauncher`). The client already had both slots; the lines join the goggles' change check, so a load reaches a client looking at it.
- `ProbeLauncherBlockEntity.casingsLine` picks the singular line, as `rangeLine` does for coils.
- Lang: `goggles.void_reclaimer.probe.payload`, `.casings`, `.casings_one`.
- Tests: `ProbeGogglesTextTest` (the count reads right for 0, 1, 2 and 16), `GogglesGameTests.theGogglesReadTheProbeLauncher` (bare: "0 casings", no payload; loaded: the payload's name and "1 casing"). Faults: 2 of 2 caught.
- Decided alone: `n1206c-da-probe-goggles-words` (the words and their place).
- Decisions pending:
  - The goggles' words: "Payload: NAME" and "N casings", as the readout says them, under the state line (n1206c-da-probe-goggles-words, on the Running page).
