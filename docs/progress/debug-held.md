## Debug tools: `debug held` (2026-11-09)
- **Why:** the owner asked for it after the landing-slide hunt, which needed two temporary traces in the code to read a hold.
- **Built:** `/void_reclaimer debug held [targets]` (you by default) says what the server has of each one's hold: the ship and face holding it and by what, its pull, its exact up and how far it leans off the face, its feet, speed and fall in the ship's coordinates, whether it stands and on what face it is pressed, the up its box is still turning from, and its look; or that it isn't held, or that its saved hold waits for its ship (`space/hold/HoldReadout`). Listed in `docs/debug-commands.md`.
- **Tests:** `DebugReadoutGameTests.debugHeldReadsAHold` (X 324,800; fault caught).
- **Known:** the server's copy only; a client's own copy (what it flies by) isn't shown.
