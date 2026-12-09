## Relics: each wreck's beacon sends a kind of signal (2026-12-08, relic-signal-kinds)

- The ambience plan's `relic-signal-kinds` (IDEA-007, the owner's answer n1207d-signal-kinds: "distress from ships, industrial from freighters and platforms, anomaly from the earlier minds"). A new synced datapack registry `void_reclaimer:relic_signal` (`api.relic.RelicSignal`: a HUD `color` and an optional `name`, else the translation `relic_signal.<ns>.<path>`) ships with `distress`, `industrial` and `anomaly` (Distress, Industrial, Anomaly). `RelicDesign` gains an open `signal` id (default `void_reclaimer:distress`; an id no pack registers is kept as loaded, and `DatapackChecks` names it at load).
- The built-in designs: the ships send distress, the cargo section industrial and the minds anomaly; the two unclear wrecks send what their frame would (the hulk distress, the lattice anomaly), so the signal never tells what only their logs say (`BuiltinRelics.signalOf`).
- `RelicScanner.Mark` and the new `RelicBeacons.Beacon` carry the signal, and so do `RelicScanPayload.Result` and `RelicBeaconsPayload` (both payloads changed shape; server and client are one jar). The client keeps drawing as before: the arc and the words that show the kind are `relic-signal-arc` and `relic-signal-words`. Nothing is saved: beacons and marks are worked out from the field each time.
- No CC: the plan's line "the scanner's peripheral reports it" had nothing to go on, as the Relic Scanner is a body module with no block or peripheral (row n1208k-signal-cc).
- Tests: `RelicSignalCodecTest` (unit): no signal reads as distress, a bare id is ours, an unknown id is kept and written back, a kind's colour and name. `EveryPayloadRoundTripsTest` round-trips both payloads with a signal no pack registers. GameTests: `RelicGameTests.aPacksSignalKindLoadsAndItsDesignSendsIt` (the test pack's `void_reclaimer_test:hum` loads beside the three, the pack's stone wreck sends it, six built-in designs send theirs) and `RelicScannerGameTests.marksAndBeaconsCarryTheirWrecksSignal` (every mark of a ping, and the beacon at it, carries its design's signal).
- Seen to fail: FAULTS_RESULT
- Docs: `docs/design/relics.md` ("Signals"), `docs/design/extension-points.md` (the registry, the design's field).
- Not seen in a client: nothing a player sees changes in this PR (no new text is drawn yet).
- Known issues: none.

## Decisions pending (for the owner)

- (n1208k-signal-registry) API and data: the registry `void_reclaimer:relic_signal` with `color` and an optional `name`, and a design's `signal` field defaulting to distress (an unknown id kept). Default: this shape.
- (n1208k-signal-by-wreck) Gameplay and story: which built-in wreck sends which signal, the hulk sending distress and the lattice anomaly by their frames, not their logs. Default: this.
- (n1208k-signal-colours) Art: the HUD colours, distress red (0xE0533D), industrial amber (0xE0A030), anomaly violet (0x9A6CFF), used once the arc draws them. Default: these.
- (n1208k-signal-cc) The CC surface: none for now, as the scanner is a body module; a later body peripheral or a Survey Scanner reading could report it. Default: none until asked.
