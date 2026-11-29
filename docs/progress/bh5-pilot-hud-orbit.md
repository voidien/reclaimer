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
  
  `HudSlotsTest` and `PilotHudLayerTest` still pass with the longer words. RESULTS_LINE
- **Fault checks (`tools/fault.py`):** FAULTS_LINE
- **Wording (decided alone, the trial's rule):** the three rows' words and short forms, and the lap's units. Running page: `n1129i-da-pilot-hud-orbit-words`.
- CLIENT_LINE

## Decisions pending (for the owner)
- None. The wording is a decided-alone row; that a held station inside the inner band is red, and an orbit inside the point of no return amber, follow the rules the rows state.
