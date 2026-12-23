## 2026-12-23: a plate goes in against wires, lamps and batteries (`build-against-readouts`)
- With a block in hand, a click on a block that only prints its readout now sets the block against it: Wired Hull Plate, hull lamps, Hull Battery, Solar Panel, Swarm Dish, Relay, Charging Pad, Greenhouse, Video Screen, Hull Camera, Mag Clamp, Blueprint Printer. Before, the click only printed the readout, and the way round it, Shift, flies a body down off the hull.
- An empty hand, or any item that is not a block, still reads them. Hatches, screens and the Helm keep their click. The Heater, Docking Clamp, Repair Bay and Tether Anchor worked this way already.
- `control/ReadoutClick`; no numbers, saves or networking changed. Decided alone: row `n1223e-da-build-against-readouts`.
- Tests: `HullShapeGameTests.aPlateGoesInAgainstABlockThatOnlyReadsOut`. Seen to fail: 4 of 4 faults.
- Client look: play run 26, with real clicks. A Hull Plate went in against a Wired Hull Plate, a Hull Lamp, a Hull Battery and a Relay, and on top of a Charging Pad, where the outline showed it; an empty hand then read each of the five.
