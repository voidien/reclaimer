## Black holes Phase 5: the pilot's black hole row says whether the vessel is in orbit, held or falling (2026-11-29)
- **What changed:** at a Helm in a black hole's reach, the pilot's black hole row (the far-out row's place) now reads the vessel's standing from the Helm's readout (`orbit`, bh5-orbit-readout-sync), through the pure `BlackHoleHudLine.pilotRow`:
  - In orbit: amber "ORBIT: CLOSEST 3.4 r, LAP 33 s", short "ORBIT 3.4 r". A lap of 100 s or more is in minutes, "LAP 2.5 min". It stays amber inside the vessel's point of no return, since an orbit does not need to escape.
  - Held by its Station Anchor: amber "HELD BY ANCHOR: EDGE 168 b", short "HELD 168 b"; red when held inside the inner band.
  - Neither, with its closest pass in the inner band where hull blocks break: red "FALLING: CLOSEST PASS 1.6 r", short "FALL 1.6 r". This is the pilot's half of known issue L163's missing warning, and L163 says so now.
  - Otherwise, and before the vessel's first judged look: the row as before, the distance to the edge, red at or inside the point of no return.
  
  `ui.md` says so. This covers `plans.md`'s "The Helm shows the closest and farthest pass and the lap time" for the pilot; the farthest pass is in the readout for a later row.
- **Tests:** `BlackHoleHudLineTest` (unit), a test for each of these:
  - in orbit, the closest pass and lap, amber even at the point of no return;
  - a long lap in minutes;
  - held, with the edge, red held inside the inner band;
  - falling in red, bound or passing through;
  - neither and clear of the band, or not yet judged, the row as before.
  
  `HudSlotsTest` and `PilotHudLayerTest` still pass with the longer words. `BlackHoleHudLineTest` 8 of 8, `HudSlotsTest` 13 of 13, `PilotHudLayerTest` 15 of 15.
- **Fault checks (`tools/fault.py`):** 5 of 5 caught, each by a readable failure: the orbit row skipped (the edge row shown), a held station inside the inner band left amber, the falling row skipped, a long lap kept in seconds, and an orbit turned red.
- **Wording (decided alone, the trial's rule):** the three rows' words and short forms, and the lap's units. Running page: `n1129i-da-pilot-hud-orbit-words`.
- **Client look:** 2026-11-29, the test client at 1280 x 720, GUI 3.
  - **Seen:**
    - A small ship built at rest 200 b from a real medium black hole, with a seated pilot, showed the red "FALLING: CLOSEST PASS 0.0 r" in the black hole row's place. It fits beside the other rows; at rest it would fall straight in, so 0.0 r is right.
    - In the same batch, `debug ledger anchor_missed` showed the Anchor's away toasts from `bh5-anchor-losing-warning`. Debug Anchor E says "It was losing to a black hole's pull while you were away: the station drifted in. Feed its Anchor more Forge Energy.", and the last toast says "2 more Anchors ran low or out, or were losing to a black hole's pull, while you were away.". Both wrap cleanly.
  - **Not seen in a client:**
    - The ORBIT and HELD rows. No scene puts a vessel in a real orbit, and a held test station was lost from view.
    - Any pilot row at the smallest GUI. `quick.sh hud` unseats the pilot as it resizes; `HudSlotsTest` covers the fit, and the short forms are no longer than "HOLE 186 b".
    - The live losing toast, the Anchor's and the Helm's goggles lines, and the w70 Replicator and Relay wording. These are still owed to a later batch.

## Decisions pending (for the owner)
- None. The wording is a decided-alone row; that a held station inside the inner band is red, and an orbit inside the point of no return amber, follow the rules the rows state.
