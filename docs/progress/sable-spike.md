## Sable spike: ship cost, and bodies held to a turned deck (2026-11-05)
The owner asked for the spike before deciding between keeping Sable (option A) and our own physics (B or C). Both halves ran headless on the GameTest server, and the first also in the client.

**Ship cost** (`ShipCostBench`, three runs; `debug shipcost`): Sable's physics step against the 50 ms tick.
| Case | Tick, mean ms | Physics, mean ms | Physics, slowest ms |
|---|---|---|---|
| Nothing | 0.18–0.19 | 0.07–0.09 | 0.24–1.81 |
| Station, 5,736 blocks | 0.26–0.44 | 0.08–0.10 | 0.92–1.38 |
| 40 rocks drifting into each other | 0.61–0.84 | 0.39–0.44 | 0.85–3.71 |
| Shuttle through a 16 x 16 frame | 0.27–0.46 | 0.09–0.13 | 0.15–1.51 |
| 16 fans running aboard | 0.45–0.69 | 0.12–0.17 | 1.08–3.31 |
| All of them, 43 ships | 1.41–1.46 | 0.65–0.69 | 3.52–9.09 |
- Ship count: 10, 20, 40, 80, 160 rocks took 0.28, 0.26, 0.39, 0.62, 0.92 ms: about 5 µs a ship over a fixed 0.1–0.2 ms (ten physics steps a tick even with no ships).
- Block count: stations of 1,704, 5,736 and 20,712 blocks took 0.08, 0.08, 0.11 ms: a ship at rest costs about the same whatever its size.
- In the client (integrated server, software rendering under Xvfb, so frame rates only compare cases): tick 2.5–5.1 ms mean, physics 0.3–1.4 ms; frames 116 with nothing in view, 75 looking at the station, 113 at the rocks, 119 at the shuttle and the machines.
- Two slow ticks of 22 and 28 ms in the first run were outside physics and did not come back in two more runs (JIT or GC).
- **Verdict:** Sable is not a performance problem on the server: under 1.5% of the tick budget with every worst case at once.

**Bodies held to a turned deck** (`StationFrameBench`, two identical runs): a 9 x 9 deck turned 0° to 180°, a pig (a 0.9 cube) and an armor stand (a player's thin tall box) pulled onto it at normal gravity, pushed along it at 0.2 blocks a tick, then the deck spun.
- Square to the world (0°, 90°, 180°) both rest exactly on the deck, with no jitter, and move the full 8 blocks.
- At any other angle the world-upright box rests on its corner: off the deck by exactly what its half-sizes along the deck's normal give (the pig 0.55 to 0.64 instead of 0.45). Sable's collision of a box with a turned ship is exact, but the box never turns.
- Two of eighteen cases went through the deck: the stand at 30° (2.6 below it) and the pig at 135° (17 below). The same every run.
- Off a floor nothing gives friction (vanilla's ground only counts below), so on a wall or a slope a body slides as on ice.
- A spinning deck carries no mob (Sable tracked none): they slide off its edge.
- On a wall the player's box lies along the wall (0.25 off it), never standing out from it (0.99).
- **Verdict:** on Sable, gravity onto the six faces of a station square to the world could be made to work with our own code (friction, a turned box for the six directions, carrying with the ship as `ShipFrame` does for flight). Any other angle, or a tumbling station, needs our own collision of bodies in the ship's frame: the strongest reason found for option B. Performance is not a reason to leave Sable.
