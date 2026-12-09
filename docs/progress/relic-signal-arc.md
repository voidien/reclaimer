## Relics: the Signal Mapper draws each signal's bearing as an arc that narrows (2026-12-08, relic-signal-arc)

- The ambience plan's `relic-signal-arc` (IDEA-007, the owner's answers n1207d-signal-hear: "the Relic Scanner, as an arc that narrows", and n1207a-typed-signals). Stacked on relic-signal-kinds, whose scanner marks carry their signal.
- `client/hud/SignalArc` (pure): half the arc's width, 40° at the scanner's range (`relics.scanRange`) or past it, straight down to 3° at the wreck; the arc's pixels on the map's rim, one per pixel of its length, none twice; the kind's colour from the synced `relic_signal` registry, else a built-in's, else the scanner's amber.
- `SignalMapperLayer` draws one arc for each of the Relic Scanner's last marks while they show (`RelicScannerLayer.shownMarks`: a scanner or the Mind's Eye, within the cooldown, no ion storm), 3 pixels in from the rim, with the relic's diamond at its middle in the same colour. The scanner's marks on the screen are unchanged.
- Tests: `SignalArcTest` (unit): the arc narrows at every step in, 40° at and past the range, 3° at the wreck, the half-way width; due east and due north land on the right and top of the rim; a wide arc has more pixels than a narrow one, about its length, none twice; nothing for a wreck right on the body. No GameTest: client only, with no server or data part (the signal reaching the client is relic-signal-kinds' `RelicScannerGameTests.marksAndBeaconsCarryTheirWrecksSignal`).
- Seen to fail (`tools/fault.py`, 5 of 5 caught): the width share left unclamped past the range (77° for 40), the arc widening as the body closes in (3° at the range), the bearing's axes swapped (east drawn at x 31 for 61), the de-duplication dropped (42 pixels, 39 distinct), a quarter of the steps (12 pixels for about 40).
- Docs: `docs/design/ui.md` (signal arcs), `docs/design/relics.md` ("Signals").
- Client look (2026-12-09, `solo-1208b/relic-signal-arc/look.sh`: a Mech with a Relic Scanner and a Signal Mapper side by side, `J` pinged 300 blocks east of the nearest wreck, then moved out along the same line): on the Signal Mapper's rim each mark is an arc in its kind's colour (red and purple), short at 300 blocks, about a quarter of the rim at 6,000 and longer still at 11,500, and from 2,000/2,000 off the arcs sit on the top-left rim, the way to the wrecks. The marks and arcs share the rim without hiding each other's middle mark.
- Known issues: none.

## Decisions pending (for the owner)

- (n1208k-arc-and-marks) Gameplay rule: the answer n1207a-typed-signals says "bearing only, clearer when close", but the Relic Scanner's marks on the screen (each wreck's place and distance) are kept, and the arc is drawn on the Signal Mapper beside them. Default: keep the marks, a reversible choice; the other is to drop the screen marks so a signal is a bearing only.
- (n1208k-arc-numbers) Numbers: the arc 40° each side at the scanner's range, narrowing in a straight line to 3° at the wreck. Default: these.
- (n1208k-arc-icon) Art: one icon for every kind (the relic's diamond), told apart by colour only; the plan named an icon by kind. Default: colour only until the art pass draws three icons.
- Decided alone, yours to undo (n1208k-da-arc-layout): the arc drawn 3 pixels in from the map's rim, one pixel thick, with the diamond at its middle (screen layout).
