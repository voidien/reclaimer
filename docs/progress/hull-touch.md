## 2026-12-23: touching your own ship's hull no longer costs you her speed (`hull-touch`)
- A body loose in a ship under way lost speed to every touch of the ship's own hull, because vanilla and Sable treat what is touched as standing still. At 8 b/s one touch left it at 5.6 and the ship flew on without it (play run 35); one tick missed by the client's copy of the ship is enough for a touch.
- Now, while the ship a body flies with is the only thing it can touch, the move cuts only the body's speed from the hull, and the hull's speed is put back after (`ThrusterFlight.hullSpeed`, `withHull`). A wall, a leaning floor, a corner or a side wall rubbed along take only what the body had over the ship.
- How hard it hit is what the hull took off it: a gentle touch at speed is no crash. A ship that stops dead is one crash, for a body already pressed on its wall too (`ShipMotion.fastestLately`: the ship's last 3 ticks, since the frame's speed takes about 7 to come down).
- With another ship, a rock or a block of the world within reach that tick, and while a tether recalls it, a body is stopped as before. Two ships side by side are such a case.
- Two earlier versions, which gave speed back along the touch's own direction, were turned down in review: they failed on tilted floors and in corners.
- No numbers, saves or networking changed. Row `n1223e-da-hull-touch`.
- Tests: `HullContactGameTests` (wall, corner, pitched floor, leaning wall, a dead stop, another ship, a world block; a stub player, since Sable lets a server's player through a ship's blocks), `HullContactTest`. Seen to fail: FAULTS_LINE.
- Client look: CLIENT_LINE
