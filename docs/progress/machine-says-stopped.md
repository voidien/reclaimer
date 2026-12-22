## 2026-12-21: The Electrolyzer and the Spinner say why they stand still (`machine-says-stopped`)

Found by reading the code in the known-issues sweep.

- An Electrolyzer stops once either gas tank is full, so one whose oxygen is piped away and whose hydrogen is not stands still for good. Its goggles and Jade said only "Progress: 0%" and the tanks' numbers. They now say in gold what stops it: "Stopped: its hydrogen is full, pipe some out" (or its oxygen), "Idle: it needs more water", "Idle: its shaft is too slow, it needs 16 RPM", or switched off in the settings.
- The Spinner the same: too slow a shaft, no High-Purity Graphite, or "Stopped: its output is full, take the thread out".
- Each machine's tick and its goggles ask one method (`stopped()`), so the line cannot drift from the rule. When they run is as before.
- Docs: `docs/design/machines-and-materials.md`, "Goggle tooltips".
- Tests: `MachineGameTests` (`electrolyzerSplitsWaterIntoGases`, `electrolyzerStopsWhenOutputsAreFullOrSwitchedOff`, `spinnerSpinsGraphiteIntoThread`, `spinnerWaitsWhenItsOutputIsFull`) read the line in each state, and none while the machine works.
- A row on the Running page (decided alone, yours to undo): `n1221l-da-machine-says-stopped`.

Not seen in a client: the tests read each line; they show where the machines' other goggle lines already do.
