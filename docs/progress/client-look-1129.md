## The client look batch of 2026-11-29 (owed by the stretch's player text)
- **What changed:** docs only. These are the test client looks that the 11-29 stretch's player text was owed (CLAUDE.md, "Tests"), done in one batch during away-work.
- **Client look:** 2026-11-29, the test client at 1280 x 720, GUI scale 2.
  - The w70 wording, in the Replicator's Blocks tab, each read in full as its row's tooltip, wrapped cleanly and inside the screen:
    - the Relay, "... Right-click to read it. Lit aboard, it keeps a vessel loaded.";
    - the Station Anchor, "... Far from you a station is unloaded and waits where it is, in orbit or held too; a lit Relay aboard keeps it loaded, so its orbit goes on while you are away.";
    - the Station Core, the same last sentence.
  - The Anchor's away toasts (`bh5-anchor-losing-warning`; its note says so).
  - The pilot's red "FALLING" row (`bh5-pilot-hud-orbit`; its note says so).
- **Still owed:**
  - The Helm's goggles standing line, the Anchor's live losing toast and goggles line, and the pilot's ORBIT and HELD rows. No scene stages a vessel in orbit or a station held near a black hole; the idea row `n1129i-scene-black-hole-standing` would.
- **Note for the catch-up:** both station descriptions say a station far away "waits where it is, in orbit or held too". Once the catch-up's wake moves orbits (`n1129d-bh5-catch-up`), that sentence must change in the same PR, with a test of the rule it states.

## Decisions pending (for the owner)
- None.
