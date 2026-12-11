## UI: the pilot's black hole rows name the radii in full (2026-12-11, black-hole-radii)

- The 12-02 UI audit's "Black hole and gravity rows": "'r' is never explained … 'r' becomes 'radii' in full mode". The pilot's black hole rows in their long forms now read "ORBIT: CLOSEST 3.4 RADII, LAP 33 s" and "FALLING: CLOSEST PASS 1.6 RADII"; the short forms ("ORBIT 3.4 r", "FALL 1.6 r"), used where the row has little room, keep the "r". Lang only (`ModLangProvider`, runData).
- Tests: none new (wording; no rule stated).
- Client look: `scene orbit hole aboard`, then `debug sit` at the 28 deck's Helm, GUI scale 2: the vessel's cluster reads "ORBIT: CLOSEST 3.5 RADII, LAP 11 s" in amber, in full at 640 x 360.
- Known issues: none.

## Decisions pending (for the owner)
- n1211s-da-black-hole-radii: the pilot's long black hole rows say "RADII" for "r" (the hole's edge radius as the unit); the short forms keep "r". (Decided alone: wording, as the audit proposed.)
