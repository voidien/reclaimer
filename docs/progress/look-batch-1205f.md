## The 12-05/06 stretch's batch client look, and its answers moved (2026-12-06, look-batch-1205f)
- The stretch's one batch look (the owner's answer at its briefing: client looks in one batch near the end), at main after the Data Monolith's readout landed.
- Client look (readouts): `~/Projects/reclaimer-audit/lanes-1205f/readouts-look.sh` (a Holo Projector per kind, `holo ~24 ~ ~6 look`, at main `806f1b6ec`) for the Fabricator, Artificial Mass, Station Anchor, Probe Launcher and Data Monolith: each readout's lines fit their plate, none cut or overlapping; the Station Core's was seen earlier in the stretch. Nit: energy reads "100000 FE" with no thousands separators, where the Control tab's pane reads "20,000 FE".
- Client look (names-jade): `~/Projects/reclaimer-audit/lanes-1205f/jade-names-look.sh` (a block set and named by `/data merge block`, looked at, GUI scale 2 and 3): a Gravity Generator named "Ore bay lift" and a bell named "Dinner bell" show the name in grey italics under Jade's title; a chest named "Ore chest" (vanilla Nameable: the title is already the name) shows no second line, as designed. A Drone's eye is low: the script aims with `/tp @s ~ ~ ~ facing ~ ~1.25 ~3`, or the crosshair passes over a bell or chest.
- `docs/history/running-decisions-answered.md`: the Running page's 34 answers of 12-05/06 (all 34 open rows; 28 Keep, 6 ideas Build it: n1205d-idea-gravity-state-keys-test, -fault-spots-first, -titled-kind-check, -debug-readout-command, -station-rig-helper, -debug-name-command).

## Ideas for the owner
- n1205f-idea-probe-goggles-load: give the Probe Launcher's goggles its payload and casings lines, as its readout now has. (section: control)
- n1205f-idea-light-lane-same-checkout: `tools/light.sh` waits while a heavy job runs in the same checkout; the two broke each other's compile once this stretch. (section: tooling)
- n1205f-idea-brief-stop-check: every agent brief's first step checks the clock against its stop time. (section: tooling)
- n1205f-idea-ship-name-x-check: a fastTest check that no two ship-naming GameTests share an X (`nameShip` names a ship by X alone). (section: tests)
- n1205f-idea-monolith-raise-debug: a debug command that raises an unraised Data Monolith on the spot, so its raised readout lines get a GameTest and a look. (section: tests)
- n1205f-idea-extension-list-skip-singletons: `ExtensionPointsListedTest` skips single-instance enums (one constant, `INSTANCE`); a Jade provider enum cost names-jade a whole ship run. (section: tests)
- n1205f-idea-control-tab-live: the Control tab asks for its rows again every second or so while a row is picked, so the detail pane shows live state. (section: control)
