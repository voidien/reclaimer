## 2026-12-24: a ship can use a portal again right after a server crash (`portal-cooldown-clock`)
- **A fault found in the last two-player run:** after the server was killed and came back, the ship flew straight through Earth's gate and was not taken, twice, and hit the hillside behind it. A portal leaves a ship alone for five seconds after a crossing, and the ship keeps the end of that as a world time in its own save. That save can be newer than the world's clock after a crash, so the five seconds became minutes (49 s were still to go two and a half minutes after the kill).
- A time further off than a cooldown lasts now counts for nothing (`ShipPortalTravel.left`), for the mark of a ship a portal turned back too.
- Test: `PortalCooldownTest`. `ShipPortalGameTests`' made-up cooldown of 1,000 ticks is now 100, the longest there is.
Not seen in a client: a run with two real clients that kills the server and then crosses comes next.
