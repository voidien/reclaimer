## The debug panel shows the client's ship: done
- At 30 b/s a client draws a ship about 7 ticks behind the server, 10 blocks. The facts panel gave only the server's ship with the client's body, so a body lined up on its numbers was nowhere near the chair. Each ship near the camera now has a "Client sees" line with its place on this client, the gap to the server's, and its offset from the body (`debug/ShipGap`).
- **Tests:** `ShipGapTest`.
