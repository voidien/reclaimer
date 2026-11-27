## scanner-cloud-once-a-tick: the scanner outlines look up the clouds once a tick, not every frame (2026-11-27)

From the known-issues sweep of 2026-11-27. Client only. `CloudScannerRenderer` asked `DustField.cloudsAround` for the clouds within 512 blocks on every frame (up to 27 cells of seeded lookups and a new list each time); only the shapes were cached. Now the list is held for the client tick through `client/hud/PerTick`, keyed by the field (a new world or seed makes a new field), looked up 64 blocks wider than the range so a body moving between ticks loses nothing, and each frame still keeps the clouds whose edge is within 512 blocks of the camera. What is drawn is the same.

- `client/render/CloudScannerRenderer`: `AROUND`, `TICK_MARGIN`.
- Docs: `docs/design/world-and-dust.md`; the known-issues line is deleted (fixed).
- No new test: `PerTickTest` holds the cache's rule, and the renderer has no logic of its own to fault beyond it.

Client look: in the test client, a Mech with a Dust Sensor 108 blocks outside a Carbon cloud (radius 371) at 21821 33 20221: the cloud's wire mesh and faint shell draw as before, whole and steady (`scanner-tick.png`).

Known issues: none.
