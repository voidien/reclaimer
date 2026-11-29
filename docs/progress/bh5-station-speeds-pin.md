## Black holes Phase 5, PR 26: a station's remembered speeds are never evicted (2026-11-29)
- **What changed:** `ship/motion/ShipSpeeds` keeps a pinned ship's row apart from its 4,096-row cap, so it never goes for room. `ShipResume` pins a station's row (a ship a heart assembled, `StationAssembly.isStation`) each step it remembers it. A station left unloaded long, in a world where many other ships come and go, then still wakes with its own speed, not Sable's 90% (the owner's answer n1129d-bh5-pin-speeds, "stations and ticketed ships are never evicted"). A ship Sable keeps loaded by a ticket (a lit Relay's) is seen every step, so its row is always among the newest and is not pinned. Its row can go only while more than 4,096 ships are loaded at once, and then it is written again the next step. The cap now counts only the rows that are not pinned. A row seen again unpinned (the station is a ship again) can go for room again. A ship removed for good loses its row, pinned or not. Saved data: a pinned row is saved with `pinned`, and a row saved before this loads unpinned, so old saves load as they did. Deletes known issue `ship-resume-row-cap`; `docs/design/ships-and-stations.md` says so.
- **Tests:** RESULTS
- **Fault checks (`tools/fault.py`):** FAULTS
- Not seen in a client: nothing a player sees.

## Decisions pending (for the owner)
- None.
