## shaded-all-sun: the Solar Panel, the Greenhouse and the Backup Core say "Shaded" too (2026-11-27)

The owner's answer on row `n1126h-shade-rule-for-all-sunlight` ("Keep: one rule for all sunlight" and "the panel and Greenhouse say Shaded too"; the Backup Core too, asked directly before the stretch). The shade rule of `tracker-shade-near` already covered everything that reads `Sunlight.at`; only the trackers said so.

- `Sunlight.sayShaded` adds the one line, "Shaded: something stands above it" in gold, wherever part of the light is taken (`Sunlight.shaded`): under the sunlight line of a Solar Panel and of a Greenhouse (not when they are dark: the "No sunlight" line says that), and under a Backup Core's "Sunlight towards the next" line. Goggles and Jade both, as they share the lines.
- One lang key for all, `goggles.void_reclaimer.shaded`; the trackers' own key `goggles.void_reclaimer.solar_tracker.shaded` is gone and they use the shared one, with the same words.
- Test: `ShadedLineGameTests.aPanelAGreenhouseAndABackupCoreSayShadedUnderABlock` (open sky: none says it; a block four above each: all three do, and the panel's light is one step down). The tracker's test reads the shared key.
- Closes: n1126h-shade-rule-for-all-sunlight

Client look: in the test client with goggles on, a block four above each: the Solar Panel reads "Sunlight: 90% of full, 9 FE a tick" with "Shaded: something stands above it" in gold under it; the Greenhouse (dry) reads "Out of water: it makes nothing" and the Shaded line; the Backup Core reads its charges, "Sunlight towards the next: 2%" and the Shaded line; a panel under an open sky reads 100% and no such line. Picture `shaded-panel-greenhouse-core.png`.

Faults caught (4 of 4, `tools/fault.py`, cold): the line taken out of the panel ("a panel under a block close above does not say Shaded"), out of the Greenhouse ("a greenhouse ... does not say Shaded (sun 0.9)"), out of the Backup Core ("a Backup Core ... does not say Shaded"), and `Sunlight.sayShaded` turned round ("under an open sky: panel true, greenhouse true, core true").

Rides along: `n1126h-pad-missing-for-computers` (the owner: Later) goes on `docs/approved-ideas.md` under Later.

Known issues: none. The Backup Core's screen does not say Shaded (its bar and its "why" line are as they were); the goggles and Jade do.
