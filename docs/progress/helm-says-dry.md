## 2026-12-23: the Helm says when the thrusters have run dry (`helm-says-dry`)
- With flat batteries the first ship only crawls (1 to 1.5 b/s after 9 s of W, on what its solar panel gives) and nothing said why: the Helm's energy row waits for the HUD Link. A pilot who holds a push for half a second on empty now reads "The thrusters are out of power" in yellow over the hotbar, once a press ("out of fuel", or "out of power and fuel", for vessels that burn it).
- Empty is 2% or less of what the thrusters hold, of every kind the vessel carries. Client only (`client/input/OutOfPower`); no numbers, saves or networking changed. Row `n1223e-da-helm-says-dry`.
- Tests: `OutOfPowerTest`. Seen to fail: 3 of 3 (a line on every tick, a blink of empty counted, fuel left ignored).
- Client look: CLIENT_LINE
